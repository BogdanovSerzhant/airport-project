package airport.common.dto;

import java.util.Map;

// Поля формы рейса. prices: код тарифа → цена; нет ключа или null — тариф убрать.
public record FlightForm(String flightNumber, String airline, String departureCity, String arrivalCity,
                         String departureAirport, String arrivalAirport, String departureTime, String arrivalTime,
                         int aircraftTypeId, Map<String, Double> prices) {
}
