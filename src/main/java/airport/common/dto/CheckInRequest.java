package airport.common.dto;

// channel: ONLINE (пассажир) или COUNTER (агент); seatNumber — новое место или null.
public record CheckInRequest(String channel, String seatNumber, boolean documentChecked) {
}
