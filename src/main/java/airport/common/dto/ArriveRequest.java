package airport.common.dto;

// actualArrival пустой — сервер ставит текущее время.
public record ArriveRequest(String actualArrival) {
}
