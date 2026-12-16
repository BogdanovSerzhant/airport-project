package airport.server.service;

import airport.common.Times;
import airport.common.dto.BoardLive;
import airport.common.dto.BoardRow;
import airport.common.model.Flight;
import airport.common.model.FlightEvent;
import airport.server.Config;
import airport.server.dao.FlightDAO;
import airport.server.dao.FlightEventDAO;
import airport.server.database.DatabaseConnection;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

// Табло вылетов и прилётов (§6.9).
public class BoardService {
    private static final int TICKER_MAX = 10;
    private static final List<String> TICKER_TYPES =
            List.of("DELAYED", "GATE_CHANGED", "GATE_AUTO_CHANGED", "CANCELLED", "BOARDING_STARTED");
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");
    private static final Map<String, String> REASONS = Map.of(
            "LATE_AIRCRAFT", "позднее прибытие ВС",
            "WEATHER", "метеоусловия",
            "TECHNICAL", "техническая причина",
            "AIRLINE", "решение авиакомпании",
            "OTHER", "иное");

    private final FlightDAO flightDAO = new FlightDAO();
    private final FlightEventDAO eventDAO = new FlightEventDAO();

    // type: DEPARTURES | ARRIVALS; рейсы выбранного дня, по плановому времени.
    public List<BoardRow> board(String type, LocalDate date) {
        boolean departure = "DEPARTURES".equals(type);
        LocalDateTime now = LocalDateTime.now();
        return DatabaseConnection.read(c -> {
            // Прилёт может попасть на соседний день относительно вылета.
            List<Flight> flights = flightDAO.findByDateRange(c, date.minusDays(1), date.plusDays(1));
            return flights.stream()
                    .filter(f -> departure ? Config.HOME_CITY.equals(f.getDepartureCity())
                            : Config.HOME_CITY.equals(f.getArrivalCity()))
                    .filter(f -> (departure ? f.getDepartureTime() : f.getArrivalTime())
                            .startsWith(date.toString()))
                    .sorted(Comparator.comparing(f -> departure ? f.getDepartureTime() : f.getArrivalTime()))
                    .map(f -> row(f, departure, now))
                    .toList();
        });
    }

    public BoardLive live(LocalDateTime now) {
        LocalDateTime from = now.minus(Config.BOARD_PAST);
        LocalDateTime to = now.plus(Config.BOARD_AHEAD);
        return DatabaseConnection.read(c -> {
            List<Flight> flights = flightDAO.findByDateRange(c, from.toLocalDate().minusDays(1),
                    to.toLocalDate().plusDays(1));
            List<Flight> deps = flights.stream()
                    .filter(f -> Config.HOME_CITY.equals(f.getDepartureCity()))
                    .filter(f -> inRange(FlightTimes.effectiveDeparture(f), from, to))
                    .sorted(Comparator.comparing(FlightTimes::effectiveDeparture))
                    .toList();
            List<Flight> arrs = flights.stream()
                    .filter(f -> Config.HOME_CITY.equals(f.getArrivalCity()))
                    .filter(f -> inRange(FlightTimes.effectiveArrival(f), from, to))
                    .sorted(Comparator.comparing(FlightTimes::effectiveArrival))
                    .toList();

            Map<Integer, String> cities = new java.util.HashMap<>();
            Map<Integer, Flight> byId = new java.util.HashMap<>();
            deps.forEach(f -> byId.put(f.getId(), f));
            arrs.forEach(f -> byId.put(f.getId(), f));
            deps.forEach(f -> cities.put(f.getId(), f.getArrivalCity()));
            arrs.forEach(f -> cities.put(f.getId(), f.getDepartureCity()));

            List<FlightEvent> events = eventDAO.findRecentByTypes(c, TICKER_TYPES,
                    Times.format(now.minus(Config.TICKER_PERIOD)));
            List<String> ticker = events.stream()
                    .filter(e -> byId.containsKey(e.getFlightId()))
                    .limit(TICKER_MAX)
                    .map(e -> byId.get(e.getFlightId()).getFlightNumber() + " " + cities.get(e.getFlightId())
                            + ": " + lowerFirst(e.getMessage()))
                    .collect(Collectors.toList());

            return new BoardLive(Times.format(now),
                    deps.stream().map(f -> row(f, true, now)).toList(),
                    arrs.stream().map(f -> row(f, false, now)).toList(),
                    ticker);
        });
    }

    // Чистая функция: {statusCode, statusLabel} по таблице §6.9; коды — по семантике DS §2 (R16).
    public static String[] statusLabel(Flight f, boolean departure, LocalDateTime now) {
        String status = f.getStatus();
        boolean delayed = "DELAYED".equals(status);
        LocalDateTime effDep = FlightTimes.effectiveDeparture(f);
        String delayedUntil = CLOCK.format(effDep);

        if ("CANCELLED".equals(status)) {
            return new String[]{"BAD", "Отменён"};
        }
        if ("ARRIVED".equals(status)) {
            Duration since = f.getActualArrival() == null ? Duration.ofDays(1)
                    : Duration.between(Times.parse(f.getActualArrival()), now);
            if (since.compareTo(Config.LANDED_LABEL) < 0) {
                return new String[]{"DONE", "Совершил посадку"};
            }
            if (since.compareTo(Config.BELT_DURATION) < 0 && f.getBaggageBelt() != null) {
                return new String[]{"INFO", "Выдача багажа: лента " + f.getBaggageBelt()};
            }
            return new String[]{"DONE", "Прибыл"};
        }
        if ("DEPARTED".equals(status)) {
            return new String[]{"DONE", "Вылетел"};
        }
        if ("BOARDING".equals(status)) {
            boolean ending = !now.isBefore(effDep.minus(Config.BOARDING_ENDING));
            String gate = f.getGate() == null ? "" : ", выход " + f.getGate();
            return ending ? new String[]{"WARN", "Посадка заканчивается" + gate}
                    : new String[]{"INFO", "Посадка" + gate};
        }
        if (departure) {
            if (!now.isBefore(effDep.minus(Config.COUNTER_CLOSE))) {
                return new String[]{"DONE", "Регистрация закрыта"};
            }
            if (!now.isBefore(effDep.minus(Config.COUNTER_OPEN))) {
                return delayed ? new String[]{"WARN", "Регистрация открыта, задержан до " + delayedUntil}
                        : new String[]{"OK", "Регистрация открыта"};
            }
        }
        if (delayed) {
            return new String[]{"WARN", "Задерживается до " + delayedUntil};
        }
        if (!departure && !FlightTimes.effectiveArrival(f).minusHours(1).isAfter(now)) {
            return new String[]{"OK", "Ожидается"};
        }
        return new String[]{"OK", "По расписанию"};
    }

    private static BoardRow row(Flight f, boolean departure, LocalDateTime now) {
        String[] st = statusLabel(f, departure, now);
        String scheduled = departure ? f.getDepartureTime() : f.getArrivalTime();
        LocalDateTime est = departure ? FlightTimes.effectiveDeparture(f) : FlightTimes.effectiveArrival(f);
        String desks = f.getDeskFrom() == null ? null
                : f.getDeskFrom() + "–" + (f.getDeskTo() == null ? f.getDeskFrom() : f.getDeskTo());
        return new BoardRow(f.getId(), scheduled, Times.format(est),
                departure ? f.getActualDeparture() : f.getActualArrival(),
                f.getFlightNumber(), f.getAirline(),
                departure ? f.getArrivalCity() : f.getDepartureCity(),
                f.getGate(), desks, f.getBaggageBelt(), reasonLabel(f.getDelayReason()), st[0], st[1]);
    }

    private static String reasonLabel(String reason) {
        return reason == null ? null : REASONS.getOrDefault(reason, reason);
    }

    private static boolean inRange(LocalDateTime t, LocalDateTime from, LocalDateTime to) {
        return !t.isBefore(from) && !t.isAfter(to);
    }

    private static String lowerFirst(String s) {
        return s == null || s.isEmpty() ? s : Character.toLowerCase(s.charAt(0)) + s.substring(1);
    }
}
