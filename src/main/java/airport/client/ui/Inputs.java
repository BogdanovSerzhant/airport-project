package airport.client.ui;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// Разбор полей ввода. Ошибка — IllegalArgumentException с русским текстом для JOptionPane.
public final class Inputs {
    private static final DateTimeFormatter RU_DATE = DateTimeFormatter.ofPattern("d.M.uuuu")
            .withResolverStyle(ResolverStyle.STRICT);
    private static final DateTimeFormatter RU_DATE_SHORT = DateTimeFormatter.ofPattern("d.M.uu")
            .withResolverStyle(ResolverStyle.STRICT);
    private static final Pattern CLOCK = Pattern.compile("(?:(\\d{1,2}):(\\d{2}))|(?:(\\d{2})(\\d{2}))");

    private Inputs() {
    }

    // Число с запятой или точкой: «27,5» и «27.5».
    public static double parseDecimal(String text) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("Введите число");
        }
        try {
            double v = Double.parseDouble(text.trim().replace(',', '.'));
            if (Double.isNaN(v) || Double.isInfinite(v)) {
                throw new NumberFormatException();
            }
            return v;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Неверное число: " + text.trim());
        }
    }

    // Время «9:00», «09:00» или «0900» → «09:00»; «24:00» — конец суток для поля «до».
    public static String parseClock(String text) {
        LocalTime t = parseTime(text, true);
        return LocalTime.MAX.equals(t) ? "24:00" : t.toString();
    }

    // «9:00», «09:00», «0900». «24:00» допустимо при allowEndOfDay и возвращается как LocalTime.MAX.
    public static LocalTime parseTime(String text, boolean allowEndOfDay) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("Введите время");
        }
        String s = text.trim();
        Matcher m = CLOCK.matcher(s);
        if (!m.matches()) {
            throw new IllegalArgumentException("Неверное время: " + s + " (нужно ЧЧ:ММ)");
        }
        int h = Integer.parseInt(m.group(1) != null ? m.group(1) : m.group(3));
        int min = Integer.parseInt(m.group(2) != null ? m.group(2) : m.group(4));
        if (allowEndOfDay && h == 24 && min == 0) {
            return LocalTime.MAX;
        }
        if (h > 23 || min > 59) {
            throw new IllegalArgumentException("Неверное время: " + s);
        }
        return LocalTime.of(h, min);
    }

    // Дата «17.12.2026», «17.12.26» или «2026-12-17».
    public static LocalDate parseDate(String text) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("Введите дату");
        }
        String s = text.trim();
        try {
            if (s.contains(".")) {
                return LocalDate.parse(s, s.matches(".*\\.\\d{2}$") ? RU_DATE_SHORT : RU_DATE);
            }
            return LocalDate.parse(s);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Неверная дата: " + s + " (нужно ДД.ММ.ГГГГ)");
        }
    }
}
