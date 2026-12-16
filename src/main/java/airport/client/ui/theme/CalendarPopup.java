package airport.client.ui.theme;

import net.miginfocom.swing.MigLayout;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.function.Consumer;

// Всплывающий календарь DateField (DS §8): карточка SURFACE с рамкой BORDER, месяц, дни недели,
// сетка 6×7, ссылка «Сегодня».
final class CalendarPopup extends JPanel implements PickerField.Navigator {
    private static final String[] MONTHS = {"Январь", "Февраль", "Март", "Апрель", "Май", "Июнь", "Июль",
            "Август", "Сентябрь", "Октябрь", "Ноябрь", "Декабрь"};
    private static final String[] WEEKDAYS = {"Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс"};
    private static final Color DISABLED = new Color(0xD1D5DB);

    private final LocalDate selected;
    private final LocalDate minDate;
    private final Consumer<LocalDate> onPick;
    private final JLabel title = new JLabel("", JLabel.CENTER);
    private final Grid grid = new Grid();
    private YearMonth shown;
    private LocalDate focus;

    CalendarPopup(LocalDate selected, LocalDate minDate, Consumer<LocalDate> onPick) {
        super(new MigLayout("insets 12, gap 0, wrap 1", "[grow,fill]"));
        this.selected = selected;
        this.minDate = minDate;
        this.onPick = onPick;
        LocalDate today = LocalDate.now();
        LocalDate start = selected != null ? selected : (minDate != null && minDate.isAfter(today) ? minDate : today);
        focus = start;
        shown = YearMonth.from(start);
        setOpaque(false);

        title.setFont(Theme.semibold(13));
        JButton prev = arrow("‹", "Предыдущий месяц", -1);
        JButton next = arrow("›", "Следующий месяц", 1);
        JPanel head = new JPanel(new MigLayout("insets 0, gap 0", "[]8[grow,fill]8[]"));
        head.setOpaque(false);
        head.add(prev);
        head.add(title);
        head.add(next);
        add(head, "gapbottom 8");
        add(grid);

        JButton todayLink = Buttons.link("Сегодня");
        todayLink.setFocusable(false);
        todayLink.setEnabled(enabled(today));
        todayLink.addActionListener(e -> onPick.accept(today));
        add(todayLink, "gaptop 8, align left");
        refresh();
    }

    private JButton arrow(String text, String tip, int months) {
        JButton b = new JButton(text);
        b.setFocusable(false);
        b.setToolTipText(tip);
        b.setFont(Theme.semibold(15));
        b.putClientProperty(com.formdev.flatlaf.FlatClientProperties.BUTTON_TYPE,
                com.formdev.flatlaf.FlatClientProperties.BUTTON_TYPE_TOOLBAR_BUTTON);
        b.addActionListener(e -> {
            shown = shown.plusMonths(months);
            refresh();
        });
        return b;
    }

    private void refresh() {
        title.setText(MONTHS[shown.getMonthValue() - 1] + " " + shown.getYear());
        grid.repaint();
    }

    private boolean enabled(LocalDate d) {
        return minDate == null || !d.isBefore(minDate);
    }

    // ---- клавиатура ----

    @Override
    public void move(int dx, int dy) {
        goTo(focus.plusDays(dx + 7L * dy));
    }

    @Override
    public void page(int direction) {
        goTo(focus.plusMonths(direction));
    }

    private void goTo(LocalDate d) {
        if (!enabled(d)) {
            return;
        }
        focus = d;
        shown = YearMonth.from(d);
        refresh();
    }

    @Override
    public void choose() {
        if (enabled(focus)) {
            onPick.accept(focus);
        }
    }

    // ---- карточка ----

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int arc = UiScale.px(Theme.ARC_CARD);
        g2.setColor(Theme.SURFACE);
        g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, arc, arc);
        g2.setColor(Theme.BORDER);
        g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, arc, arc);
        g2.dispose();
    }

    // Строка дней недели и 6 строк по 7 дней; ячейки px(32).
    private final class Grid extends JComponent {
        private int hover = -1;

        Grid() {
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            MouseAdapter mouse = new MouseAdapter() {
                @Override
                public void mouseMoved(MouseEvent e) {
                    setHover(indexAt(e));
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    setHover(-1);
                }

                @Override
                public void mouseReleased(MouseEvent e) {
                    int i = indexAt(e);
                    if (i >= 0 && enabled(dateAt(i))) {
                        onPick.accept(dateAt(i));
                    }
                }
            };
            addMouseListener(mouse);
            addMouseMotionListener(mouse);
        }

        private int cell() {
            return UiScale.px(32);
        }

        private LocalDate dateAt(int index) {
            LocalDate first = shown.atDay(1);
            int shift = first.getDayOfWeek().getValue() - DayOfWeek.MONDAY.getValue();
            return first.minusDays(shift).plusDays(index);
        }

        private int indexAt(MouseEvent e) {
            int c = cell();
            int col = e.getX() / c;
            int row = e.getY() / c - 1;
            return col < 0 || col > 6 || row < 0 || row > 5 || e.getX() < 0 ? -1 : row * 7 + col;
        }

        private void setHover(int i) {
            if (i != hover) {
                hover = i;
                repaint();
            }
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(cell() * 7, cell() * 7);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int c = cell();
            int pad = UiScale.px(2);
            int arc = UiScale.px(Theme.ARC_CONTROL);
            g2.setFont(Theme.smallFont());
            g2.setColor(Theme.TEXT_MUTED);
            for (int i = 0; i < 7; i++) {
                centered(g2, WEEKDAYS[i], i * c, 0, c);
            }
            LocalDate today = LocalDate.now();
            g2.setFont(Theme.bodyFont());
            for (int i = 0; i < 42; i++) {
                LocalDate d = dateAt(i);
                int x = (i % 7) * c;
                int y = (i / 7 + 1) * c;
                boolean isSelected = d.equals(selected);
                boolean isEnabled = enabled(d);
                if (isSelected) {
                    g2.setColor(Theme.ACCENT);
                    g2.fillRoundRect(x + pad, y + pad, c - 2 * pad, c - 2 * pad, arc, arc);
                } else if (i == hover && isEnabled) {
                    g2.setColor(Theme.ACCENT_SOFT);
                    g2.fillRoundRect(x + pad, y + pad, c - 2 * pad, c - 2 * pad, arc, arc);
                }
                if (d.equals(today)) {
                    g2.setColor(Theme.WARM);
                    g2.drawRoundRect(x + pad, y + pad, c - 2 * pad - 1, c - 2 * pad - 1, arc, arc);
                } else if (d.equals(focus) && !isSelected) {
                    g2.setColor(Theme.ACCENT);
                    g2.drawRoundRect(x + pad, y + pad, c - 2 * pad - 1, c - 2 * pad - 1, arc, arc);
                }
                g2.setColor(isSelected ? Color.WHITE : !isEnabled ? DISABLED
                        : YearMonth.from(d).equals(shown) ? Theme.TEXT : Theme.TEXT_MUTED);
                centered(g2, String.valueOf(d.getDayOfMonth()), x, y, c);
            }
            g2.dispose();
        }

        private void centered(Graphics2D g2, String text, int x, int y, int size) {
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(text, x + (size - fm.stringWidth(text)) / 2,
                    y + (size - fm.getHeight()) / 2 + fm.getAscent());
        }
    }
}
