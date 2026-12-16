package airport.common.dto;

import airport.common.model.Flight;

import java.util.List;

// Рейс с названием типа ВС и тарифами.
public record FlightDetails(Flight flight, String aircraftName, List<FareView> fares) {
}
