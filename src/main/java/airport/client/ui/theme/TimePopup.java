package airport.client.ui.theme;

import net.miginfocom.swing.MigLayout;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JViewport;
import javax.swing.SwingUtilities;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;

// Всплывающий выбор времени TimeField (DS §8): колонки «Часы» (00–23, при allowEndOfDay и 24) и
// «Минуты» (шаг 5). Выбор применяется сразу; клик по минутам, Enter и «Сейчас» закрывают окно.
final class TimePopup extends JPanel implements PickerField.Navigator {
    // Применить значение; hour == 24 — конец суток. close — закрыть окно.
    interface Apply {
        void accept(int hour, int minute, boolean close);
    }

    private static final int VISIBLE_ROWS = 6;

    private final boolean allowEndOfDay;
    private final Apply apply;
    private final Column hours;
    private final Column minutes;
    private final JScrollPane hoursScroll;
    private final JScrollPane minutesScroll;
    private int hour;
    private int minute;
    private boolean minuteColumn;

    // hour/minute — текущее значение или -1.
    TimePopup(int hour, int minute, boolean allowEndOfDay, Apply apply) {
        super(new MigLayout("insets 12, gap 0, wrap 2", "[]8[]"));
        this.hour = hour;
        this.minute = minute;
        this.allowEndOfDay = allowEndOfDay;
        this.apply = apply;
        setOpaque(false);

        int hourCount = allowEndOfDay ? 25 : 24;
        hours = new Column(hourCount, 1);
        minutes = new Column(12, 5);
        hoursScroll = scroll(hours);
        minutesScroll = scroll(minutes);

        add(header("Часы"), "gapbottom 4, growx");
        add(header("Минуты"), "gapbottom 4, growx");
        add(hoursScroll);
        add(minutesScroll);
        add(nowLink(), "gaptop 8, span 2, align left");
        SwingUtilities.invokeLater(this::scrollToSelection);
    }

    private javax.swing.JButton nowLink() {
        javax.swing.JButton link = Buttons.link("Сейчас");
        link.setFocusable(false);
        link.addActionListener(e -> {
            LocalTime now = LocalTime.now().truncatedTo(ChronoUnit.MINUTES);
            now = now.plusMinutes((5 - now.getMinute() % 5) % 5);
            apply.accept(now.getHour(), now.getMinute(), true);
        });
        return link;
    }

    private static JLabel header(String text) {
        JLabel l = new JLabel(text, JLabel.CENTER);
        l.setFont(Theme.smallFont());
        l.setForeground(Theme.TEXT_MUTED);
        return l;
    }

    private static JScrollPane scroll(Column column) {
        JScrollPane s = new JScrollPane(column, JScrollPane.VERTICAL_SCROLLBAR_NEVER,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        s.setBorder(null);
        s.setOpaque(false);
        s.getViewport().setOpaque(false);
        s.getVerticalScrollBar().setUnitIncrement(UiScale.px(32));
        s.setPreferredSize(new Dimension(UiScale.px(64), UiScale.px(32) * VISIBLE_ROWS));
        return s;
    }

    private void scrollToSelection() {
        center(hoursScroll, hour);
        center(minutesScroll, minute < 0 ? -1 : minute / 5);
    }

    private static void center(JScrollPane s, int row) {
        JViewport v = s.getViewport();
        int cell = UiScale.px(32);
        int max = Math.max(0, v.getView().getHeight() - v.getHeight());
        int y = row < 0 ? 0 : Math.max(0, Math.min(max, row * cell - (v.getHeight() - cell) / 2));
        v.setViewPosition(new Point(0, y));
    }

    private void select(int h, int m, boolean close) {
        hour = h;
        minute = h == 24 ? 0 : m;
        apply.accept(hour, minute, close);
        hours.repaint();
        minutes.repaint();
    }

    // ---- клавиатура ----

    @Override
    public void move(int dx, int dy) {
        if (dx != 0) {
            minuteColumn = dx > 0;
            return;
        }
        step(dy);
    }

    @Override
    public void page(int direction) {
        step(direction * 6);
    }

    // Шаг в активной колонке (час или 5 минут); пустое значение начинает с ближайшего к «сейчас».
    private void step(int rows) {
        if (hour < 0) {
            LocalTime now = LocalTime.now();
            hour = now.getHour();
            minute = now.getMinute() / 5 * 5;
        }
        if (minuteColumn && hour != 24) {
            select(hour, Math.max(0, Math.min(55, (minute < 0 ? 0 : minute) + 5 * rows)), false);
        } else if (!minuteColumn) {
            select(Math.max(0, Math.min(allowEndOfDay ? 24 : 23, hour + rows)), Math.max(minute, 0), false);
            center(hoursScroll, hour);
        }
        if (minuteColumn) {
            center(minutesScroll, minute / 5);
        }
    }

    @Override
    public void choose() {
        apply.accept(Math.max(hour, 0), Math.max(minute, 0), true);
    }

    // ---- рисование ----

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

    // Столбец значений 0, step, 2·step… высотой px(32) на значение.
    private final class Column extends JComponent {
        private final int count;
        private final int step;
        private int hover = -1;

        Column(int count, int step) {
            this.count = count;
            this.step = step;
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            MouseAdapter mouse = new MouseAdapter() {
                @Override
                public void mouseMoved(MouseEvent e) {
                    setHover(e.getY() / UiScale.px(32));
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    setHover(-1);
                }

                @Override
                public void mouseReleased(MouseEvent e) {
                    int i = e.getY() / UiScale.px(32);
                    if (i < 0 || i >= count || !isEnabledRow(i)) {
                        return;
                    }
                    if (Column.this == hours) {
                        minuteColumn = false;
                        select(i, Math.max(minute, 0), false);
                    } else {
                        minuteColumn = true;
                        select(Math.max(hour, 0), i * step, true);
                    }
                }
            };
            addMouseListener(mouse);
            addMouseMotionListener(mouse);
        }

        // В колонке минут при часе 24 доступно только 00.
        private boolean isEnabledRow(int i) {
            return !(this == minutes && hour == 24 && i > 0);
        }

        private void setHover(int i) {
            if (i != hover) {
                hover = i;
                repaint();
            }
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(UiScale.px(64), UiScale.px(32) * count);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int c = UiScale.px(32);
            int pad = UiScale.px(2);
            int arc = UiScale.px(Theme.ARC_CONTROL);
            g2.setFont(Theme.bodyFont());
            FontMetrics fm = g2.getFontMetrics();
            int current = this == hours ? hour : (minute < 0 || minute % 5 != 0 ? -1 : minute / 5);
            for (int i = 0; i < count; i++) {
                int y = i * c;
                boolean isEnabled = isEnabledRow(i);
                boolean selected = i == current;
                if (selected) {
                    g2.setColor(Theme.ACCENT);
                    g2.fillRoundRect(pad, y + pad, getWidth() - 2 * pad, c - 2 * pad, arc, arc);
                } else if (i == hover && isEnabled) {
                    g2.setColor(Theme.ACCENT_SOFT);
                    g2.fillRoundRect(pad, y + pad, getWidth() - 2 * pad, c - 2 * pad, arc, arc);
                }
                g2.setColor(selected ? java.awt.Color.WHITE : isEnabled ? Theme.TEXT : new java.awt.Color(0xD1D5DB));
                String text = String.format("%02d", i * step);
                g2.drawString(text, (getWidth() - fm.stringWidth(text)) / 2,
                        y + (c - fm.getHeight()) / 2 + fm.getAscent());
            }
            g2.dispose();
        }
    }
}
