package airport.common;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

// Разбор и форматирование времени: хранится и передаётся как yyyy-MM-dd'T'HH:mm (минское время).
public final class Times {
    private Times() {
    }

    private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");

    // Принимает «T» или пробел между датой и временем; секунды отбрасываются.
    public static LocalDateTime parse(String text) {
        if (text == null) {
            throw new IllegalArgumentException("Неверный формат даты: пусто");
        }
        String s = text.trim().replace(' ', 'T');
        if (s.length() > 16) {
            s = s.substring(0, 16);
        }
        try {
            return LocalDateTime.parse(s, FORMAT);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Неверный формат даты: " + text);
        }
    }

    public static String format(LocalDateTime time) {
        return time.format(FORMAT);
    }

    public static String normalize(String text) {
        return format(parse(text));
    }

    // Время суток «H:mm» или «HH:mm».
    public static LocalTime parseClock(String text) {
        if (text == null) {
            throw new IllegalArgumentException("Неверный формат времени: пусто");
        }
        String s = text.trim();
        if (!s.matches("\\d{1,2}:\\d{2}")) {
            throw new IllegalArgumentException("Неверный формат времени: " + text);
        }
        try {
            return LocalTime.parse(s.length() == 4 ? "0" + s : s);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Неверный формат времени: " + text);
        }
    }
}
