package airport.common.dto;

// Место салона (§6.2). position: WINDOW / AISLE / MIDDLE.
public record SeatDto(String number, int row, String letter, String cabinClass, String position,
                      boolean exitRow, boolean occupied) {
}
