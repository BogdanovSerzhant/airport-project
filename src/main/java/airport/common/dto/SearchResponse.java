package airport.common.dto;

import java.util.List;

// Ответ поиска (§6.3). calendar — null при flex = 0; nearest* — только при пустом результате фильтра времени.
public record SearchResponse(List<FlightSearchResult> flights, List<DayPrice> calendar,
                             FlightSearchResult nearestBefore, FlightSearchResult nearestAfter) {
}
