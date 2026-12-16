package airport.common.dto;

// Посадочный талон. date и boardingTime — «yyyy-MM-dd'T'HH:mm» (вылет с учётом задержки и конец посадки);
// gate может быть null, пока гейт не назначен.
public record BoardingPassDto(String passengerName, String flightNumber, String from, String to, String date,
                              String boardingTime, String gate, String seat, String cabinClass,
                              String boardingPassCode, String pnr, int carryOnKg, boolean needBagDrop,
                              String arrivalTime) {
}
