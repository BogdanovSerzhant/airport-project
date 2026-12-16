package airport.common.dto;

// feePaid — агент подтверждает, что доплата получена.
public record AddBagRequest(double weightKg, boolean feePaid) {
}
