package airport.client.ui.theme;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.RenderingHints;

// Плашка статуса: полностью скруглённая, цвета по семантике OK / WARN / BAD / INFO / DONE.
public class StatusChip extends JComponent {
    // Значение ячейки таблицы для Tables.statusRenderer().
    public record Status(String code, String label) {
        @Override
        public String toString() {
            return label;
        }
    }

    private String code;
    private String text;

    public StatusChip(String code, String text) {
        setFont(Theme.semibold(12));
        setStatus(code, text);
    }

    public static StatusChip of(String code, String text) {
        return new StatusChip(code, text);
    }

    public void setStatus(String code, String text) {
        this.code = code;
        this.text = text == null ? "" : text;
        setToolTipText(this.text);
        revalidate();
        repaint();
    }

    @Override
    public Dimension getPreferredSize() {
        FontMetrics fm = getFontMetrics(getFont());
        Insets in = getInsets();
        return new Dimension(fm.stringWidth(text) + 2 * UiScale.px(8) + in.left + in.right,
                fm.getHeight() + 2 * UiScale.px(2) + in.top + in.bottom);
    }

    // Плашка не сжимается: текст статуса виден целиком (DS §3 «Вмещаемость»).
    @Override
    public Dimension getMinimumSize() {
        return getPreferredSize();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        if (isOpaque()) {
            g2.setColor(getBackground());
            g2.fillRect(0, 0, getWidth(), getHeight());
        }
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        Color[] colors = Theme.status(code);
        FontMetrics fm = g2.getFontMetrics(getFont());
        Insets in = getInsets();
        int padX = UiScale.px(8);
        int h = fm.getHeight() + 2 * UiScale.px(2);
        int w = Math.min(fm.stringWidth(text) + 2 * padX, getWidth() - in.left - in.right);
        int y = (getHeight() - h) / 2;
        g2.setColor(colors[1]);
        g2.fillRoundRect(in.left, y, w, h, h, h);
        g2.setColor(colors[0]);
        g2.setFont(getFont());
        g2.clipRect(in.left, y, w, h);
        g2.drawString(text, in.left + padX, y + UiScale.px(2) + fm.getAscent());
        g2.dispose();
    }

    // Отступ слева, чтобы плашка в ячейке стояла по одной линии с текстом соседних колонок.
    void setCellInsets() {
        setBorder(BorderFactory.createEmptyBorder(0, UiScale.px(3), 0, UiScale.px(3)));
    }
}
