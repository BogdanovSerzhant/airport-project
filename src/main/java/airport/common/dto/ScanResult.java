package airport.common.dto;

// Результат проверки талона на гейте. Отказ — обычный ответ с ok = false. passengerName («Иванов И.») и seat — только при ok.
public record ScanResult(boolean ok, String message, String passengerName, String seat) {
}
