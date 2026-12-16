package airport.server.database;

import airport.common.Times;
import airport.common.dto.CreateBookingRequest;
import airport.common.model.FlightFare;
import airport.common.model.AircraftType;
import airport.common.model.FareType;
import airport.common.model.Flight;
import airport.common.model.Passenger;
import airport.server.Config;
import airport.server.dao.AircraftTypeDAO;
import airport.server.dao.FareDAO;
import airport.server.dao.FlightDAO;
import airport.server.dao.PassengerDAO;
import airport.server.dao.UserDAO;
import airport.server.http.ApiException;
import airport.server.http.Session;
import airport.server.service.AuthService;
import airport.server.service.BookingService;
import airport.server.service.SeatMapService;
import airport.server.service.FlightEventService;
import airport.server.service.FlightOpsService;
import airport.server.service.ResourceService;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;

// Начальные данные: пользователи, типы ВС, тарифы и расписание рейсов на 7 дней и случайные брони на будущие рейсы.
public final class SeedData {
    private SeedData() {
    }

    // Маршрут: рейс из Минска (номер, время) и обратный рейс; время обратного вылета — из города назначения.
    private record Route(String city, String airport, int minutes, int basePrice, String aircraft,
                         String outNumber, String outTime, String backNumber, String backTime) {
    }

    private static final String HOME_AIRPORT = "MSQ";
    private static final Route[] ROUTES = {
            new Route("Москва", "SVO", 85, 160, "E195", "B2 951", "07:10", "B2 952", "06:00"),
            new Route("Москва", "SVO", 85, 170, "B738", "B2 953", "10:30", "B2 954", "09:20"),
            new Route("Москва", "SVO", 85, 180, "B738", "B2 955", "15:20", "B2 956", "14:10"),
            new Route("Москва", "SVO", 85, 190, "E195", "B2 957", "20:45", "B2 958", "19:30"),
            new Route("Санкт-Петербург", "LED", 90, 180, "E195", "B2 711", "08:40", "B2 712", "11:20"),
            new Route("Стамбул", "IST", 175, 260, "B738", "B2 701", "12:15", "B2 702", "17:00"),
            new Route("Тбилиси", "TBS", 180, 240, "E195", "B2 721", "17:50", "B2 722", "12:00"),
            new Route("Дубай", "DXB", 330, 320, "B738", "B2 731", "22:30", "B2 732", "14:00"),
            new Route("Калининград", "KGD", 80, 150, "E195", "B2 741", "13:30", "B2 742", "10:00"),
    };

    // Полная заливка при пустой БД; иначе только расписание на даты [сегодня, сегодня+6] без рейсов.
    public static void ensureDemoData() {
        UserDAO userDAO = new UserDAO();
        AuthService auth = new AuthService();
        DatabaseConnection.inTransaction(c -> {
            boolean fresh = userDAO.list(c, "").isEmpty();
            if (fresh) {
                seedReferenceData(c, userDAO, auth);
            }
            Map<String, Integer> aircraftIds = new HashMap<>();
            for (AircraftType t : new AircraftTypeDAO().findAll(c)) {
                aircraftIds.put(t.getCode(), t.getId());
            }
            FlightDAO flights = new FlightDAO();
            LocalDate today = LocalDate.now();
            List<LocalDate> createdDays = new ArrayList<>();
            for (int i = 0; i < 7; i++) {
                LocalDate day = today.plusDays(i);
                if (flights.findByDateRange(c, day, day).isEmpty()) {
                    createDaySchedule(c, day, aircraftIds);
                    createdDays.add(day);
                }
            }
            if (fresh) {
                createSpecialFlights(c, aircraftIds);
            }
            if (fresh || !createdDays.isEmpty()) {
                createRandomBookings(c, userDAO, createdDays);
            }
            return null;
        });
    }

    private static void seedReferenceData(Connection c, UserDAO userDAO, AuthService auth) throws SQLException {
        userDAO.insert(c, auth.newUser("admin", "admin123", "ADMIN", null));
        userDAO.insert(c, auth.newUser("agent", "agent1234", "AGENT", null));
        Passenger ivan = new Passenger();
        ivan.setFirstName("Иван");
        ivan.setLastName("Иванов");
        ivan.setPassportNumber("MP1234567");
        int ivanId = new PassengerDAO().insert(c, ivan);
        userDAO.insert(c, auth.newUser("ivanov", "pass1234", "PASSENGER", ivanId));

        AircraftTypeDAO aircraft = new AircraftTypeDAO();
        aircraft.insert(c, aircraftType("B738", "Boeing 737-800", 3, "AC-DF", 26, "ABC-DEF", "14,15", 4));
        aircraft.insert(c, aircraftType("E195", "Embraer 195", 2, "AC-DF", 24, "AC-DF", "10", 2));

        FareDAO fares = new FareDAO();
        fares.insertFareType(c, fareType("ECO_LIGHT", "Эконом Лайт", "ECONOMY", 0, 23, 10, false, false));
        fares.insertFareType(c, fareType("ECO_STANDARD", "Эконом Стандарт", "ECONOMY", 1, 23, 10, true, true));
        fares.insertFareType(c, fareType("BUSINESS", "Бизнес", "BUSINESS", 2, 32, 20, true, true));
    }

    private static void createDaySchedule(Connection c, LocalDate day, Map<String, Integer> aircraftIds)
            throws SQLException {
        FlightOpsService ops = new FlightOpsService();
        Random rnd = new Random(day.toEpochDay());
        for (Route r : ROUTES) {
            LocalDateTime out = day.atTime(LocalTime.parse(r.outTime()));
            Flight there = newFlight(r.outNumber(), Config.HOME_CITY, HOME_AIRPORT, r.city(), r.airport(), out,
                    r.minutes(), aircraftIds.get(r.aircraft()));
            ops.create(c, there, prices(r.basePrice(), rnd), null);
            LocalDateTime back = day.atTime(LocalTime.parse(r.backTime()));
            Flight home = newFlight(r.backNumber(), r.city(), r.airport(), Config.HOME_CITY, HOME_AIRPORT, back,
                    r.minutes(), aircraftIds.get(r.aircraft()));
            ops.create(c, home, prices(r.basePrice(), rnd), null);
        }
    }

    // Три демо-рейса от текущего момента: стойки, посадка и онлайн-регистрация.
    private static void createSpecialFlights(Connection c, Map<String, Integer> aircraftIds) throws SQLException {
        FlightOpsService ops = new FlightOpsService();
        FlightDAO flights = new FlightDAO();
        Random rnd = new Random(1);
        LocalDateTime now = LocalDateTime.now().withSecond(0).withNano(0);

        Flight desks = newFlight("B2 761", Config.HOME_CITY, HOME_AIRPORT, "Стамбул", "IST",
                now.plusHours(2).plusMinutes(30), 175, aircraftIds.get("B738"));
        ops.create(c, desks, prices(260, rnd), null);

        Flight boarding = newFlight("B2 763", Config.HOME_CITY, HOME_AIRPORT, "Тбилиси", "TBS",
                now.plusMinutes(50), 180, aircraftIds.get("E195"));
        boarding.setStatus("BOARDING");
        int boardingId = ops.create(c, boarding, prices(240, rnd), null);
        FlightEventService.log(c, boardingId, "BOARDING_STARTED", "Началась посадка, выход " + boarding.getGate(), null);

        // Рейс с задержкой и сменой гейта — чтобы хронология и бегущая строка не были пустыми.
        LocalDateTime dep = now.plusHours(20);
        Flight delayed = newFlight("B2 765", Config.HOME_CITY, HOME_AIRPORT, "Дубай", "DXB",
                dep, 330, aircraftIds.get("B738"));
        delayed.setStatus("DELAYED");
        delayed.setEstimatedDeparture(Times.format(dep.plusMinutes(30)));
        delayed.setDelayReason("метеоусловия");
        int delayedId = ops.create(c, delayed, prices(320, rnd), null);
        FlightEventService.log(c, delayedId, "DELAYED",
                "Задержан до " + dep.plusMinutes(30).toLocalTime() + " (метеоусловия)", null);
        ResourceService resources = new ResourceService();
        int oldGate = Integer.parseInt(delayed.getGate());
        for (int step = 1; step < Config.GATES; step++) {
            String candidate = String.valueOf((oldGate - 1 + step) % Config.GATES + 1);
            if (resources.findGateConflict(c, candidate, ResourceService.gateInterval(delayed), delayedId) == null) {
                delayed.setGate(candidate);
                flights.update(c, delayed);
                FlightEventService.log(c, delayedId, "GATE_CHANGED", "Гейт изменён: " + oldGate + " → " + candidate, null);
                break;
            }
        }
    }

    // Случайные брони от имени агента: 20–40 % мест каждого будущего рейса (по классам пропорционально
    // вместимости, но не больше числа тестовых пассажиров), около 70 % — с выбранным местом.
    private static void createRandomBookings(Connection c, UserDAO userDAO, List<LocalDate> days)
            throws SQLException {
        final int passengerCount = 120;
        PassengerDAO passengerDAO = new PassengerDAO();
        List<Integer> passengerIds = new ArrayList<>();
        for (int i = 1; i <= passengerCount; i++) {
            String passport = String.format("TS%07d", i);
            Passenger p = passengerDAO.findByPassport(c, passport);
            if (p == null) {
                p = new Passenger();
                p.setFirstName("Тест");
                p.setLastName("Тестов" + i);
                p.setPassportNumber(passport);
                p.setId(passengerDAO.insert(c, p));
            }
            passengerIds.add(p.getId());
        }
        Session agent = new Session(userDAO.findByUsername(c, "agent").getId(), "agent", "AGENT", null);
        BookingService bookings = new BookingService();
        FlightDAO flightDAO = new FlightDAO();
        FareDAO fareDAO = new FareDAO();
        AircraftTypeDAO aircraftDAO = new AircraftTypeDAO();
        Map<String, FareType> fareTypes = new HashMap<>();
        for (FareType ft : fareDAO.fareTypes(c)) {
            fareTypes.put(ft.getCode(), ft);
        }
        LocalDateTime limit = LocalDateTime.now().plus(Config.BOOKING_CLOSE);
        List<Flight> targets = new ArrayList<>();
        for (LocalDate day : days) {
            targets.addAll(flightDAO.findByDateRange(c, day, day));
        }
        Random rnd = new Random(42);
        for (Flight f : targets) {
            if (!Times.parse(f.getDepartureTime()).isAfter(limit) || !"SCHEDULED".equals(f.getStatus())
                    && !"DELAYED".equals(f.getStatus())) {
                continue;
            }
            AircraftType type = aircraftDAO.findById(c, f.getAircraftTypeId());
            List<FlightFare> flightFares = fareDAO.flightFares(c, f.getId());
            int total = SeatMapService.capacity(type, "ECONOMY") + SeatMapService.capacity(type, "BUSINESS");
            int target = Math.min(passengerCount, (int) Math.round(total * (0.2 + 0.2 * rnd.nextDouble())));
            List<Integer> pool = new ArrayList<>(passengerIds);
            Collections.shuffle(pool, rnd);
            int next = 0;
            for (String cabin : new String[]{"BUSINESS", "ECONOMY"}) {
                List<FlightFare> fares = flightFares.stream()
                        .filter(ff -> fareTypes.get(ff.getFareCode()).getCabinClass().equals(cabin)).toList();
                List<String> freeSeats = new ArrayList<>(SeatMapService.buildSeats(type).stream()
                        .filter(st -> st.cabinClass().equals(cabin)).map(st -> st.number()).toList());
                Collections.shuffle(freeSeats, rnd);
                int cabinTarget = (int) Math.round((double) target * SeatMapService.capacity(type, cabin) / total);
                for (int i = 0; i < cabinTarget && next < pool.size() && !fares.isEmpty(); i++) {
                    FlightFare fare = fares.get(rnd.nextInt(fares.size()));
                    String seat = rnd.nextDouble() < 0.7 && !freeSeats.isEmpty() ? freeSeats.remove(0) : null;
                    try {
                        bookings.create(c, agent,
                                new CreateBookingRequest(f.getId(), fare.getFareCode(), seat, pool.get(next++)));
                    } catch (ApiException e) {
                        // бронь не создана (например, место занято) — пропускаем
                    }
                }
            }
        }
    }

    private static Flight newFlight(String number, String fromCity, String fromAirport, String toCity,
                                    String toAirport, LocalDateTime dep, int minutes, int aircraftTypeId) {
        Flight f = new Flight();
        f.setFlightNumber(number);
        f.setAirline("Belavia");
        f.setDepartureCity(fromCity);
        f.setDepartureAirport(fromAirport);
        f.setArrivalCity(toCity);
        f.setArrivalAirport(toAirport);
        f.setDepartureTime(Times.format(dep));
        f.setArrivalTime(Times.format(dep.plusMinutes(minutes)));
        f.setStatus("SCHEDULED");
        f.setAircraftTypeId(aircraftTypeId);
        return f;
    }

    // Стандарт ±10 % от базы (150–320 BYN), Лайт −20 %, Бизнес ×2,8: итого 120–900 BYN.
    private static Map<String, Double> prices(int base, Random rnd) {
        long standard = Math.round(base * (0.9 + 0.2 * rnd.nextDouble()) / 5) * 5;
        standard = Math.max(150, Math.min(320, standard));
        Map<String, Double> prices = new LinkedHashMap<>();
        prices.put("ECO_LIGHT", (double) Math.round(standard * 0.8));
        prices.put("ECO_STANDARD", (double) standard);
        prices.put("BUSINESS", (double) Math.round(standard * 2.8));
        return prices;
    }

    private static AircraftType aircraftType(String code, String name, int businessRows, String businessLayout,
                                             int economyRows, String economyLayout, String exitRows, int desks) {
        AircraftType t = new AircraftType();
        t.setCode(code);
        t.setName(name);
        t.setBusinessRows(businessRows);
        t.setBusinessLayout(businessLayout);
        t.setEconomyRows(economyRows);
        t.setEconomyLayout(economyLayout);
        t.setExitRows(exitRows);
        t.setCheckinDesks(desks);
        return t;
    }

    private static FareType fareType(String code, String name, String cabin, int bags, int bagKg, int carryOnKg,
                                     boolean freeSeat, boolean refundable) {
        FareType f = new FareType();
        f.setCode(code);
        f.setName(name);
        f.setCabinClass(cabin);
        f.setCheckedBags(bags);
        f.setBagMaxKg(bagKg);
        f.setCarryOnKg(carryOnKg);
        f.setFreeSeatChoice(freeSeat);
        f.setRefundable(refundable);
        return f;
    }
}
