package airport.server.service;

import airport.common.Times;
import airport.common.dto.BookingCreated;
import airport.common.dto.BookingView;
import airport.common.dto.CancelResult;
import airport.common.dto.CreateBookingRequest;
import airport.common.model.AircraftType;
import airport.common.model.Booking;
import airport.common.model.FareType;
import airport.common.model.Flight;
import airport.common.model.FlightFare;
import airport.server.Config;
import airport.server.dao.AircraftTypeDAO;
import airport.server.dao.BookingDAO;
import airport.server.dao.FareDAO;
import airport.server.dao.FlightDAO;
import airport.server.dao.PassengerDAO;
import airport.server.database.DatabaseConnection;
import airport.server.http.ApiException;
import airport.server.http.Session;

import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

// Бронирование: создание с защитой от гонки, отмена, смена места, поиск (§6.4).
public class BookingService {
    // Один процесс сервера — общего Java-замка достаточно; уникальные индексы — вторая линия защиты.
    public static final Object LOCK = new Object();

    private static final String PNR_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final BookingDAO bookingDAO = new BookingDAO();
    private final FlightDAO flightDAO = new FlightDAO();
    private final FareDAO fareDAO = new FareDAO();
    private final PassengerDAO passengerDAO = new PassengerDAO();
    private final AircraftTypeDAO aircraftDAO = new AircraftTypeDAO();
    private final SeatMapService seatMap = new SeatMapService();

    public BookingCreated create(Session user, CreateBookingRequest req) {
        synchronized (LOCK) {
            return DatabaseConnection.inTransaction(c -> create(c, user, req));
        }
    }

    // Вариант для вызова внутри чужой транзакции (демо-данные); замок берёт вызывающий.
    public BookingCreated create(Connection c, Session user, CreateBookingRequest req) throws SQLException {
        int passengerId = resolvePassenger(user, req);
        if (passengerDAO.findById(c, passengerId) == null) {
            throw new ApiException(404, "Пассажир не найден");
        }
        Flight flight = flightDAO.findById(c, req.flightId());
        if (flight == null) {
            throw new ApiException(404, "Рейс не найден");
        }
        requireOpenForChanges(flight, "Бронирование на этот рейс закрыто");
        FlightFare flightFare = req.fareCode() == null ? null : fareDAO.flightFares(c, flight.getId()).stream()
                .filter(f -> f.getFareCode().equals(req.fareCode())).findFirst().orElse(null);
        if (flightFare == null) {
            throw new ApiException(400, "Тариф недоступен на этом рейсе");
        }
        FareType fare = fareDAO.fareType(c, flightFare.getFareCode());
        AircraftType type = aircraftDAO.findById(c, flight.getAircraftTypeId());
        int active = bookingDAO.countActiveByClass(c, flight.getId()).getOrDefault(fare.getCabinClass(), 0);
        if (SeatMapService.capacity(type, fare.getCabinClass()) - active <= 0) {
            throw new ApiException(409, "Нет свободных мест в выбранном классе");
        }
        String seat = req.seatNumber() == null || req.seatNumber().isBlank() ? null : req.seatNumber().trim();
        double seatFee = 0;
        if (seat != null) {
            seatMap.validateSeat(c, flight, seat, fare.getCabinClass());
            seatFee = fare.isFreeSeatChoice() ? 0 : Config.SEAT_FEE;
        }
        String pnr;
        do {
            pnr = generatePnr();
        } while (bookingDAO.findByPnr(c, pnr) != null);

        Booking b = new Booking();
        b.setPnr(pnr);
        b.setPassengerId(passengerId);
        b.setFlightId(flight.getId());
        b.setFareCode(fare.getCode());
        b.setSeatNumber(seat);
        b.setFarePrice(flightFare.getPrice());
        b.setSeatFee(seatFee);
        b.setStatus("CONFIRMED");
        b.setCreatedAt(Times.format(LocalDateTime.now()));
        b.setCreatedBy(user.userId());
        int id;
        try {
            id = bookingDAO.insert(c, b);
        } catch (SQLException e) {
            throw uniqueViolation(e, seat);
        }
        return new BookingCreated(id, pnr, seat, b.getFarePrice(), seatFee, b.getFarePrice() + seatFee, "CONFIRMED");
    }

    public CancelResult cancel(Session user, int id) {
        synchronized (LOCK) {
            return DatabaseConnection.inTransaction(c -> {
                Booking b = loadOwned(c, user, id);
                if (!"CONFIRMED".equals(b.getStatus())) {
                    throw new ApiException(409, "Бронь нельзя отменить в статусе «" + statusName(b.getStatus()) + "»");
                }
                FareType fare = fareDAO.fareType(c, b.getFareCode());
                double refund = fare.isRefundable() ? b.getFarePrice() + b.getSeatFee() : 0;
                bookingDAO.updateStatus(c, id, "CANCELLED", refund);
                return new CancelResult(refund);
            });
        }
    }

    public BookingView changeSeat(Session user, int id, String seat) {
        if (seat == null || seat.isBlank()) {
            throw new ApiException(400, "Укажите место");
        }
        String newSeat = seat.trim();
        synchronized (LOCK) {
            return DatabaseConnection.inTransaction(c -> {
                Booking b = loadOwned(c, user, id);
                if (!"CONFIRMED".equals(b.getStatus())) {
                    throw new ApiException(409, "Место можно менять только у подтверждённой брони");
                }
                Flight flight = flightDAO.findById(c, b.getFlightId());
                requireOpenForChanges(flight, "Менять место на этом рейсе уже нельзя");
                FareType fare = fareDAO.fareType(c, b.getFareCode());
                if (!newSeat.equals(b.getSeatNumber())) {
                    seatMap.validateSeat(c, flight, newSeat, fare.getCabinClass());
                    double fee = fare.isFreeSeatChoice() ? 0 : Config.SEAT_FEE;
                    try {
                        bookingDAO.updateSeat(c, id, newSeat, fee);
                    } catch (SQLException e) {
                        throw uniqueViolation(e, newSeat);
                    }
                }
                return bookingDAO.viewById(c, id);
            });
        }
    }

    public List<BookingView> find(String query) {
        if (query == null || query.isBlank()) {
            throw new ApiException(400, "Введите PNR, фамилию или паспорт");
        }
        return DatabaseConnection.read(c -> bookingDAO.findView(c, query.trim()));
    }

    public List<BookingView> my(Session user) {
        if (!"PASSENGER".equals(user.role())) {
            throw new ApiException(403, "Недостаточно прав");
        }
        if (user.passengerId() == null) {
            return Collections.emptyList();
        }
        return DatabaseConnection.read(c -> bookingDAO.myViews(c, user.passengerId())).stream()
                .map(BookingService::withOnlineHint).toList();
    }

    // Подсказка онлайн-регистрации (результат checkWindow); null — окно открыто или регистрация неприменима.
    private static BookingView withOnlineHint(BookingView v) {
        String hint = null;
        if (v.checkInAvailable()) {
            boolean flightOk = "SCHEDULED".equals(v.flightStatus()) || "DELAYED".equals(v.flightStatus());
            hint = flightOk ? CheckInService.checkWindow("ONLINE", Times.parse(v.departureTime()),
                    LocalDateTime.now()) : "Регистрация на этот рейс недоступна";
        }
        return new BookingView(v.id(), v.pnr(), v.passengerId(), v.passengerName(), v.passport(), v.flightId(),
                v.flightNumber(), v.from(), v.to(), v.departureTime(), v.arrivalTime(), v.flightStatus(),
                v.fareCode(), v.fareName(), v.cabinClass(), v.seatNumber(), v.farePrice(), v.seatFee(), v.total(),
                v.status(), v.refund(), hint, v.checkInAvailable(), v.checkInNote());
    }

    private int resolvePassenger(Session user, CreateBookingRequest req) {
        if ("PASSENGER".equals(user.role())) {
            if (user.passengerId() == null) {
                throw new ApiException(403, "Недостаточно прав");
            }
            return user.passengerId();
        }
        if ("AGENT".equals(user.role()) || "ADMIN".equals(user.role())) {
            if (req.passengerId() == null) {
                throw new ApiException(400, "Укажите пассажира");
            }
            return req.passengerId();
        }
        throw new ApiException(403, "Недостаточно прав");
    }

    Booking loadOwned(Connection c, Session user, int id) throws SQLException {
        Booking b = bookingDAO.findById(c, id);
        if (b == null) {
            throw new ApiException(404, "Бронь не найдена");
        }
        boolean staff = "AGENT".equals(user.role()) || "ADMIN".equals(user.role());
        boolean owner = "PASSENGER".equals(user.role()) && user.passengerId() != null
                && user.passengerId() == b.getPassengerId();
        if (!staff && !owner) {
            throw new ApiException(403, "Недостаточно прав");
        }
        return b;
    }

    // Рейс не отменён/не вылетел и до вылета не меньше BOOKING_CLOSE.
    private static void requireOpenForChanges(Flight flight, String message) {
        boolean statusOk = "SCHEDULED".equals(flight.getStatus()) || "DELAYED".equals(flight.getStatus());
        if (!statusOk || LocalDateTime.now().plus(Config.BOOKING_CLOSE).isAfter(FlightTimes.effectiveDeparture(flight))) {
            throw new ApiException(409, message);
        }
    }

    static String generatePnr() {
        return generatePnr(6);
    }

    // Случайный код из алфавита PNR (бронь — 6 символов, посадочный талон — 8).
    public static String generatePnr(int length) {
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(PNR_ALPHABET.charAt(RANDOM.nextInt(PNR_ALPHABET.length())));
        }
        return sb.toString();
    }

    // sqlite-jdbc: «UNIQUE constraint failed: bookings.flight_id, bookings.seat_number» (имени индекса в тексте нет).
    private static RuntimeException uniqueViolation(SQLException e, String seat) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            String m = t.getMessage();
            if (m == null) {
                continue;
            }
            if (m.contains("ux_booking_seat") || m.contains("bookings.seat_number")) {
                return new ApiException(409, "Место " + seat + " уже занято");
            }
            if (m.contains("ux_booking_passenger") || m.contains("bookings.passenger_id")) {
                return new ApiException(409, "У пассажира уже есть бронь на этот рейс");
            }
        }
        return new RuntimeException(e);
    }

    private static String statusName(String status) {
        return switch (status) {
            case "CHECKED_IN" -> "Зарегистрирован";
            case "BOARDED" -> "На борту";
            case "NO_SHOW" -> "Не явился";
            case "CANCELLED" -> "Отменено";
            case "CONFIRMED" -> "Подтверждено";
            default -> status;
        };
    }
}
