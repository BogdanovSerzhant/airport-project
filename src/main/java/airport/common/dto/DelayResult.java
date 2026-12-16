package airport.common.dto;

import airport.common.model.Flight;

import java.util.List;

public record DelayResult(Flight flight, List<String> warnings) {
}
