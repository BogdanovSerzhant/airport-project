package airport.common.dto;

// Бронь с ФИО пассажира и данными рейса (время — с учётом задержки).
public record BookingView(int id, String pnr, int passengerId, String passengerName, String passport,
                          int flightId, String flightNumber, String from, String to,
                          String departureTime, String arrivalTime, String flightStatus,
                          String fareCode, String fareName, String cabinClass, String seatNumber,
                          double farePrice, double seatFee, double total, String status, Double refund,
                          String onlineCheckInHint, boolean checkInAvailable, String checkInNote) {
}
