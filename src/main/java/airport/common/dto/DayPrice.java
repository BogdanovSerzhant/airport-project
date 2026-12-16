package airport.common.dto;

// День календаря цен; minPrice null, если нет подходящих рейсов.
public record DayPrice(String date, Double minPrice) {
}
