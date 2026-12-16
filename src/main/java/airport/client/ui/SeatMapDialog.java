package airport.client.ui;

import airport.client.api.ApiClient;
import airport.client.api.UiAsync;
import airport.client.ui.theme.Buttons;
import airport.client.ui.theme.Card;
import airport.client.ui.theme.Dialogs;
import airport.client.ui.theme.Motion;
import airport.client.ui.theme.PageHeader;
import airport.client.ui.theme.Theme;
import airport.client.ui.theme.UiScale;
import airport.common.dto.SeatDto;
import airport.common.dto.SeatMapDto;
import net.miginfocom.swing.MigLayout;

import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JViewport;
import javax.swing.Scrollable;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;

// Схема салона: самолёт носом влево, ряды идут по горизонтали, буквы мест — по вертикали, номера рядов — в проходе.
// Кресла рисуются вручную (цвет не зависит от look-and-feel) и масштабируются по размеру окна.
public class SeatMapDialog extends JDialog {
    private static final Color ECONOMY_FILL = new Color(0xEEF2FF);
    private static final Color ECONOMY_LINE = new Color(0xC7D2FE);
    private static final Color BUSINESS_FILL = new Color(0xFEF9C3);
    private static final Color BUSINESS_LINE = new Color(0xFDE68A);
    private static final Color OCCUPIED_FILL = new Color(0xE5E7EB);
    private static final Color OCCUPIED_TEXT = new Color(0x6B7280);
    private static final Color DISABLED_TEXT = new Color(0x9CA3AF);
    private static final Color EXIT_LINE = new Color(0xF59E0B);
    private static final int MIN_SEAT = 28;
    private static final int PREF_SEAT = 40;
    private static final int MAX_SEAT = 48;

    private final String cabin;
    private final String currentSeat;
    private final JCheckBox windowOnly = new JCheckBox("Только у окна");
    private final JCheckBox aisleOnly = new JCheckBox("У прохода");
    private final JLabel info = new JLabel("Загрузка схемы…");
    private final JButton chooseButton = Buttons.primary("Выбрать место");
    private final SeatCanvas canvas = new SeatCanvas();
    private String result;

    private SeatMapDialog(Window owner, int flightId, String cabin, String currentSeat) {
        super(owner, "Выбор места", ModalityType.APPLICATION_MODAL);
        this.cabin = cabin;
        this.currentSeat = currentSeat;

        JPanel content = new JPanel(new BorderLayout());
        content.setOpaque(false);
        PageHeader header = new PageHeader("Выбор места", cabin == null ? "Выберите свободное место"
                : "Выберите свободное место в классе " + Labels.cabin(cabin).toLowerCase());
        windowOnly.setOpaque(false);
        aisleOnly.setOpaque(false);
        header.addAction(windowOnly);
        header.addAction(aisleOnly);
        windowOnly.addActionListener(e -> canvas.applyFilter());
        aisleOnly.addActionListener(e -> canvas.applyFilter());
        content.add(header, BorderLayout.NORTH);

        JPanel legend = new JPanel(new MigLayout("insets 0 0 12 0, gap 20", "", "[center]"));
        legend.setOpaque(false);
        legend.add(legendItem("Свободно, эконом", ECONOMY_FILL, ECONOMY_LINE));
        legend.add(legendItem("Свободно, бизнес", BUSINESS_FILL, BUSINESS_LINE));
        legend.add(legendItem("Занято", OCCUPIED_FILL, OCCUPIED_FILL));
        legend.add(legendItem("Выбрано", Theme.ACCENT, Theme.ACCENT));
        legend.add(legendItem("Аварийный ряд", Theme.SURFACE, EXIT_LINE));
        JScrollPane scroll = new JScrollPane(canvas);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(Theme.SURFACE);
        scroll.getVerticalScrollBar().setUnitIncrement(UiScale.px(16));
        scroll.getHorizontalScrollBar().setUnitIncrement(UiScale.px(16));
        JPanel cardBody = new JPanel(new BorderLayout());
        cardBody.setOpaque(false);
        cardBody.add(legend, BorderLayout.NORTH);
        cardBody.add(scroll, BorderLayout.CENTER);
        Card card = new Card();
        card.setContent(cardBody);
        content.add(card, BorderLayout.CENTER);

        JButton cancel = Buttons.secondary("Отмена");
        cancel.addActionListener(e -> dispose());
        chooseButton.setEnabled(false);
        chooseButton.addActionListener(e -> {
            result = canvas.selected().number();
            dispose();
        });
        info.setForeground(Theme.TEXT_MUTED);
        JPanel bottom = new JPanel(new MigLayout("insets 0, fillx, gap 8", "[grow][][]", "[center]"));
        bottom.setOpaque(false);
        bottom.add(info);
        bottom.add(cancel);
        bottom.add(chooseButton);

        setContentPane(Dialogs.content(content, bottom));
        getRootPane().setDefaultButton(chooseButton);
        Dialogs.fitToScreen(this);

        UiAsync.run(this,
                () -> ApiClient.get().get("/api/flights/" + flightId + "/seats", SeatMapDto.class),
                map -> {
                    canvas.setMap(map);
                    // Схема приходит после открытия: размер подгоняется под неё.
                    Dialogs.fitToScreen(this);
                },
                ex -> {
                    JOptionPane.showMessageDialog(this, ex.getMessage(), "Ошибка", JOptionPane.ERROR_MESSAGE);
                    dispose();
                },
                null);
    }

    // Номер места или null, если пользователь отказался. cabin — ECONOMY / BUSINESS: места другого класса
    // видны, но недоступны. currentSeat — уже выбранное место (своё при смене места): оно показано выбранным,
    // а не занятым; может быть null.
    public static String choose(Window owner, int flightId, String cabin, String currentSeat) {
        SeatMapDialog d = new SeatMapDialog(owner, flightId, cabin, currentSeat);
        d.setVisible(true);
        return d.result;
    }

    private static JLabel legendItem(String text, Color fill, Color line) {
        JLabel l = new JLabel(text, new Swatch(fill, line), JLabel.LEFT);
        l.setFont(Theme.smallFont());
        l.setForeground(Theme.TEXT_MUTED);
        l.setIconTextGap(UiScale.px(6));
        return l;
    }

    private boolean occupied(SeatDto s) {
        return s.occupied() && !s.number().equals(currentSeat);
    }

    private boolean selectable(SeatDto s) {
        if (occupied(s) || (cabin != null && !cabin.equals(s.cabinClass()))) {
            return false;
        }
        boolean w = windowOnly.isSelected();
        boolean a = aisleOnly.isSelected();
        return (!w && !a) || (w && "WINDOW".equals(s.position())) || (a && "AISLE".equals(s.position()));
    }

    // «Место 4A, эконом, у окна»
    private String describe(SeatDto s) {
        String pos = switch (s.position()) {
            case "WINDOW" -> "у окна";
            case "AISLE" -> "у прохода";
            default -> "посередине";
        };
        StringBuilder sb = new StringBuilder("Место ").append(s.number()).append(", ")
                .append(Labels.cabin(s.cabinClass()).toLowerCase()).append(", ").append(pos);
        if (s.exitRow()) {
            sb.append(", аварийный ряд");
        }
        if (s.number().equals(currentSeat)) {
            sb.append(", текущее место");
        } else if (occupied(s)) {
            sb.append(", занято");
        } else if (cabin != null && !cabin.equals(s.cabinClass())) {
            sb.append(", другой класс");
        }
        return sb.toString();
    }

    // Сетка салона. Столбец 0 — буквы мест, далее по столбцу на ряд (между бизнесом и экономом — пустой).
    // Строки — позиции поперёк салона по самой широкой раскладке; строка прохода несёт номера рядов.
    private class SeatCanvas extends JComponent implements Scrollable {
        private final List<SeatDto> seats = new ArrayList<>();
        private final List<Integer> seatCol = new ArrayList<>();
        private final List<Integer> seatLine = new ArrayList<>();
        private final List<int[]> rowLabels = new ArrayList<>();
        private String reference = "";
        private int aisleLine = -1;
        private int cols;
        private double[] hover = new double[0];
        private double[] picked = new double[0];
        private int hoverIndex = -1;
        private int selectedIndex = -1;
        private Motion.Handle motion = new Motion.Handle();

        SeatCanvas() {
            setOpaque(false);
            setToolTipText("");
            MouseAdapter mouse = new MouseAdapter() {
                @Override
                public void mouseMoved(MouseEvent e) {
                    setHover(seatAt(e.getX(), e.getY()));
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    setHover(-1);
                }

                @Override
                public void mouseReleased(MouseEvent e) {
                    int i = seatAt(e.getX(), e.getY());
                    if (i >= 0 && selectable(seats.get(i))) {
                        select(i);
                    }
                }
            };
            addMouseListener(mouse);
            addMouseMotionListener(mouse);
        }

        void setMap(SeatMapDto map) {
            setTitle("Выбор места: " + map.aircraftName());
            String biz = map.businessLayout() == null ? "" : map.businessLayout();
            String eco = map.economyLayout();
            reference = biz.length() > eco.length() ? biz : eco;
            aisleLine = reference.indexOf('-');
            int col = 0;
            int lastRow = -1;
            for (SeatDto s : map.seats()) {
                if (s.row() != lastRow) {
                    if (!seats.isEmpty() && "ECONOMY".equals(s.cabinClass())
                            && "BUSINESS".equals(seats.get(seats.size() - 1).cabinClass())) {
                        col++;
                    }
                    col++;
                    lastRow = s.row();
                    rowLabels.add(new int[]{col, s.row()});
                }
                String layout = "BUSINESS".equals(s.cabinClass()) ? biz : eco;
                int line = reference.indexOf(s.letter().charAt(0));
                if (line < 0) {
                    line = (reference.length() - layout.length()) / 2 + layout.indexOf(s.letter().charAt(0));
                }
                seats.add(s);
                seatCol.add(col);
                seatLine.add(line);
                if (s.number().equals(currentSeat) && selectable(s)) {
                    selectedIndex = seats.size() - 1;
                }
            }
            cols = col + 1;
            hover = new double[seats.size()];
            picked = new double[seats.size()];
            if (selectedIndex >= 0) {
                picked[selectedIndex] = 1;
            }
            updateInfo();
            revalidate();
            repaint();
        }

        SeatDto selected() {
            return selectedIndex < 0 ? null : seats.get(selectedIndex);
        }

        void applyFilter() {
            if (selectedIndex >= 0 && !selectable(seats.get(selectedIndex))) {
                selectedIndex = -1;
            }
            if (hoverIndex >= 0 && !selectable(seats.get(hoverIndex))) {
                hoverIndex = -1;
            }
            updateInfo();
            animate();
        }

        private void select(int i) {
            selectedIndex = i;
            updateInfo();
            animate();
        }

        private void setHover(int i) {
            int target = i >= 0 && selectable(seats.get(i)) ? i : -1;
            setCursor(Cursor.getPredefinedCursor(target >= 0 ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
            if (target != hoverIndex) {
                hoverIndex = target;
                animate();
            }
        }

        private void updateInfo() {
            SeatDto s = selected();
            chooseButton.setEnabled(s != null);
            info.setText(s == null ? "Выберите место" : describe(s));
        }

        // Подсветка наведения и переход к ACCENT при выборе: 120 мс от текущего состояния (DS §7).
        private void animate() {
            motion.cancel();
            double[] hoverFrom = hover.clone();
            double[] pickedFrom = picked.clone();
            motion = Motion.animate(120, p -> {
                for (int i = 0; i < seats.size(); i++) {
                    double h = i == hoverIndex ? 1 : 0;
                    double s = i == selectedIndex ? 1 : 0;
                    hover[i] = hoverFrom[i] + (h - hoverFrom[i]) * p;
                    picked[i] = pickedFrom[i] + (s - pickedFrom[i]) * p;
                }
                repaint();
            }, null);
        }

        @Override
        public void removeNotify() {
            motion.cancel();
            super.removeNotify();
        }

        // Сторона клетки = min(ширина / столбцы, высота / строки), от 28 до 48 (до масштаба).
        private int cell() {
            if (cols == 0 || reference.isEmpty()) {
                return UiScale.px(MIN_SEAT);
            }
            int side = Math.min(getWidth() / cols, getHeight() / reference.length());
            return Math.max(UiScale.px(MIN_SEAT), Math.min(UiScale.px(MAX_SEAT), side));
        }

        private int originX(int cell) {
            return Math.max(0, (getWidth() - cell * cols) / 2);
        }

        private int originY(int cell) {
            return Math.max(0, (getHeight() - cell * reference.length()) / 2);
        }

        private int seatAt(int x, int y) {
            int cell = cell();
            int c = Math.floorDiv(x - originX(cell), cell);
            int l = Math.floorDiv(y - originY(cell), cell);
            for (int i = 0; i < seats.size(); i++) {
                if (seatCol.get(i) == c && seatLine.get(i) == l) {
                    return i;
                }
            }
            return -1;
        }

        @Override
        public String getToolTipText(MouseEvent e) {
            int i = seatAt(e.getX(), e.getY());
            return i < 0 ? null : describe(seats.get(i));
        }

        @Override
        protected void paintComponent(Graphics g) {
            if (seats.isEmpty()) {
                return;
            }
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int cell = cell();
            int x0 = originX(cell);
            int y0 = originY(cell);

            g2.setFont(Theme.smallFont());
            g2.setColor(Theme.TEXT_MUTED);
            for (int l = 0; l < reference.length(); l++) {
                if (reference.charAt(l) != '-') {
                    centered(g2, String.valueOf(reference.charAt(l)), x0, y0 + l * cell, cell);
                }
            }
            if (aisleLine >= 0) {
                for (int[] r : rowLabels) {
                    centered(g2, String.valueOf(r[1]), x0 + r[0] * cell, y0 + aisleLine * cell, cell);
                }
            }

            float letter = Math.max(UiScale.px(11), Math.min(UiScale.px(16), cell * 0.4f));
            g2.setFont(Theme.semibold(13).deriveFont(letter));
            int gap = Math.max(UiScale.px(2), cell / 10);
            float arc = Math.min(UiScale.px(8), cell / 3f);
            for (int i = 0; i < seats.size(); i++) {
                paintSeat(g2, i, x0 + seatCol.get(i) * cell + gap, y0 + seatLine.get(i) * cell + gap,
                        cell - 2 * gap, arc);
            }
            g2.dispose();
        }

        private void paintSeat(Graphics2D g2, int i, int x, int y, int size, float arc) {
            SeatDto s = seats.get(i);
            boolean business = "BUSINESS".equals(s.cabinClass());
            Color fill;
            Color line;
            Color text;
            if (occupied(s)) {
                fill = OCCUPIED_FILL;
                line = OCCUPIED_FILL;
                text = OCCUPIED_TEXT;
            } else {
                fill = business ? BUSINESS_FILL : ECONOMY_FILL;
                line = business ? BUSINESS_LINE : ECONOMY_LINE;
                text = Theme.TEXT;
                if (!selectable(s)) {
                    fill = Motion.mix(fill, Theme.SURFACE, 0.6);
                    line = Motion.mix(line, Theme.SURFACE, 0.5);
                    text = DISABLED_TEXT;
                }
            }
            if (s.exitRow()) {
                line = EXIT_LINE;
            }
            fill = Motion.mix(fill, line, hover[i] * 0.6);
            line = Motion.mix(line, Theme.ACCENT, hover[i]);
            fill = Motion.mix(fill, Theme.ACCENT, picked[i]);
            line = Motion.mix(line, Theme.ACCENT, picked[i]);
            text = Motion.mix(text, Color.WHITE, picked[i]);

            float stroke = UiScale.px(1) * (s.exitRow() ? 2f : 1f);
            RoundRectangle2D.Float shape = new RoundRectangle2D.Float(x + stroke / 2, y + stroke / 2,
                    size - stroke, size - stroke, arc, arc);
            g2.setColor(fill);
            g2.fill(shape);
            g2.setColor(line);
            g2.setStroke(new BasicStroke(stroke));
            g2.draw(shape);
            g2.setColor(text);
            centered(g2, s.letter(), x, y, size);
        }

        private void centered(Graphics2D g2, String text, int x, int y, int size) {
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(text, x + (size - fm.stringWidth(text)) / 2,
                    y + (size - fm.getHeight()) / 2 + fm.getAscent());
        }

        // Наименьший размер — клетка 28; если окно меньше, появляется прокрутка.
        @Override
        public Dimension getPreferredSize() {
            return size(UiScale.px(MIN_SEAT));
        }

        // Окно открывается с клеткой 40, если столько помещается на экран.
        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return size(UiScale.px(PREF_SEAT));
        }

        private Dimension size(int cell) {
            return new Dimension(Math.max(1, cols) * cell, Math.max(1, reference.length()) * cell);
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) {
            return UiScale.px(MIN_SEAT);
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) {
            return UiScale.px(MIN_SEAT) * 4;
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return getParent() instanceof JViewport v && v.getWidth() >= getPreferredSize().width;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return getParent() instanceof JViewport v && v.getHeight() >= getPreferredSize().height;
        }
    }

    // Образец цвета в легенде.
    private static class Swatch implements Icon {
        private final Color fill;
        private final Color line;

        Swatch(Color fill, Color line) {
            this.fill = fill;
            this.line = line;
        }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int s = getIconWidth();
            float stroke = UiScale.px(1) * 1.5f;
            RoundRectangle2D.Float shape = new RoundRectangle2D.Float(x + stroke / 2, y + stroke / 2, s - stroke,
                    s - stroke, UiScale.px(4), UiScale.px(4));
            g2.setColor(fill);
            g2.fill(shape);
            g2.setColor(line);
            g2.setStroke(new BasicStroke(stroke));
            g2.draw(shape);
            g2.dispose();
        }

        @Override
        public int getIconWidth() {
            return UiScale.px(14);
        }

        @Override
        public int getIconHeight() {
            return UiScale.px(14);
        }
    }
}
