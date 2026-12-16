package airport.common.dto;

public record BookingCreated(int id, String pnr, String seatNumber, double farePrice, double seatFee,
                             double total, String status) {
}
