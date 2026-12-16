package airport.common.dto;

import airport.common.model.Flight;

public record CancelFlightResult(Flight flight, int affectedBookings, double refundTotal) {
}
