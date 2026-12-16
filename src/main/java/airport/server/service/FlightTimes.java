package airport.server.service;

import airport.common.Times;
import airport.common.model.Flight;

import java.time.Duration;
import java.time.LocalDateTime;

// Время вылета и прилёта с учётом задержки (§6.1).
public final class FlightTimes {
    private FlightTimes() {
    }

    public static LocalDateTime effectiveDeparture(Flight f) {
        String t = f.getEstimatedDeparture() != null ? f.getEstimatedDeparture() : f.getDepartureTime();
        return Times.parse(t);
    }

    // Ожидаемое время прилёта сдвигается на ту же задержку.
    public static LocalDateTime effectiveArrival(Flight f) {
        Duration delay = Duration.between(Times.parse(f.getDepartureTime()), effectiveDeparture(f));
        return Times.parse(f.getArrivalTime()).plus(delay);
    }
}
