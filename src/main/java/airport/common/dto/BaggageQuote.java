package airport.common.dto;

// Расчёт приёма одного места: allowed == false — reason объясняет отказ; fee — доплата, BYN.
public record BaggageQuote(boolean allowed, String reason, boolean inAllowance, boolean overweight, double fee) {
}
