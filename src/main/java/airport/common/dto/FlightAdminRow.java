package airport.common.dto;

import airport.common.model.Flight;

import java.util.Map;

public record FlightAdminRow(Flight flight, int activeBookings, Map<String, Double> prices) {
}
