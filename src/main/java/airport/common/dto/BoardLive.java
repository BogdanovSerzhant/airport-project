package airport.common.dto;

import java.util.List;

// Данные полноэкранного табло: часы сервера, два списка и бегущая строка.
public record BoardLive(String serverTime, List<BoardRow> departures, List<BoardRow> arrivals,
                        List<String> ticker) {
}
