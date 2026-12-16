package airport.client.ui;

import airport.client.api.ApiClient;
import airport.client.api.UiAsync;
import airport.common.dto.SeatDto;
import airport.common.dto.SeatMapDto;

import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JToggleButton;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;
import java.util.LinkedHashMap;
import java.util.Map;

// Схема салона: по одной кнопке на место, фильтры «у окна» / «у прохода».
public class SeatMapDialog extends JDialog {
    private static final Color OCCUPIED = new Color(150, 150, 150);
    private static final Color FREE_ECONOMY = new Color(200, 230, 255);
    private static final Color FREE_BUSINESS = new Color(255, 235, 170);
    private static final Color SELECTED = new Color(60, 160, 90);
    private static final Color DIMMED = new Color(235, 235, 235);

    private final String cabin;
    private final JPanel grid = new JPanel(new GridBagLayout());
    private final JCheckBox windowOnly = new JCheckBox("Только у окна");
    private final JCheckBox aisleOnly = new JCheckBox("У прохода");
    private final JLabel info = new JLabel("Загрузка схемы...");
    private final JButton chooseButton = new JButton("Выбрать");
    private final ButtonGroup group = new ButtonGroup();
    private final Map<SeatDto, JToggleButton> buttons = new LinkedHashMap<>();
    private SeatDto selected;
    private String result;

    private SeatMapDialog(Window owner, int flightId, String cabin) {
        super(owner, "Выбор места", ModalityType.APPLICATION_MODAL);
        this.cabin = cabin;
        setLayout(new BorderLayout());

        JPanel top = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        top.add(windowOnly);
        top.add(aisleOnly);
        top.add(new JLabel("   ■ занято   □ свободно   зелёное — выбрано   рамка — аварийный ряд"));
        windowOnly.addActionListener(e -> applyFilter());
        aisleOnly.addActionListener(e -> applyFilter());

        JButton cancel = new JButton("Отмена");
        cancel.addActionListener(e -> dispose());
        chooseButton.setEnabled(false);
        chooseButton.addActionListener(e -> {
            result = selected.number();
            dispose();
        });
        JPanel bottom = new JPanel(new BorderLayout());
        bottom.setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));
        JPanel buttonsPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttonsPanel.add(cancel);
        buttonsPanel.add(chooseButton);
        bottom.add(info, BorderLayout.CENTER);
        bottom.add(buttonsPanel, BorderLayout.EAST);

        add(top, BorderLayout.NORTH);
        add(new JScrollPane(grid), BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);
        setSize(640, 620);
        setLocationRelativeTo(owner);

        UiAsync.run(this,
                () -> ApiClient.get().get("/api/flights/" + flightId + "/seats", SeatMapDto.class),
                this::build,
                ex -> {
                    javax.swing.JOptionPane.showMessageDialog(this, ex.getMessage(), "Ошибка",
                            javax.swing.JOptionPane.ERROR_MESSAGE);
                    dispose();
                },
                null);
    }

    // Возвращает номер места или null, если пользователь отказался. cabin — ECONOMY / BUSINESS:
    // места другого класса показываются, но недоступны.
    public static String choose(Window owner, int flightId, String cabin) {
        SeatMapDialog d = new SeatMapDialog(owner, flightId, cabin);
        d.setVisible(true);
        return d.result;
    }

    private void build(SeatMapDto map) {
        setTitle("Выбор места · " + map.aircraftName());
        int cols = Math.max(map.businessLayout().length(), map.economyLayout().length());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(1, 1, 1, 1);
        int gridRow = 0;
        int lastRow = -1;
        String lastCabin = null;
        for (SeatDto seat : map.seats()) {
            boolean business = "BUSINESS".equals(seat.cabinClass());
            String layout = business ? map.businessLayout() : map.economyLayout();
            if (seat.row() != lastRow) {
                if (!seat.cabinClass().equals(lastCabin)) {
                    lastCabin = seat.cabinClass();
                    addLetters(layout, cols, gridRow++);
                }
                lastRow = seat.row();
                gbc.gridx = 0;
                gbc.gridy = gridRow++;
                grid.add(new JLabel((business ? "Бизнес " : "Эконом ") + seat.row()), gbc);
            }
            int offset = (cols - layout.length()) / 2;
            gbc.gridx = 1 + offset + columnOf(layout, seat.letter().charAt(0));
            gbc.gridy = gridRow - 1;
            JToggleButton b = seatButton(seat);
            grid.add(b, gbc);
            buttons.put(seat, b);
        }
        applyFilter();
        info.setText("Выберите место");
        grid.revalidate();
        grid.repaint();
    }

    private void addLetters(String layout, int cols, int gridRow) {
        int offset = (cols - layout.length()) / 2;
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridy = gridRow;
        for (int i = 0; i < layout.length(); i++) {
            if (layout.charAt(i) != '-') {
                gbc.gridx = 1 + offset + i;
                grid.add(new JLabel(String.valueOf(layout.charAt(i)), JLabel.CENTER), gbc);
            }
        }
    }

    private static int columnOf(String layout, char letter) {
        return layout.indexOf(letter);
    }

    private JToggleButton seatButton(SeatDto seat) {
        JToggleButton b = new SeatButton(seat.letter());
        b.setBorder(BorderFactory.createLineBorder(Color.GRAY));
        b.setToolTipText(tooltip(seat));
        if (seat.exitRow()) {
            b.setBorder(BorderFactory.createLineBorder(new Color(230, 120, 0), 2));
        }
        group.add(b);
        b.addActionListener(e -> {
            selected = seat;
            chooseButton.setEnabled(true);
            info.setText(tooltip(seat));
            refreshColors();
        });
        return b;
    }

    private static String tooltip(SeatDto s) {
        String pos = switch (s.position()) {
            case "WINDOW" -> "у окна";
            case "AISLE" -> "у прохода";
            default -> "посередине";
        };
        return s.number() + " · " + Labels.cabin(s.cabinClass()) + " · " + pos
                + (s.exitRow() ? " · аварийный ряд" : "") + (s.occupied() ? " · занято" : "");
    }

    private boolean selectable(SeatDto s) {
        if (s.occupied() || (cabin != null && !cabin.equals(s.cabinClass()))) {
            return false;
        }
        boolean w = windowOnly.isSelected();
        boolean a = aisleOnly.isSelected();
        return (!w && !a) || (w && "WINDOW".equals(s.position())) || (a && "AISLE".equals(s.position()));
    }

    private void applyFilter() {
        if (selected != null && !selectable(selected)) {
            group.clearSelection();
            selected = null;
            chooseButton.setEnabled(false);
            info.setText("Выберите место");
        }
        refreshColors();
    }

    private void refreshColors() {
        buttons.forEach((seat, b) -> {
            boolean ok = selectable(seat);
            b.setEnabled(ok);
            if (seat.occupied()) {
                b.setBackground(OCCUPIED);
            } else if (seat == selected) {
                b.setBackground(SELECTED);
            } else if (!ok) {
                b.setBackground(DIMMED);
            } else {
                b.setBackground("BUSINESS".equals(seat.cabinClass()) ? FREE_BUSINESS : FREE_ECONOMY);
            }
        });
    }

    // Место рисуется вручную: цвет фона не зависит от системного look-and-feel (Windows, macOS, Flat).
    private static class SeatButton extends JToggleButton {
        SeatButton(String text) {
            super(text);
            setFocusPainted(false);
            setContentAreaFilled(false);
            setOpaque(false);
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(44, 28);
        }

        @Override
        public Dimension getMinimumSize() {
            return getPreferredSize();
        }

        @Override
        protected void paintComponent(java.awt.Graphics g) {
            g.setColor(getBackground());
            g.fillRect(0, 0, getWidth(), getHeight());
            g.setColor(isEnabled() ? Color.BLACK : Color.GRAY);
            java.awt.FontMetrics fm = g.getFontMetrics(getFont());
            g.setFont(getFont());
            g.drawString(getText(), (getWidth() - fm.stringWidth(getText())) / 2,
                    (getHeight() - fm.getHeight()) / 2 + fm.getAscent());
        }
    }
}
