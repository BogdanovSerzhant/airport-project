package airport.client.ui;

import airport.client.ui.theme.Motion;
import airport.client.ui.theme.StatusChip;
import airport.client.ui.theme.Tables;
import airport.client.ui.theme.Theme;
import airport.client.ui.theme.UiScale;
import airport.common.dto.BoardRow;

import javax.swing.JTable;
import javax.swing.UIManager;
import javax.swing.table.AbstractTableModel;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

// Таблица табло. Светлая — через Tables, статус плашкой StatusChip; тёмная (Task 18) — строка окрашена по statusCode.
// Строки, у которых с прошлого обновления изменились статус, время или гейт, 2 с подсвечиваются жёлтым (DS §7).
public class BoardTable extends JTable {
    private static final String[] COLUMNS = {"Время", "Ожидается", "Рейс", "Авиакомпания", "Город",
            "Гейт", "Стойки", "Лента", "Статус"};
    private static final int[] WIDTHS = {70, 90, 80, 170, 170, 60, 70, 60, 300};
    private static final Color HIGHLIGHT_DARK = new Color(0x422006);

    private final boolean dark;
    private final BoardModel model = new BoardModel();
    private Set<Integer> changed = Set.of();
    private double highlight;
    private Motion.Handle highlightMotion = new Motion.Handle();

    public BoardTable(boolean dark) {
        this.dark = dark;
        setModel(model);
        setRowSelectionAllowed(false);
        if (dark) {
            setRowHeight(34);
            setFont(new Font("Arial", Font.PLAIN, 18));
            getTableHeader().setFont(new Font("Arial", Font.BOLD, 18));
            setFillsViewportHeight(true);
            setBackground(new Color(10, 20, 35));
            setGridColor(new Color(40, 55, 80));
        } else {
            Tables.style(this);
            getColumnModel().getColumn(COLUMNS.length - 1).setCellRenderer(Tables.statusRenderer());
            for (int i = 0; i < WIDTHS.length; i++) {
                getColumnModel().getColumn(i).setPreferredWidth(UiScale.px(WIDTHS[i]));
            }
        }
    }

    // Модель обновляется сразу; анимируется только подсветка изменившихся строк (сопоставление по flightId).
    public void setRows(List<BoardRow> rows) {
        Map<Integer, BoardRow> previous = new HashMap<>();
        for (BoardRow r : model.rows) {
            previous.put(r.flightId(), r);
        }
        Set<Integer> ids = new HashSet<>();
        for (BoardRow r : rows) {
            BoardRow p = previous.get(r.flightId());
            if (p != null && changed(p, r)) {
                ids.add(r.flightId());
            }
        }
        model.rows = new ArrayList<>(rows);
        model.fireTableDataChanged();
        if (!ids.isEmpty()) {
            highlightMotion.cancel();
            changed = ids;
            // p сглажен ease-out: 1 - p = (1 - t)³, кубический корень даёт равномерное угасание за 2 с.
            highlightMotion = Motion.animate(2000, p -> {
                highlight = Math.cbrt(1 - p);
                repaint();
            }, () -> changed = Set.of());
        }
    }

    public int rowsCount() {
        return model.rows.size();
    }

    @Override
    public void removeNotify() {
        highlightMotion.cancel();
        changed = Set.of();
        super.removeNotify();
    }

    @Override
    public Component prepareRenderer(javax.swing.table.TableCellRenderer r, int row, int col) {
        Component c = super.prepareRenderer(r, row, col);
        BoardRow b = model.rows.get(convertRowIndexToModel(row));
        if (dark) {
            c.setForeground(foreground(b.statusCode()));
        }
        // Фон ставится явно в каждой ячейке: DefaultTableCellRenderer запоминает setBackground для следующих строк.
        Color base = dark || row % 2 == 0 ? getBackground() : UIManager.getColor("Table.alternateRowColor");
        c.setBackground(highlight > 0 && changed.contains(b.flightId())
                ? Motion.mix(base, dark ? HIGHLIGHT_DARK : Theme.HIGHLIGHT, highlight) : base);
        return c;
    }

    private static boolean changed(BoardRow a, BoardRow b) {
        return !Objects.equals(a.statusCode(), b.statusCode()) || !Objects.equals(a.statusLabel(), b.statusLabel())
                || !Objects.equals(a.scheduledTime(), b.scheduledTime())
                || !Objects.equals(a.estimatedTime(), b.estimatedTime()) || !Objects.equals(a.gate(), b.gate());
    }

    private Color foreground(String code) {
        return switch (code == null ? "" : code) {
            case "OK" -> new Color(110, 230, 140);
            case "WARN" -> new Color(255, 205, 80);
            case "BAD" -> new Color(255, 110, 110);
            case "DONE" -> new Color(150, 160, 175);
            default -> Color.WHITE;
        };
    }

    // "2026-12-16T09:10" -> "09:10"
    private static String time(String iso) {
        return iso == null ? "" : iso.length() >= 16 ? iso.substring(11, 16) : iso;
    }

    private static class BoardModel extends AbstractTableModel {
        List<BoardRow> rows = new ArrayList<>();

        @Override
        public int getRowCount() {
            return rows.size();
        }

        @Override
        public int getColumnCount() {
            return COLUMNS.length;
        }

        @Override
        public String getColumnName(int c) {
            return COLUMNS[c];
        }

        @Override
        public Object getValueAt(int r, int c) {
            BoardRow b = rows.get(r);
            return switch (c) {
                case 0 -> time(b.scheduledTime());
                case 1 -> b.estimatedTime() == null || time(b.estimatedTime()).equals(time(b.scheduledTime()))
                        ? "" : time(b.estimatedTime());
                case 2 -> b.flightNumber();
                case 3 -> b.airline();
                case 4 -> b.city();
                case 5 -> b.gate() == null ? "" : b.gate();
                case 6 -> b.desks() == null ? "" : b.desks();
                case 7 -> b.belt() == null ? "" : b.belt();
                default -> new StatusChip.Status(b.statusCode(), b.statusLabel());
            };
        }
    }
}
