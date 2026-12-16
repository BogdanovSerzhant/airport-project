package airport.server.service;

import airport.common.Times;
import airport.common.dto.BoardingPassDto;
import airport.common.dto.CheckInRequest;
import airport.common.model.Booking;
import airport.common.model.CheckIn;
import airport.common.model.FareType;
import airport.common.model.Flight;
import airport.common.model.Passenger;
import airport.server.Config;
import airport.server.dao.BookingDAO;
import airport.server.dao.CheckInDAO;
import airport.server.dao.FareDAO;
import airport.server.dao.FlightDAO;
import airport.server.dao.PassengerDAO;
import airport.server.database.DatabaseConnection;
import airport.server.http.ApiException;
import airport.server.http.Session;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Duration;
import java.time.LocalDateTime;

// Регистрация на рейс: онлайн (пассажир) и на стойке (агент), посадочный талон (§6.5).
public class CheckInService {
    private final BookingService bookings;
    private final BookingDAO bookingDAO = new BookingDAO();
    private final CheckInDAO checkInDAO = new CheckInDAO();
    private final FlightDAO flightDAO = new FlightDAO();
    private final FareDAO fareDAO = new FareDAO();
    private final PassengerDAO passengerDAO = new PassengerDAO();
    private final SeatMapService seatMap = new SeatMapService();

    public CheckInService(BookingService bookings) {
        this.bookings = bookings;
    }

    // null — регистрация открыта, иначе причина.
    public static String checkWindow(String channel, LocalDateTime effDep, LocalDateTime now) {
        boolean online = "ONLINE".equals(channel);
        Duration open = online ? Config.ONLINE_OPEN : Config.COUNTER_OPEN;
        Duration close = online ? Config.ONLINE_CLOSE : Config.COUNTER_CLOSE;
        LocalDateTime from = effDep.minus(open);
        LocalDateTime to = effDep.minus(close);
        if (now.isBefore(from)) {
            return "Регистрация откроется " + clock(from, now);
        }
        if (!now.isBefore(to)) {
            return "Регистрация закрыта в " + clock(to, now);
        }
        return null;
    }

    // «в 14:30», для другого дня — «16.12 в 14:30».
    private static String clock(LocalDateTime t, LocalDateTime now) {
        String time = String.format("%02d:%02d", t.getHour(), t.getMinute());
        if (t.toLocalDate().equals(now.toLocalDate())) {
            return "в " + time;
        }
        return String.format("%02d.%02d в %s", t.getDayOfMonth(), t.getMonthValue(), time);
    }

    public BoardingPassDto checkIn(Session user, int bookingId, CheckInRequest req) {
        synchronized (BookingService.LOCK) {
            return DatabaseConnection.inTransaction(c -> checkIn(c, user, bookingId, req));
        }
    }

    private BoardingPassDto checkIn(Connection c, Session user, int bookingId, CheckInRequest req)
            throws SQLException {
        Booking b = bookings.loadOwned(c, user, bookingId);
        boolean passenger = "PASSENGER".equals(user.role());
        String channel = passenger ? "ONLINE" : "COUNTER";
        if (req.channel() != null && !req.channel().equals(channel)) {
            throw new ApiException(403, passenger ? "Пассажир может зарегистрироваться только онлайн"
                    : "Сотрудник регистрирует только на стойке");
        }
        if (!passenger && !req.documentChecked()) {
            throw new ApiException(400, "Проверьте документ");
        }
        if ("CHECKED_IN".equals(b.getStatus()) || "BOARDED".equals(b.getStatus())) {
            throw new ApiException(409, "Уже зарегистрирован");
        }
        if (!"CONFIRMED".equals(b.getStatus())) {
            throw new ApiException(409, "Регистрация недоступна: бронь не подтверждена");
        }
        Flight flight = flightDAO.findById(c, b.getFlightId());
        if (!Config.HOME_CITY.equals(flight.getDepartureCity())) {
            throw new ApiException(409, "Регистрация — в аэропорту вылета");
        }
        if (!"SCHEDULED".equals(flight.getStatus()) && !"DELAYED".equals(flight.getStatus())) {
            throw new ApiException(409, "Регистрация на этот рейс недоступна");
        }
        LocalDateTime effDep = FlightTimes.effectiveDeparture(flight);
        String reason = checkWindow(channel, effDep, LocalDateTime.now());
        if (reason != null) {
            throw new ApiException(409, reason);
        }

        FareType fare = fareDAO.fareType(c, b.getFareCode());
        String seat = b.getSeatNumber();
        String requested = req.seatNumber() == null || req.seatNumber().isBlank() ? null : req.seatNumber().trim();
        try {
            if (requested != null && !requested.equals(seat)) {
                seatMap.validateSeat(c, flight, requested, fare.getCabinClass());
                double fee = b.getSeatFee();
                if (passenger && !fare.isFreeSeatChoice()) {
                    fee = Config.SEAT_FEE;
                }
                bookingDAO.updateSeat(c, bookingId, requested, fee);
                seat = requested;
            } else if (seat == null) {
                seat = seatMap.autoAssign(c, flight, fare.getCabinClass());
                bookingDAO.updateSeat(c, bookingId, seat, 0);
            }
        } catch (SQLException e) {
            throw new ApiException(409, "Место " + (requested != null ? requested : seat) + " уже занято");
        }
        bookingDAO.updateStatus(c, bookingId, "CHECKED_IN", b.getRefund());

        String code;
        do {
            code = BookingService.generatePnr(8);
        } while (checkInDAO.findByCode(c, code) != null);
        CheckIn ci = new CheckIn();
        ci.setBookingId(bookingId);
        ci.setChannel(channel);
        ci.setCheckedInAt(Times.format(LocalDateTime.now()));
        ci.setAgentId(passenger ? null : user.userId());
        ci.setDocumentChecked(!passenger);
        ci.setBoardingPassCode(code);
        checkInDAO.insert(c, ci);
        return pass(c, b, flight, fare, seat, ci);
    }

    public BoardingPassDto boardingPass(Session user, int bookingId) {
        return DatabaseConnection.read(c -> {
            Booking b = bookings.loadOwned(c, user, bookingId);
            CheckIn ci = checkInDAO.findByBooking(c, bookingId);
            if (ci == null || !("CHECKED_IN".equals(b.getStatus()) || "BOARDED".equals(b.getStatus()))) {
                throw new ApiException(409, "Посадочный талон доступен после регистрации");
            }
            Flight flight = flightDAO.findById(c, b.getFlightId());
            return pass(c, b, flight, fareDAO.fareType(c, b.getFareCode()), b.getSeatNumber(), ci);
        });
    }

    private BoardingPassDto pass(Connection c, Booking b, Flight flight, FareType fare, String seat, CheckIn ci)
            throws SQLException {
        Passenger p = passengerDAO.findById(c, b.getPassengerId());
        LocalDateTime dep = FlightTimes.effectiveDeparture(flight);
        return new BoardingPassDto(p.getLastName() + " " + p.getFirstName(), flight.getFlightNumber(),
                flight.getDepartureCity(), flight.getArrivalCity(), Times.format(dep),
                Times.format(dep.minus(Config.BOARDING_BEFORE)), flight.getGate(), seat, fare.getCabinClass(),
                ci.getBoardingPassCode(), b.getPnr(), fare.getCarryOnKg(),
                "ONLINE".equals(ci.getChannel()) && fare.getCheckedBags() > 0,
                Times.format(FlightTimes.effectiveArrival(flight)));
    }
}
