package airport.common.dto;

public record CreateBookingRequest(int flightId, String fareCode, String seatNumber, Integer passengerId) {
}
