package airport.server.service;

import airport.common.Times;
import airport.common.model.AircraftType;
import airport.common.model.Flight;
import airport.server.Config;
import airport.server.dao.AircraftTypeDAO;
import airport.server.dao.FlightDAO;
import airport.server.http.ApiException;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

// Гейты, стойки регистрации и ленты (§6.12).
public class ResourceService {
    private static final FlightDAO FLIGHTS = new FlightDAO();
    private static final AircraftTypeDAO AIRCRAFT = new AircraftTypeDAO();
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");

    public record Interval(LocalDateTime start, LocalDateTime end) {
    }

    // ---- чистые функции ----

    public static boolean overlaps(LocalDateTime aStart, LocalDateTime aEnd, LocalDateTime bStart, LocalDateTime bEnd) {
        return aStart.isBefore(bEnd) && bStart.isBefore(aEnd);
    }

    public static boolean desksOverlap(int aFrom, int aTo, int bFrom, int bTo) {
        return aFrom <= bTo && bFrom <= aTo;
    }

    public static Interval gateInterval(Flight f) {
        LocalDateTime dep = FlightTimes.effectiveDeparture(f);
        return new Interval(dep.minus(Config.GATE_BEFORE), dep.plus(Config.GATE_AFTER));
    }

    public static Interval deskInterval(Flight f) {
        LocalDateTime dep = FlightTimes.effectiveDeparture(f);
        return new Interval(dep.minus(Config.COUNTER_OPEN), dep.minus(Config.COUNTER_CLOSE));
    }

    // Лента занята от фактического прилёта (если его ещё нет — от ожидаемого).
    public static Interval beltInterval(Flight f) {
        LocalDateTime start = f.getActualArrival() != null
                ? Times.parse(f.getActualArrival()) : FlightTimes.effectiveArrival(f);
        return new Interval(start, start.plus(Config.BELT_DURATION));
    }

    // ---- поиск конфликтов ----

    public Flight findGateConflict(Connection c, String gate, Interval interval, Integer excludeFlightId)
            throws SQLException {
        for (Flight other : departuresAround(c, interval, excludeFlightId)) {
            if (gate.equals(other.getGate())) {
                Interval o = gateInterval(other);
                if (overlaps(interval.start(), interval.end(), o.start(), o.end())) {
                    return other;
                }
            }
        }
        return null;
    }

    public Flight findDeskConflict(Connection c, int from, int to, Interval interval, Integer excludeFlightId)
            throws SQLException {
        for (Flight other : departuresAround(c, interval, excludeFlightId)) {
            if (other.getDeskFrom() != null && other.getDeskTo() != null
                    && desksOverlap(from, to, other.getDeskFrom(), other.getDeskTo())) {
                Interval o = deskInterval(other);
                if (overlaps(interval.start(), interval.end(), o.start(), o.end())) {
                    return other;
                }
            }
        }
        return null;
    }

    // Первый свободный гейт 1..GATES или null.
    public String freeGate(Connection c, Interval interval, Integer excludeFlightId) throws SQLException {
        for (int g = 1; g <= Config.GATES; g++) {
            if (findGateConflict(c, String.valueOf(g), interval, excludeFlightId) == null) {
                return String.valueOf(g);
            }
        }
        return null;
    }

    // Первый свободный блок [d, d+count-1] или null.
    public int[] freeDesks(Connection c, int count, Interval interval, Integer excludeFlightId) throws SQLException {
        for (int d = 1; d <= Config.DESKS - count + 1; d++) {
            if (findDeskConflict(c, d, d + count - 1, interval, excludeFlightId) == null) {
                return new int[]{d, d + count - 1};
            }
        }
        return null;
    }

    // Не отменённые вылеты из Минска за день вылета ± 1 день (интервалы короткие, этого достаточно).
    private java.util.List<Flight> departuresAround(Connection c, Interval interval, Integer excludeFlightId)
            throws SQLException {
        LocalDate day = interval.start().toLocalDate();
        java.util.List<Flight> result = new java.util.ArrayList<>();
        for (Flight f : FLIGHTS.findByDateRange(c, day.minusDays(1), interval.end().toLocalDate().plusDays(1))) {
            if (Config.HOME_CITY.equals(f.getDepartureCity()) && !"CANCELLED".equals(f.getStatus())
                    && (excludeFlightId == null || f.getId() != excludeFlightId)) {
                result.add(f);
            }
        }
        return result;
    }

    // ---- назначение при создании ----

    // Вылет из Минска: пустые гейт/стойки назначаются автоматически, указанные проверяются (409 при конфликте).
    // Прилёт: ресурсы не назначаются (лента — при «Прибыл»).
    public void assignOnCreate(Connection c, Flight f, Integer userId) throws SQLException {
        if (!Config.HOME_CITY.equals(f.getDepartureCity())) {
            return;
        }
        boolean gateGiven = f.getGate() != null && !f.getGate().isBlank();
        boolean desksGiven = f.getDeskFrom() != null && f.getDeskTo() != null;
        String missing = "";

        Interval gi = gateInterval(f);
        if (gateGiven) {
            int g = parseGate(f.getGate());
            f.setGate(String.valueOf(g));
            Flight other = findGateConflict(c, f.getGate(), gi, f.getId());
            if (other != null) {
                throw new ApiException(409, "Гейт " + f.getGate() + " занят рейсом " + other.getFlightNumber()
                        + " (" + format(gateInterval(other)) + ")");
            }
        } else {
            f.setGate(freeGate(c, gi, f.getId()));
            if (f.getGate() == null) {
                missing += "гейт";
            }
        }

        Interval di = deskInterval(f);
        if (desksGiven) {
            if (f.getDeskFrom() < 1 || f.getDeskTo() > Config.DESKS || f.getDeskFrom() > f.getDeskTo()) {
                throw new ApiException(400, "Стойки должны быть в диапазоне 1–" + Config.DESKS);
            }
            Flight other = findDeskConflict(c, f.getDeskFrom(), f.getDeskTo(), di, f.getId());
            if (other != null) {
                throw new ApiException(409, "Стойки " + f.getDeskFrom() + "–" + f.getDeskTo() + " заняты рейсом "
                        + other.getFlightNumber() + " (" + format(deskInterval(other)) + ")");
            }
        } else {
            AircraftType type = AIRCRAFT.findById(c, f.getAircraftTypeId());
            int[] block = freeDesks(c, type.getCheckinDesks(), di, f.getId());
            if (block == null) {
                f.setDeskFrom(null);
                f.setDeskTo(null);
                missing += (missing.isEmpty() ? "" : " и ") + "стойки";
            } else {
                f.setDeskFrom(block[0]);
                f.setDeskTo(block[1]);
            }
        }

        FLIGHTS.update(c, f);
        if (!missing.isEmpty()) {
            FlightEventService.log(c, f.getId(), "RESOURCE_MISSING",
                    "Нет свободных ресурсов (" + missing + ") — назначьте вручную", userId);
        }
    }

    private static int parseGate(String gate) {
        try {
            int g = Integer.parseInt(gate.trim());
            if (g >= 1 && g <= Config.GATES) {
                return g;
            }
        } catch (NumberFormatException ignored) {
            // обрабатывается ниже
        }
        throw new ApiException(400, "Гейт должен быть числом от 1 до " + Config.GATES);
    }

    private static String format(Interval i) {
        return i.start().format(CLOCK) + "–" + i.end().format(CLOCK);
    }
}
