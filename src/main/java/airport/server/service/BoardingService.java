package airport.server.service;

import airport.common.Times;
import airport.common.dto.CloseBoardingResult;
import airport.common.dto.GateFlight;
import airport.common.dto.LoadSheet;
import airport.common.dto.ScanResult;
import airport.common.model.AircraftType;
import airport.common.model.Booking;
import airport.common.model.CheckIn;
import airport.common.model.Flight;
import airport.common.model.Passenger;
import airport.server.Config;
import airport.server.dao.AircraftTypeDAO;
import airport.server.dao.BoardingDAO;
import airport.server.dao.BookingDAO;
import airport.server.dao.CheckInDAO;
import airport.server.dao.FlightDAO;
import airport.server.dao.PassengerDAO;
import airport.server.database.DatabaseConnection;
import airport.server.http.ApiException;
import airport.server.http.Session;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

// Посадка у гейта (§6.7): начало посадки, проверка талона, завершение с «не явился» и снятием багажа, ведомость.
public class BoardingService {
    private static final Duration GATE_AHEAD = Duration.ofHours(3);
    private static final Map<String, String> STATUS_LABEL = Map.of(
            "SCHEDULED", "По расписанию", "DELAYED", "Задержан", "BOARDING", "Посадка",
            "DEPARTED", "Вылетел", "ARRIVED", "Прибыл", "CANCELLED", "Отменён");

    private final BoardingDAO dao = new BoardingDAO();
    private final FlightDAO flightDAO = new FlightDAO();
    private final BookingDAO bookingDAO = new BookingDAO();
    private final CheckInDAO checkInDAO = new CheckInDAO();
    private final PassengerDAO passengerDAO = new PassengerDAO();
    private final AircraftTypeDAO aircraftDAO = new AircraftTypeDAO();

    // Рейсы для гейта: вылеты из Минска в посадке и ожидающие посадки в ближайшие 3 часа.
    public List<GateFlight> gateList(LocalDateTime now) {
        return DatabaseConnection.read(c -> {
            List<GateFlight> list = new ArrayList<>();
            LocalDate day = now.toLocalDate();
            for (Flight f : flightDAO.findByDateRange(c, day.minusDays(1), day.plusDays(1))) {
                if (!Config.HOME_CITY.equals(f.getDepartureCity())) {
                    continue;
                }
                LocalDateTime dep = FlightTimes.effectiveDeparture(f);
                boolean boarding = "BOARDING".equals(f.getStatus());
                boolean waiting = ("SCHEDULED".equals(f.getStatus()) || "DELAYED".equals(f.getStatus()))
                        && dep.isBefore(now.plus(GATE_AHEAD)) && dep.isAfter(now.minus(Config.BOARD_PAST));
                if (boarding || waiting) {
                    list.add(new GateFlight(f.getId(), f.getFlightNumber(), f.getDepartureCity(),
                            f.getArrivalCity(), f.getDepartureTime(), f.getEstimatedDeparture(),
                            f.getArrivalTime(), f.getStatus(), f.getGate()));
                }
            }
            list.sort(java.util.Comparator.comparing(GateFlight::departureTime));
            return list;
        });
    }

    public Flight startBoarding(Session user, int flightId) {
        requireStaff(user);
        synchronized (BookingService.LOCK) {
            return DatabaseConnection.inTransaction(c -> {
                Flight f = requireFlight(c, flightId);
                if (!Config.HOME_CITY.equals(f.getDepartureCity())) {
                    throw new ApiException(409, "Посадка бывает только на рейсах из города " + Config.HOME_CITY);
                }
                if (dao.startBoarding(c, flightId, Config.HOME_CITY) == 0) {
                    throw new ApiException(409, "BOARDING".equals(f.getStatus()) ? "Посадка уже начата"
                            : transitionError(f.getStatus(), "Посадка"));
                }
                String msg = f.getGate() == null ? "Началась посадка" : "Началась посадка, выход " + f.getGate();
                FlightEventService.log(c, flightId, "BOARDING_STARTED", msg, user.userId());
                return flightDAO.findById(c, flightId);
            });
        }
    }

    // Отказ при сканировании — обычный ответ с ok = false (§6.7).
    public ScanResult scan(Session user, int flightId, String code) {
        requireStaff(user);
        String normalized = code == null ? "" : code.trim().toUpperCase();
        synchronized (BookingService.LOCK) {
            return DatabaseConnection.inTransaction(c -> {
                CheckIn ci = normalized.isEmpty() ? null : checkInDAO.findByCode(c, normalized);
                if (ci == null) {
                    return refuse("Код не найден");
                }
                Booking b = bookingDAO.findById(c, ci.getBookingId());
                if (b.getFlightId() != flightId) {
                    Flight other = flightDAO.findById(c, b.getFlightId());
                    return refuse("Талон с другого рейса: " + other.getFlightNumber());
                }
                Flight f = requireFlight(c, flightId);
                if (!"BOARDING".equals(f.getStatus())) {
                    return refuse("Посадка не начата");
                }
                if ("BOARDED".equals(b.getStatus())) {
                    return refuse("Уже на борту");
                }
                if (dao.markBoarded(c, b.getId()) == 0) {
                    return refuse("Бронь отменена");
                }
                checkInDAO.setBoarded(c, b.getId(), Times.format(LocalDateTime.now()));
                return new ScanResult(true, "Можно на борт", shortName(passengerDAO.findById(c, b.getPassengerId())),
                        b.getSeatNumber());
            });
        }
    }

    // userId = null означает «система». allowFromScheduled = true — только для автопилота (§6.14).
    public CloseBoardingResult closeBoarding(int flightId, LocalDateTime actualDeparture, Integer userId,
                                             boolean allowFromScheduled) {
        synchronized (BookingService.LOCK) {
            return DatabaseConnection.inTransaction(c -> {
                Flight f = requireFlight(c, flightId);
                if (dao.depart(c, flightId, Config.HOME_CITY, Times.format(actualDeparture),
                        allowFromScheduled) == 0) {
                    throw new ApiException(409, "DEPARTED".equals(f.getStatus()) ? "Рейс уже вылетел"
                            : transitionError(f.getStatus(), "Вылетел"));
                }
                CloseBoardingResult result = new CloseBoardingResult(dao.checkedInPassengers(c, flightId),
                        dao.bagsOfCheckedIn(c, flightId));
                dao.offloadBagsOfCheckedIn(c, flightId);
                dao.markNoShow(c, flightId);
                FlightEventService.log(c, flightId, "DEPARTED",
                        "Вылетел в " + Times.format(actualDeparture).substring(11), userId);
                return result;
            });
        }
    }

    public LoadSheet loadSheet(Session user, int flightId) {
        requireStaff(user);
        return DatabaseConnection.read(c -> {
            Flight f = requireFlight(c, flightId);
            AircraftType type = aircraftDAO.findById(c, f.getAircraftTypeId());
            double[] bags = dao.acceptedBags(c, flightId);
            return new LoadSheet(
                    dao.countBookings(c, flightId, "CONFIRMED", "CHECKED_IN", "BOARDED", "NO_SHOW"),
                    dao.countBookings(c, flightId, "CHECKED_IN", "BOARDED", "NO_SHOW"),
                    dao.countBookings(c, flightId, "BOARDED"),
                    dao.countBookings(c, flightId, "NO_SHOW"),
                    (int) bags[0], bags[1],
                    SeatMapService.capacity(type, "ECONOMY"), SeatMapService.capacity(type, "BUSINESS"));
        });
    }

    private Flight requireFlight(Connection c, int flightId) throws SQLException {
        Flight f = flightDAO.findById(c, flightId);
        if (f == null) {
            throw new ApiException(404, "Рейс не найден");
        }
        return f;
    }

    private static ScanResult refuse(String message) {
        return new ScanResult(false, message, null, null);
    }

    private static String shortName(Passenger p) {
        return p.getLastName() + " " + p.getFirstName().charAt(0) + ".";
    }

    private static String transitionError(String from, String to) {
        return "Нельзя перевести рейс из «" + STATUS_LABEL.getOrDefault(from, from) + "» в «" + to + "»";
    }

    private static void requireStaff(Session user) {
        if (!"AGENT".equals(user.role()) && !"ADMIN".equals(user.role())) {
            throw new ApiException(403, "Недостаточно прав");
        }
    }
}
