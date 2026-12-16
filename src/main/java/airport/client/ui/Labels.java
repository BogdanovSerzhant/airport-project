package airport.client.ui;

import java.util.Map;

// Русские подписи для кодов статусов, тарифов, классов и ролей.
public final class Labels {
    private static final Map<String, String> FLIGHT = Map.of(
            "SCHEDULED", "По расписанию", "DELAYED", "Задерживается", "BOARDING", "Посадка",
            "DEPARTED", "Вылетел", "ARRIVED", "Прибыл", "CANCELLED", "Отменён");
    private static final Map<String, String> BOOKING = Map.of(
            "CONFIRMED", "Подтверждено", "CHECKED_IN", "Зарегистрирован", "BOARDED", "На борту",
            "NO_SHOW", "Не явился", "CANCELLED", "Отменено");
    private static final Map<String, String> FARE = Map.of(
            "ECO_LIGHT", "Эконом Лайт", "ECO_STANDARD", "Эконом Стандарт", "BUSINESS", "Бизнес");
    private static final Map<String, String> CABIN = Map.of("ECONOMY", "Эконом", "BUSINESS", "Бизнес");
    private static final Map<String, String> ROLE = Map.of(
            "PASSENGER", "Пассажир", "AGENT", "Сотрудник аэропорта", "ADMIN", "Администратор");

    private Labels() {
    }

    public static String flightStatus(String code) {
        return FLIGHT.getOrDefault(code, code);
    }

    public static String bookingStatus(String code) {
        return BOOKING.getOrDefault(code, code);
    }

    // Семантика плашки (DS §2): OK / WARN / BAD / INFO / DONE.
    public static String flightStatusCode(String code) {
        return switch (code == null ? "" : code) {
            case "SCHEDULED" -> "OK";
            case "DELAYED" -> "WARN";
            case "BOARDING" -> "INFO";
            case "CANCELLED" -> "BAD";
            default -> "DONE";
        };
    }

    public static String bookingStatusCode(String code) {
        return switch (code == null ? "" : code) {
            case "CONFIRMED", "CHECKED_IN", "BOARDED" -> "OK";
            case "NO_SHOW", "CANCELLED" -> "BAD";
            default -> "DONE";
        };
    }

    public static String fare(String code) {
        return FARE.getOrDefault(code, code);
    }

    public static String cabin(String code) {
        return CABIN.getOrDefault(code, code);
    }

    public static String role(String code) {
        return ROLE.getOrDefault(code, code);
    }
}
