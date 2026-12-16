package airport.common.dto;

// Строка табло (§6.9). statusCode: OK / WARN / BAD / INFO / DONE.
public record BoardRow(int flightId, String scheduledTime, String estimatedTime, String actualTime,
                       String flightNumber, String airline, String city, String gate, String desks,
                       Integer belt, String delayReason, String statusCode, String statusLabel) {
}
