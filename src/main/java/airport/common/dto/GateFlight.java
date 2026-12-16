package airport.common.dto;

// Рейс в списке гейта. Времена — «yyyy-MM-dd'T'HH:mm»; estimatedDeparture может быть null.
public record GateFlight(int flightId, String flightNumber, String from, String to, String departureTime,
                         String estimatedDeparture, String arrivalTime, String status, String gate) {
}
