package airport.common.dto;

// Рейс в результатах поиска (§6.3, §7.3). Цены null, если тарифа класса нет.
public record FlightSearchResult(int flightId, String flightNumber, String airline, String from, String to,
                                 String departureTime, String arrivalTime, int durationMinutes, String status,
                                 int freeEconomy, int freeBusiness,
                                 Double minPriceEconomy, Double minPriceBusiness) {
}
