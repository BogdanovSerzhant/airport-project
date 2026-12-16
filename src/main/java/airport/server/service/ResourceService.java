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
import java.util.ArrayList;
import java.util.List;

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
        if ((f.getDeskFrom() == null) != (f.getDeskTo() == null)) {
            throw new ApiException(400, "Укажите обе стойки или оставьте блок пустым");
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
            AircraftType type = requireType(c, f.getAircraftTypeId());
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

    // После задержки: конфликтующий гейт или блок стоек переназначается только у этого рейса.
    public List<String> recheckAfterDelay(Connection c, Flight f, Integer userId) throws SQLException {
        List<String> warnings = new ArrayList<>();
        if (!Config.HOME_CITY.equals(f.getDepartureCity())) {
            return warnings;
        }
        boolean changed = false;
        if (f.getGate() != null && !f.getGate().isBlank()) {
            Flight other = findGateConflict(c, f.getGate(), gateInterval(f), f.getId());
            if (other != null) {
                String old = f.getGate();
                String free = freeGate(c, gateInterval(f), f.getId());
                if (free == null) {
                    f.setGate(null);
                    warnings.add(missing(c, f.getId(), "Нет свободного гейта — назначьте вручную", userId));
                } else {
                    f.setGate(free);
                    String msg = "Гейт изменён автоматически: " + old + " → " + free
                            + " (конфликт с " + other.getFlightNumber() + ")";
                    FlightEventService.log(c, f.getId(), "GATE_AUTO_CHANGED", msg, userId);
                    warnings.add(msg);
                }
                changed = true;
            }
        }
        if (f.getDeskFrom() != null && f.getDeskTo() != null) {
            Flight other = findDeskConflict(c, f.getDeskFrom(), f.getDeskTo(), deskInterval(f), f.getId());
            if (other != null) {
                String old = range(f.getDeskFrom(), f.getDeskTo());
                int count = f.getDeskTo() - f.getDeskFrom() + 1;
                int[] block = freeDesks(c, count, deskInterval(f), f.getId());
                if (block == null) {
                    f.setDeskFrom(null);
                    f.setDeskTo(null);
                    warnings.add(missing(c, f.getId(), "Нет свободных стоек — назначьте вручную", userId));
                } else {
                    f.setDeskFrom(block[0]);
                    f.setDeskTo(block[1]);
                    String msg = "Стойки: " + old + " → " + range(block[0], block[1]);
                    FlightEventService.log(c, f.getId(), "DESKS_CHANGED", msg, userId);
                    warnings.add(msg);
                }
                changed = true;
            }
        }
        if (changed) {
            FLIGHTS.update(c, f);
        }
        return warnings;
    }

    // Свободная лента, иначе та, чья занятость заканчивается раньше всех.
    public Integer assignBelt(Connection c, Flight f) throws SQLException {
        Interval want = beltInterval(f);
        Integer best = null;
        LocalDateTime bestEnd = null;
        for (int belt = 1; belt <= Config.BELTS; belt++) {
            LocalDateTime busyUntil = beltBusyUntil(c, belt, want, f.getId());
            if (busyUntil == null) {
                f.setBaggageBelt(belt);
                return belt;
            }
            if (bestEnd == null || busyUntil.isBefore(bestEnd)) {
                bestEnd = busyUntil;
                best = belt;
            }
        }
        f.setBaggageBelt(best);
        return best;
    }

    // Занятость гейтов, стоек или лент за день. type: GATE, DESK, BELT.
    public List<airport.common.dto.ResourceSlot> occupancy(Connection c, LocalDate date, String type)
            throws SQLException {
        if (!"GATE".equals(type) && !"DESK".equals(type) && !"BELT".equals(type)) {
            throw new ApiException(400, "Тип ресурса: GATE, DESK или BELT");
        }
        List<airport.common.dto.ResourceSlot> slots = new ArrayList<>();
        for (Flight f : FLIGHTS.findByDateRange(c, date.minusDays(1), date.plusDays(1))) {
            if ("CANCELLED".equals(f.getStatus())) {
                continue;
            }
            if ("GATE".equals(type) && Config.HOME_CITY.equals(f.getDepartureCity()) && f.getGate() != null) {
                addSlot(slots, date, f.getGate(), f.getFlightNumber(), gateInterval(f));
            } else if ("DESK".equals(type) && f.getDeskFrom() != null && f.getDeskTo() != null) {
                addSlot(slots, date, range(f.getDeskFrom(), f.getDeskTo()), f.getFlightNumber(), deskInterval(f));
            } else if ("BELT".equals(type) && Config.HOME_CITY.equals(f.getArrivalCity()) && f.getBaggageBelt() != null) {
                addSlot(slots, date, String.valueOf(f.getBaggageBelt()), f.getFlightNumber(), beltInterval(f));
            }
        }
        return slots;
    }

    public static String range(int from, int to) {
        return from == to ? String.valueOf(from) : from + "–" + to;
    }

    public AircraftType requireType(Connection c, int aircraftTypeId) throws SQLException {
        AircraftType type = AIRCRAFT.findById(c, aircraftTypeId);
        if (type == null) {
            throw new ApiException(400, "Укажите тип воздушного судна");
        }
        return type;
    }

    private String missing(Connection c, int flightId, String message, Integer userId) throws SQLException {
        FlightEventService.log(c, flightId, "RESOURCE_MISSING", message, userId);
        return message;
    }

    private LocalDateTime beltBusyUntil(Connection c, int belt, Interval want, int excludeId) throws SQLException {
        LocalDateTime until = null;
        LocalDate day = want.start().toLocalDate();
        for (Flight other : FLIGHTS.findByDateRange(c, day.minusDays(1), day.plusDays(1))) {
            if (other.getId() == excludeId || other.getBaggageBelt() == null || other.getBaggageBelt() != belt
                    || "CANCELLED".equals(other.getStatus())) {
                continue;
            }
            Interval o = beltInterval(other);
            if (!overlaps(want.start(), want.end(), o.start(), o.end())) {
                continue;
            }
            if (until == null || o.end().isAfter(until)) {
                until = o.end();
            }
        }
        return until;
    }

    private static void addSlot(List<airport.common.dto.ResourceSlot> slots, LocalDate date, String resource,
                                String flightNumber, Interval interval) {
        LocalDateTime dayStart = date.atStartOfDay();
        if (!overlaps(interval.start(), interval.end(), dayStart, dayStart.plusDays(1))) {
            return;
        }
        slots.add(new airport.common.dto.ResourceSlot(resource, flightNumber,
                interval.start().format(CLOCK), interval.end().format(CLOCK)));
    }

    public static int parseGate(String gate) {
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

    public static String format(Interval i) {
        return i.start().format(CLOCK) + "–" + i.end().format(CLOCK);
    }
}
