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
            "PASSENGER", "Пассажир", "AGENT", "Агент", "ADMIN", "Администратор");

    private Labels() {
    }

    public static String flightStatus(String code) {
        return FLIGHT.getOrDefault(code, code);
    }

    public static String bookingStatus(String code) {
        return BOOKING.getOrDefault(code, code);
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
