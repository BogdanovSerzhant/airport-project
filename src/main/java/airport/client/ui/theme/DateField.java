package airport.client.ui.theme;

import airport.client.ui.Inputs;

import javax.swing.JComponent;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

// Поле даты (DS §8): ручной ввод «17.12.2026», «17.12.26», «2026-12-17» и календарь по иконке справа.
// Неверный ввод — рамка WARM и подсказка, getDate() == null; пустое поле — «не задано».
public class DateField extends PickerField {
    private static final DateTimeFormatter SHOWN = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final String HINT = "Введите дату в формате ДД.ММ.ГГГГ";

    private LocalDate date;
    private LocalDate minDate;

    public DateField() {
        super("calendar", 10, "ДД.ММ.ГГГГ", HINT);
    }

    public LocalDate getDate() {
        return date;
    }

    // Программная установка: слушатели не вызываются, дата раньше minDate принимается как есть.
    public void setDate(LocalDate value) {
        closePopup();
        date = value;
        setText(value == null ? "" : value.format(SHOWN));
        setInvalid(null);
    }

    // Дни раньше minDate недоступны в календаре и не принимаются при вводе. null — без ограничения.
    public void setMinDate(LocalDate value) {
        minDate = value;
    }

    // yyyy-MM-dd для API; null, если даты нет.
    public String getIso() {
        return date == null ? null : date.toString();
    }

    @Override
    boolean parseText() {
        LocalDate old = date;
        String text = getText().trim();
        if (text.isEmpty()) {
            date = null;
            setInvalid(null);
        } else {
            try {
                LocalDate parsed = Inputs.parseDate(text);
                if (minDate != null && parsed.isBefore(minDate)) {
                    date = null;
                    setInvalid("Дата не раньше " + minDate.format(SHOWN));
                } else {
                    date = parsed;
                    setText(parsed.format(SHOWN));
                    setInvalid(null);
                }
            } catch (IllegalArgumentException e) {
                date = null;
                setInvalid(defaultHint());
            }
        }
        return !java.util.Objects.equals(old, date);
    }

    @Override
    JComponent createPopupContent() {
        return new CalendarPopup(date, minDate, picked -> {
            closePopup();
            setDate(picked);
            fireChange();
            requestFocusInWindow();
        });
    }
}
