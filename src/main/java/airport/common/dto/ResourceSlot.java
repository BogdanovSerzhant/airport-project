package airport.common.dto;

// Занятость одного ресурса: гейт, блок стоек («11–14») или лента. Время — «HH:mm».
public record ResourceSlot(String resource, String flightNumber, String from, String to) {
}
