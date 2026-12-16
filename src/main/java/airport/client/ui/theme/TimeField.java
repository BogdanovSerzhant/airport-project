package airport.client.ui.theme;

import airport.client.ui.Inputs;

import javax.swing.JComponent;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Objects;

// Поле времени (DS §8): ручной ввод «9:00», «09:00», «0900» и выбор часов и минут по иконке справа.
// С setAllowEndOfDay(true) принимает «24:00» (конец суток, getTime() == LocalTime.MAX).
// Пустое поле — «не задано» (getTime() == null); неверный ввод — рамка WARM и подсказка.
public class TimeField extends PickerField {
    private static final DateTimeFormatter SHOWN = DateTimeFormatter.ofPattern("HH:mm");

    private LocalTime time;
    private boolean allowEndOfDay;

    public TimeField() {
        super("clock", 6, "ЧЧ:ММ", "Введите время в формате ЧЧ:ММ");
    }

    public LocalTime getTime() {
        return time;
    }

    // Программная установка: слушатели не вызываются. LocalTime.MAX показывается как «24:00».
    public void setTime(LocalTime value) {
        closePopup();
        store(value);
    }

    private void store(LocalTime value) {
        time = value;
        setText(value == null ? "" : text(value));
        setInvalid(null);
    }

    // «HH:mm» или «24:00» для API; null, если время не задано.
    public String getText24() {
        return time == null ? null : text(time);
    }

    // Принимает «HH:mm», «24:00» и пустую строку (очистить).
    public void setText24(String value) {
        setTime(value == null || value.isBlank() ? null : Inputs.parseTime(value, true));
    }

    public void setAllowEndOfDay(boolean value) {
        allowEndOfDay = value;
    }

    private static String text(LocalTime t) {
        return LocalTime.MAX.equals(t) ? "24:00" : t.format(SHOWN);
    }

    @Override
    boolean parseText() {
        LocalTime old = time;
        String text = getText().trim();
        if (text.isEmpty()) {
            time = null;
            setInvalid(null);
        } else {
            try {
                time = Inputs.parseTime(text, allowEndOfDay);
                setText(text(time));
                setInvalid(null);
            } catch (IllegalArgumentException e) {
                time = null;
                setInvalid(defaultHint());
            }
        }
        return !Objects.equals(old, time);
    }

    @Override
    JComponent createPopupContent() {
        boolean end = LocalTime.MAX.equals(time);
        int hour = time == null ? -1 : end ? 24 : time.getHour();
        int minute = time == null ? -1 : end ? 0 : time.getMinute();
        return new TimePopup(hour, minute, allowEndOfDay, (h, m, close) -> {
            store(h == 24 ? LocalTime.MAX : LocalTime.of(h, m));
            fireChange();
            if (close) {
                closePopup();
                requestFocusInWindow();
            }
        });
    }
}
