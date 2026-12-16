package airport.client.ui;

import airport.common.dto.BoardRow;

import javax.swing.JTable;
import javax.swing.table.AbstractTableModel;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.util.ArrayList;
import java.util.List;

// Таблица табло: строка окрашена по statusCode (OK / WARN / BAD / DONE).
public class BoardTable extends JTable {
    private static final String[] COLUMNS = {"Время", "Ожидается", "Рейс", "Авиакомпания", "Город",
            "Гейт", "Стойки", "Лента", "Статус"};

    private final boolean dark;
    private final BoardModel model = new BoardModel();

    public BoardTable(boolean dark) {
        this.dark = dark;
        setModel(model);
        setRowHeight(dark ? 34 : 26);
        setFont(new Font("Arial", Font.PLAIN, dark ? 18 : 14));
        getTableHeader().setFont(new Font("Arial", Font.BOLD, dark ? 18 : 14));
        setFillsViewportHeight(true);
        setRowSelectionAllowed(false);
        if (dark) {
            setBackground(new Color(10, 20, 35));
            setGridColor(new Color(40, 55, 80));
        }
    }

    public void setRows(List<BoardRow> rows) {
        model.rows = new ArrayList<>(rows);
        model.fireTableDataChanged();
    }

    public int rowsCount() {
        return model.rows.size();
    }

    @Override
    public Component prepareRenderer(javax.swing.table.TableCellRenderer r, int row, int col) {
        Component c = super.prepareRenderer(r, row, col);
        String code = model.rows.get(convertRowIndexToModel(row)).statusCode();
        c.setBackground(background(code));
        c.setForeground(dark ? foreground(code) : Color.BLACK);
        return c;
    }

    private Color background(String code) {
        if (dark) {
            return new Color(10, 20, 35);
        }
        return switch (code == null ? "" : code) {
            case "OK" -> new Color(220, 245, 225);
            case "WARN" -> new Color(255, 243, 205);
            case "BAD" -> new Color(255, 220, 220);
            case "DONE" -> new Color(235, 235, 235);
            default -> Color.WHITE;
        };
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
                default -> b.statusLabel();
            };
        }
    }
}
