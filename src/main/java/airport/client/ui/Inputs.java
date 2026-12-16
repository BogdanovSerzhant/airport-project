package airport.client.ui;

import airport.common.Times;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

// Разбор полей ввода. Ошибка — IllegalArgumentException с русским текстом для JOptionPane.
public final class Inputs {
    private static final DateTimeFormatter RU_DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");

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

    // Время «9:00» или «09:00» → «09:00».
    public static String parseClock(String text) {
        if (text != null && text.trim().equals("24:00")) {
            return "24:00"; // конец суток для поля «до»
        }
        return Times.parseClock(text).toString();
    }

    // Дата «гггг-мм-дд» или «дд.мм.гггг».
    public static LocalDate parseDate(String text) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("Введите дату");
        }
        String s = text.trim();
        try {
            return s.contains(".") ? LocalDate.parse(s, RU_DATE) : LocalDate.parse(s);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Неверная дата: " + s + " (нужно гггг-мм-дд или дд.мм.гггг)");
        }
    }
}
