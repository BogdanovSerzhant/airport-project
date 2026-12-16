package airport.server.service;

import airport.common.Times;
import airport.common.dto.CancelFlightResult;
import airport.common.dto.DelayRequest;
import airport.common.dto.DelayResult;
import airport.common.dto.FlightAdminRow;
import airport.common.dto.FlightForm;
import airport.common.dto.ResourcesRequest;
import airport.common.dto.SeatDto;
import airport.common.model.AircraftType;
import airport.common.model.Flight;
import airport.common.model.FlightFare;
import airport.server.Config;
import airport.server.dao.AircraftTypeDAO;
import airport.server.dao.BagDAO;
import airport.server.dao.BookingDAO;
import airport.server.dao.FareDAO;
import airport.server.dao.FlightDAO;
import airport.server.database.DatabaseConnection;
import airport.server.http.ApiException;
import airport.server.http.Session;
import airport.server.service.ResourceService.Interval;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

// Операции диспетчера над рейсами (§6.8, §6.15).
public class FlightOpsService {
    private static final List<String> FARE_CODES = List.of("ECO_LIGHT", "ECO_STANDARD", "BUSINESS");
    private static final Map<String, String> REASONS = Map.of(
            "LATE_AIRCRAFT", "позднее прибытие ВС",
            "WEATHER", "метеоусловия",
            "TECHNICAL", "техническая причина",
            "AIRLINE", "решение авиакомпании",
            "OTHER", "иное");
    private static final Map<String, String> STATUS = Map.of(
            "SCHEDULED", "По расписанию", "DELAYED", "Задерживается", "BOARDING", "Посадка",
            "DEPARTED", "Вылетел", "ARRIVED", "Прибыл", "CANCELLED", "Отменён");
    private static final Map<String, String> FARE_NAMES = Map.of(
            "ECO_LIGHT", "Эконом Лайт", "ECO_STANDARD", "Эконом Стандарт", "BUSINESS", "Бизнес");

    private final FlightDAO flights = new FlightDAO();
    private final FareDAO fares = new FareDAO();
    private final BookingDAO bookings = new BookingDAO();
    private final BagDAO bags = new BagDAO();
    private final ResourceService resources = new ResourceService();

    public List<AircraftType> aircraftTypes(Session user) {
        admin(user);
        return DatabaseConnection.read(c -> new AircraftTypeDAO().findAll(c));
    }

    public List<FlightAdminRow> list(Session user, LocalDate date) {
        admin(user);
        return DatabaseConnection.read(c -> {
            List<FlightAdminRow> rows = new ArrayList<>();
            for (Flight f : flights.findByDateRange(c, date, date)) {
                rows.add(new FlightAdminRow(f, bookings.countActive(c, f.getId()), pricesOf(c, f.getId())));
            }
            return rows;
        });
    }

    public Flight create(Session user, FlightForm form) {
        admin(user);
        return DatabaseConnection.inTransaction(c -> {
            Flight f = fromForm(c, form);
            f.setStatus("SCHEDULED");
            try {
                create(c, f, positivePrices(form.prices()), user.userId());
            } catch (SQLException e) {
                throw uniqueOr(e);
            }
            return flights.findById(c, f.getId());
        });
    }

    // Вставляет рейс и цены тарифов, назначает гейт/стойки, пишет событие CREATED. Возвращает id рейса.
    public int create(Connection c, Flight f, Map<String, Double> prices, Integer userId) throws SQLException {
        if (f.getStatus() == null) {
            f.setStatus("SCHEDULED");
        }
        int id = flights.insert(c, f);
        f.setId(id);
        for (Map.Entry<String, Double> p : prices.entrySet()) {
            fares.upsertFlightFare(c, id, p.getKey(), p.getValue());
        }
        resources.assignOnCreate(c, f, userId);
        FlightEventService.log(c, id, "CREATED", "Рейс создан", userId);
        return id;
    }

    public DelayResult delay(Session user, int id, DelayRequest req) {
        admin(user);
        return DatabaseConnection.inTransaction(c -> delay(c, id, req.newTime(), req.reason(), user.userId()));
    }

    public DelayResult delay(Connection c, int id, String newTime, String reason, Integer userId) throws SQLException {
        Flight f = require(c, id);
        LocalDateTime when = Times.parse(newTime);
        if (!when.isAfter(Times.parse(f.getDepartureTime()))) {
            throw new ApiException(400, "Новое время должно быть позже времени по расписанию");
        }
        String text = REASONS.get(reason);
        if (text == null) {
            throw new ApiException(400, "Укажите причину задержки");
        }
        String stored = Times.format(when);
        if (flights.markDelayed(c, id, stored, reason) == 0) {
            throw new ApiException(409, transition(f.getStatus(), "Задерживается"));
        }
        FlightEventService.log(c, id, "DELAYED", "Задержан до " + stored.substring(11) + " (" + text + ")", userId);
        f = flights.findById(c, id);
        List<String> warnings = resources.recheckAfterDelay(c, f, userId);
        return new DelayResult(flights.findById(c, id), warnings);
    }

    public Flight setResources(Session user, int id, ResourcesRequest req) {
        admin(user);
        return DatabaseConnection.inTransaction(c -> {
            Flight f = require(c, id);
            if (!open(f.getStatus())) {
                throw new ApiException(409, "Рейс завершён или отменён — редактирование недоступно");
            }
            if (!Config.HOME_CITY.equals(f.getDepartureCity())) {
                throw new ApiException(400, "Гейт и стойки есть только у рейсов из Минска");
            }
            if ((req.deskFrom() == null) != (req.deskTo() == null)) {
                throw new ApiException(400, "Укажите обе стойки или оставьте блок пустым");
            }
            String oldGate = f.getGate();
            String oldDesks = deskText(f.getDeskFrom(), f.getDeskTo());
            AircraftType type = resources.requireType(c, f.getAircraftTypeId());
            applyGate(c, f, req.gate());
            applyDesks(c, f, req.deskFrom(), req.deskTo(), type);
            flights.update(c, f);
            logResourceChange(c, f, oldGate, oldDesks, user.userId());
            return flights.findById(c, id);
        });
    }

    public CancelFlightResult cancel(Session user, int id) {
        admin(user);
        return DatabaseConnection.inTransaction(c -> {
            Flight f = require(c, id);
            if (flights.markCancelled(c, id) == 0) {
                throw new ApiException(409, transition(f.getStatus(), "Отменён"));
            }
            double[] refund = bookings.cancelByFlight(c, id);
            bags.offloadByFlight(c, id);
            int n = (int) refund[0];
            FlightEventService.log(c, id, "CANCELLED", "Рейс отменён (затронуто " + n + " броней)", user.userId());
            return new CancelFlightResult(flights.findById(c, id), n, refund[1]);
        });
    }

    // Используется и автопилотом: assignBelt — выдать ленту, если рейс прилетает в Минск.
    public Flight arrive(int id, LocalDateTime actualArrival, boolean assignBelt, Integer userId) {
        return DatabaseConnection.inTransaction(c -> {
            Flight f = require(c, id);
            String stored = Times.format(actualArrival);
            if (flights.markArrived(c, id, stored) == 0) {
                throw new ApiException(409, transition(f.getStatus(), "Прибыл"));
            }
            FlightEventService.log(c, id, "ARRIVED", "Прибыл в " + stored.substring(11), userId);
            f = flights.findById(c, id);
            if (assignBelt && Config.HOME_CITY.equals(f.getArrivalCity())) {
                Integer belt = resources.assignBelt(c, f);
                flights.update(c, f);
                if (belt != null) {
                    FlightEventService.log(c, id, "BELT_ASSIGNED", "Выдача багажа: лента " + belt, userId);
                }
            }
            return flights.findById(c, id);
        });
    }

    public Flight update(Session user, int id, FlightForm form) {
        admin(user);
        return DatabaseConnection.inTransaction(c -> {
            Flight f = require(c, id);
            if (!"SCHEDULED".equals(f.getStatus()) && !"DELAYED".equals(f.getStatus()) && !"BOARDING".equals(f.getStatus())) {
                throw new ApiException(409, "Рейс завершён или отменён — редактирование недоступно");
            }
            Flight next = fromForm(c, form);
            int n = bookings.countActive(c, id);
            boolean route = !f.getFlightNumber().equals(next.getFlightNumber())
                    || !f.getDepartureCity().equals(next.getDepartureCity())
                    || !f.getArrivalCity().equals(next.getArrivalCity())
                    || !f.getDepartureAirport().equals(next.getDepartureAirport())
                    || !f.getArrivalAirport().equals(next.getArrivalAirport());
            boolean time = !f.getDepartureTime().equals(next.getDepartureTime())
                    || !f.getArrivalTime().equals(next.getArrivalTime());
            boolean aircraft = f.getAircraftTypeId() != next.getAircraftTypeId();
            if (n > 0 && route) {
                throw new ApiException(409, "На рейс есть " + n + " броней — маршрут менять нельзя, отмените рейс");
            }
            if (n > 0 && time) {
                throw new ApiException(409, "На рейс есть " + n + " броней — время меняется через «Задержать»");
            }
            if (aircraft && n > 0) {
                checkAircraft(c, id, resources.requireType(c, next.getAircraftTypeId()));
            }
            f.setFlightNumber(next.getFlightNumber());
            f.setAirline(next.getAirline());
            f.setDepartureCity(next.getDepartureCity());
            f.setArrivalCity(next.getArrivalCity());
            f.setDepartureAirport(next.getDepartureAirport());
            f.setArrivalAirport(next.getArrivalAirport());
            f.setDepartureTime(next.getDepartureTime());
            f.setArrivalTime(next.getArrivalTime());
            f.setAircraftTypeId(next.getAircraftTypeId());
            if (aircraft) {
                refitDesks(c, f);
            }
            syncPrices(c, id, form.prices());
            try {
                flights.update(c, f);
            } catch (SQLException e) {
                throw uniqueOr(e);
            }
            if (n == 0 && time) {
                resources.recheckAfterDelay(c, f, user.userId());
            }
            return flights.findById(c, id);
        });
    }

    public void delete(Session user, int id) {
        admin(user);
        DatabaseConnection.inTransaction(c -> {
            require(c, id);
            int n = bookings.countByFlight(c, id);
            if (n > 0) {
                throw new ApiException(409, "На рейс есть " + n + " броней — используйте «Отменить рейс»");
            }
            flights.delete(c, id);
            return null;
        });
    }

    private void applyGate(Connection c, Flight f, String gate) throws SQLException {
        Interval interval = ResourceService.gateInterval(f);
        if (gate == null || gate.isBlank()) {
            f.setGate(resources.freeGate(c, interval, f.getId()));
            return;
        }
        f.setGate(String.valueOf(ResourceService.parseGate(gate)));
        Flight other = resources.findGateConflict(c, f.getGate(), interval, f.getId());
        if (other != null) {
            throw new ApiException(409, "Гейт " + f.getGate() + " занят рейсом " + other.getFlightNumber()
                    + " (" + ResourceService.format(ResourceService.gateInterval(other)) + ")");
        }
    }

    private void applyDesks(Connection c, Flight f, Integer from, Integer to, AircraftType type) throws SQLException {
        Interval interval = ResourceService.deskInterval(f);
        if (from == null) {
            int[] block = resources.freeDesks(c, type.getCheckinDesks(), interval, f.getId());
            if (block == null) {
                f.setDeskFrom(null);
                f.setDeskTo(null);
            } else {
                f.setDeskFrom(block[0]);
                f.setDeskTo(block[1]);
            }
            return;
        }
        if (from < 1 || to > Config.DESKS || from > to) {
            throw new ApiException(400, "Стойки должны быть в диапазоне 1–" + Config.DESKS);
        }
        if (to - from + 1 != type.getCheckinDesks()) {
            throw new ApiException(400, "Для " + type.getName() + " нужно " + type.getCheckinDesks() + " стоек");
        }
        Flight other = resources.findDeskConflict(c, from, to, interval, f.getId());
        if (other != null) {
            throw new ApiException(409, "Стойки " + from + "–" + to + " заняты рейсом " + other.getFlightNumber()
                    + " (" + ResourceService.format(ResourceService.deskInterval(other)) + ")");
        }
        f.setDeskFrom(from);
        f.setDeskTo(to);
    }

    private void logResourceChange(Connection c, Flight f, String oldGate, String oldDesks, int userId)
            throws SQLException {
        if (!Objects.equals(oldGate, f.getGate())) {
            if (f.getGate() == null) {
                FlightEventService.log(c, f.getId(), "RESOURCE_MISSING",
                        "Нет свободного гейта — назначьте вручную", userId);
            } else {
                FlightEventService.log(c, f.getId(), "GATE_CHANGED",
                        "Смена гейта: " + show(oldGate) + " → " + f.getGate(), userId);
            }
        }
        String desks = deskText(f.getDeskFrom(), f.getDeskTo());
        if (!oldDesks.equals(desks)) {
            if (f.getDeskFrom() == null) {
                FlightEventService.log(c, f.getId(), "RESOURCE_MISSING",
                        "Нет свободных стоек — назначьте вручную", userId);
            } else {
                FlightEventService.log(c, f.getId(), "DESKS_CHANGED", "Стойки: " + oldDesks + " → " + desks, userId);
            }
        }
    }

    private void refitDesks(Connection c, Flight f) throws SQLException {
        if (!Config.HOME_CITY.equals(f.getDepartureCity())) {
            f.setDeskFrom(null);
            f.setDeskTo(null);
            return;
        }
        AircraftType type = resources.requireType(c, f.getAircraftTypeId());
        int have = f.getDeskFrom() == null || f.getDeskTo() == null ? 0 : f.getDeskTo() - f.getDeskFrom() + 1;
        if (have == type.getCheckinDesks()) {
            return;
        }
        int[] block = resources.freeDesks(c, type.getCheckinDesks(), ResourceService.deskInterval(f), f.getId());
        if (block == null) {
            f.setDeskFrom(null);
            f.setDeskTo(null);
        } else {
            f.setDeskFrom(block[0]);
            f.setDeskTo(block[1]);
        }
    }

    private void checkAircraft(Connection c, int flightId, AircraftType type) throws SQLException {
        Map<String, SeatDto> seats = new LinkedHashMap<>();
        for (SeatDto seat : SeatMapService.buildSeats(type)) {
            seats.put(seat.number(), seat);
        }
        List<String> missing = new ArrayList<>();
        for (Map.Entry<String, String> booked : bookings.bookedSeatCabins(c, flightId).entrySet()) {
            SeatDto seat = seats.get(booked.getKey());
            if (seat == null || !seat.cabinClass().equals(booked.getValue())) {
                missing.add(booked.getKey());
            }
        }
        if (!missing.isEmpty()) {
            throw new ApiException(409, "Места " + String.join(", ", missing) + " отсутствуют в " + type.getName());
        }
        for (Map.Entry<String, Integer> count : bookings.countActiveByClass(c, flightId).entrySet()) {
            int cap = SeatMapService.capacity(type, count.getKey());
            if (count.getValue() > cap) {
                String cabin = "BUSINESS".equals(count.getKey()) ? "бизнес-класса" : "эконом-класса";
                throw new ApiException(409, "В " + type.getName() + " только " + cap + " мест " + cabin
                        + ", продано " + count.getValue());
            }
        }
    }

    private void syncPrices(Connection c, int flightId, Map<String, Double> prices) throws SQLException {
        Map<String, Double> incoming = prices == null ? Map.of() : prices;
        for (String code : incoming.keySet()) {
            if (!FARE_CODES.contains(code)) {
                throw new ApiException(400, "Неизвестный тариф");
            }
        }
        boolean any = false;
        for (String code : FARE_CODES) {
            Double price = incoming.get(code);
            if (price != null && (price <= 0 || price.isNaN() || price.isInfinite())) {
                throw new ApiException(400, "Цена тарифа должна быть больше нуля");
            }
            if (price == null) {
                if (bookings.countActiveByFare(c, flightId, code) > 0) {
                    throw new ApiException(409, "Нельзя убрать тариф " + FARE_NAMES.get(code) + ": по нему есть брони");
                }
                fares.deleteFlightFare(c, flightId, code);
            } else {
                fares.upsertFlightFare(c, flightId, code, price);
                any = true;
            }
        }
        if (!any) {
            throw new ApiException(400, "Укажите цену хотя бы одного тарифа");
        }
    }

    private Flight fromForm(Connection c, FlightForm form) throws SQLException {
        Flight f = new Flight();
        f.setFlightNumber(required(form.flightNumber(), "Укажите номер рейса"));
        f.setAirline(required(form.airline(), "Укажите авиакомпанию"));
        f.setDepartureCity(required(form.departureCity(), "Укажите город вылета"));
        f.setArrivalCity(required(form.arrivalCity(), "Укажите город прилёта"));
        f.setDepartureAirport(required(form.departureAirport(), "Укажите аэропорт вылета"));
        f.setArrivalAirport(required(form.arrivalAirport(), "Укажите аэропорт прилёта"));
        LocalDateTime dep = Times.parse(form.departureTime());
        LocalDateTime arr = Times.parse(form.arrivalTime());
        if (!arr.isAfter(dep)) {
            throw new ApiException(400, "Прилёт должен быть позже вылета");
        }
        f.setDepartureTime(Times.format(dep));
        f.setArrivalTime(Times.format(arr));
        resources.requireType(c, form.aircraftTypeId());
        f.setAircraftTypeId(form.aircraftTypeId());
        positivePrices(form.prices());
        return f;
    }

    private Map<String, Double> positivePrices(Map<String, Double> prices) {
        if (prices == null) {
            throw new ApiException(400, "Укажите цену хотя бы одного тарифа");
        }
        Map<String, Double> result = new LinkedHashMap<>();
        for (Map.Entry<String, Double> e : prices.entrySet()) {
            if (!FARE_CODES.contains(e.getKey())) {
                throw new ApiException(400, "Неизвестный тариф");
            }
            Double price = e.getValue();
            if (price == null) {
                continue;
            }
            if (price <= 0 || price.isNaN() || price.isInfinite()) {
                throw new ApiException(400, "Цена тарифа должна быть больше нуля");
            }
            result.put(e.getKey(), price);
        }
        if (result.isEmpty()) {
            throw new ApiException(400, "Укажите цену хотя бы одного тарифа");
        }
        return result;
    }

    private Map<String, Double> pricesOf(Connection c, int flightId) throws SQLException {
        Map<String, Double> prices = new LinkedHashMap<>();
        for (FlightFare fare : fares.flightFares(c, flightId)) {
            prices.put(fare.getFareCode(), fare.getPrice());
        }
        return prices;
    }

    private Flight require(Connection c, int id) throws SQLException {
        Flight f = flights.findById(c, id);
        if (f == null) {
            throw new ApiException(404, "Рейс не найден");
        }
        return f;
    }

    private static boolean open(String status) {
        return "SCHEDULED".equals(status) || "DELAYED".equals(status) || "BOARDING".equals(status);
    }

    private static String transition(String from, String to) {
        return "Нельзя перевести рейс из «" + STATUS.getOrDefault(from, from) + "» в «" + to + "»";
    }

    private static String required(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new ApiException(400, message);
        }
        return value.trim();
    }

    private static String deskText(Integer from, Integer to) {
        return from == null || to == null ? "—" : ResourceService.range(from, to);
    }

    private static String show(String gate) {
        return gate == null || gate.isBlank() ? "—" : gate;
    }

    private static RuntimeException uniqueOr(SQLException e) {
        if (e.getMessage() != null && e.getMessage().contains("UNIQUE")) {
            return new ApiException(409, "Рейс с таким номером и временем уже есть");
        }
        return new RuntimeException(e);
    }

    private static void admin(Session user) {
        if (user == null || !"ADMIN".equals(user.role())) {
            throw new ApiException(403, "Недостаточно прав");
        }
    }
}
