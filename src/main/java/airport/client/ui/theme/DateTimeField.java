package airport.client.ui.theme;

import net.miginfocom.swing.MigLayout;

import javax.swing.JPanel;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

// Дата и время в одной строке (DS §8): DateField + TimeField. Значение есть, только если заполнены оба поля.
public class DateTimeField extends JPanel {
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");

    private final DateField dateField = new DateField();
    private final TimeField timeField = new TimeField();

    public DateTimeField() {
        super(new MigLayout("insets 0, gap 8", "", "[top]"));
        setOpaque(false);
        add(dateField.withHint());
        add(timeField.withHint());
    }

    public DateField dateField() {
        return dateField;
    }

    public TimeField timeField() {
        return timeField;
    }

    public void setDateTime(LocalDateTime value) {
        dateField.setDate(value == null ? null : value.toLocalDate());
        timeField.setTime(value == null ? null : value.toLocalTime());
    }

    // null, если дата или время не заданы или введены неверно.
    public LocalDateTime getDateTime() {
        LocalDate d = dateField.getDate();
        LocalTime t = timeField.getTime();
        return d == null || t == null ? null : LocalDateTime.of(d, t);
    }

    // yyyy-MM-dd'T'HH:mm для API; null, если значения нет.
    public String getIso() {
        LocalDateTime v = getDateTime();
        return v == null ? null : v.format(ISO);
    }

    public void addChangeListener(Runnable listener) {
        dateField.addChangeListener(listener);
        timeField.addChangeListener(listener);
    }

    public void setMinDate(LocalDate value) {
        dateField.setMinDate(value);
    }
}
