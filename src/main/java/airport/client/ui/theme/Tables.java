package airport.client.ui.theme;

import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.UIManager;
import javax.swing.table.JTableHeader;
import javax.swing.table.TableCellRenderer;
import java.awt.Dimension;

// Единый вид таблиц: строка 32, только горизонтальные линии, заголовок 12 TEXT_MUTED, выделение ACCENT_SOFT.
public final class Tables {
    private Tables() {
    }

    public static void style(JTable table) {
        table.setRowHeight(UiScale.px(32));
        table.setShowVerticalLines(false);
        table.setShowHorizontalLines(true);
        table.setGridColor(Theme.BORDER);
        table.setIntercellSpacing(new Dimension(0, 1));
        table.setFillsViewportHeight(true);
        table.setAutoResizeMode(JTable.AUTO_RESIZE_SUBSEQUENT_COLUMNS);
        JTableHeader header = table.getTableHeader();
        header.setFont(Theme.smallFont());
        header.setReorderingAllowed(false);
        if (header.getDefaultRenderer() instanceof JLabel label) {
            label.setHorizontalAlignment(SwingConstants.LEADING);
        }
    }

    // Ячейка со значением StatusChip.Status рисуется плашкой статуса.
    public static TableCellRenderer statusRenderer() {
        StatusChip chip = new StatusChip(null, "");
        chip.setOpaque(true);
        chip.setCellInsets();
        return (table, value, selected, focused, row, column) -> {
            StatusChip.Status s = value instanceof StatusChip.Status st ? st : new StatusChip.Status(null, "");
            chip.setStatus(s.code(), s.label());
            chip.setBackground(selected ? table.getSelectionBackground()
                    : row % 2 != 0 ? UIManager.getColor("Table.alternateRowColor") : table.getBackground());
            return chip;
        };
    }
}
