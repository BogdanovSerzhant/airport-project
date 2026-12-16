package airport.client.ui.theme;

import net.miginfocom.swing.MigLayout;

import javax.swing.Icon;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BasicStroke;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

// «Полоса рейса» (DS §1): крупные времена, между ними линия с самолётиком, номер рейса, дата и статус.
// Полный режим — две строки (поиск, поездки, статус рейса); компактный — одна строка (стойка, гейт).
public class FlightStrip extends JPanel {
    private final String departure;
    private final String arrival;
    private final String from;
    private final String to;
    private final String flightNumber;
    private final String date;
    private final StatusChip chip;
    private JComponent trailing;
    private boolean compact;

    // departure / arrival — время «ЧЧ:ММ»; statusLabel == null — без плашки статуса.
    public FlightStrip(String departure, String arrival, String from, String to, String flightNumber,
                       String date, String statusLabel, String statusCode) {
        this.departure = departure;
        this.arrival = arrival;
        this.from = from;
        this.to = to;
        this.flightNumber = flightNumber;
        this.date = date;
        this.chip = statusLabel == null ? null : StatusChip.of(statusCode, statusLabel);
        setOpaque(false);
        build();
    }

    // Кнопка или цена справа.
    public void setTrailing(JComponent trailing) {
        this.trailing = trailing;
        build();
    }

    public void setCompact(boolean compact) {
        this.compact = compact;
        build();
    }

    private void build() {
        removeAll();
        if (compact) {
            // Колонки: время, маршрут, время, рейс, города, дата, плашка, справа trailing.
            setLayout(new MigLayout("insets 8 0 8 0, fillx, gap 12", "[][60:100:160,fill][]16[][][]push[][]",
                    "[center]"));
            add(time(departure));
            add(new RouteLine());
            add(time(arrival));
            add(label(flightNumber, Theme.semibold(13)));
            add(label(from + " → " + to, Theme.bodyFont()));
            add(muted(date));
            if (chip != null) {
                add(chip);
            }
        } else {
            setLayout(new MigLayout("insets 12 0 12 0, fillx, gap 12 2", "[][80:160:240,fill][]24[]16[]push[]",
                    "[][]"));
            add(time(departure), "cell 0 0");
            add(new RouteLine(), "cell 1 0");
            add(time(arrival), "cell 2 0");
            add(label(flightNumber, Theme.semibold(13)), "cell 3 0");
            if (chip != null) {
                add(chip, "cell 4 0");
            }
            add(muted(from), "cell 0 1");
            add(muted(to), "cell 2 1");
            add(muted(date), "cell 3 1");
        }
        if (trailing != null) {
            add(trailing, compact ? "" : "cell 5 0, spany 2, aligny center");
        }
        revalidate();
        repaint();
    }

    private static JLabel time(String text) {
        return label(text, Theme.semibold(18));
    }

    private static JLabel muted(String text) {
        JLabel l = label(text, Theme.smallFont());
        l.setForeground(Theme.TEXT_MUTED);
        return l;
    }

    private static JLabel label(String text, java.awt.Font font) {
        JLabel l = new JLabel(text);
        l.setFont(font);
        return l;
    }

    // Линия маршрута с самолётиком посередине.
    private static class RouteLine extends JComponent {
        private final Icon plane = Icons.get("plane", 16, Theme.WARM);

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(UiScale.px(160), plane.getIconHeight());
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int y = getHeight() / 2;
            int gap = plane.getIconWidth() / 2 + UiScale.px(6);
            int mid = getWidth() / 2;
            g2.setColor(Theme.WARM);
            g2.setStroke(new BasicStroke(UiScale.px(1) * 1.5f));
            g2.drawLine(0, y, mid - gap, y);
            g2.drawLine(mid + gap, y, getWidth(), y);
            plane.paintIcon(this, g2, mid - plane.getIconWidth() / 2, y - plane.getIconHeight() / 2);
            g2.dispose();
        }
    }
}
