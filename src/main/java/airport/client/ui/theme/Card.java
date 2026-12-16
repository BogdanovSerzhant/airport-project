package airport.client.ui.theme;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;

// Белая поверхность с рамкой BORDER и скруглением 12, без тени. Отступ внутри 16.
// С заголовком: заголовок сверху, содержимое — через setContent (BorderLayout.CENTER).
public class Card extends JPanel {

    public Card() {
        super(new BorderLayout());
        setOpaque(false);
        setBackground(Theme.SURFACE);
        int pad = UiScale.px(Theme.PAD_CARD);
        setBorder(BorderFactory.createEmptyBorder(pad, pad, pad, pad));
    }

    public Card(String title) {
        this();
        JLabel label = new JLabel(title);
        label.setFont(Theme.cardTitleFont());
        label.setBorder(BorderFactory.createEmptyBorder(0, 0, UiScale.px(12), 0));
        add(label, BorderLayout.NORTH);
    }

    public void setContent(JComponent content) {
        add(content, BorderLayout.CENTER);
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        float arc = UiScale.px(Theme.ARC_CARD);
        float line = UiScale.px(1);
        g2.setColor(Theme.BORDER);
        g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), arc, arc));
        g2.setColor(getBackground());
        g2.fill(new RoundRectangle2D.Float(line, line, getWidth() - 2 * line, getHeight() - 2 * line,
                arc - line, arc - line));
        g2.dispose();
    }
}
