package airport.common.dto;

// Тариф рейса: правила и цена.
public record FareView(String code, String name, String cabinClass, int checkedBags, int bagMaxKg,
                       int carryOnKg, boolean freeSeatChoice, boolean refundable, double price) {
}
