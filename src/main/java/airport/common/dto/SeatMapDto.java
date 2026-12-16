package airport.common.dto;

import java.util.List;

// Схема салона рейса (§6.2): раскладка нужна клиенту, чтобы нарисовать проход.
public record SeatMapDto(String aircraftName, String businessLayout, String economyLayout, List<SeatDto> seats) {
}
