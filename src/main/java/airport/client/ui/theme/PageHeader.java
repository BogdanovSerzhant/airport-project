package airport.client.ui.theme;

import net.miginfocom.swing.MigLayout;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;

// Заголовок страницы 20, подзаголовок 12 TEXT_MUTED, справа действия страницы. В узком окне действия
// переносятся под заголовок, а их ряд — на несколько строк (DS §3 «Вмещаемость»).
public class PageHeader extends JPanel {
    private final JPanel actions = new JPanel(new WrapLayout(8, 8));

    public PageHeader(String title, String subtitle) {
        JPanel texts = new JPanel(new MigLayout("insets 0, fillx, gap 0 2, wrap 1", "[grow,fill]"));
        texts.setOpaque(false);
        setLayout(new TrailingLayout(texts, 16));
        setBorder(BorderFactory.createEmptyBorder(0, 0, UiScale.px(16), 0));
        setOpaque(false);
        actions.setOpaque(false);
        JLabel titleLabel = new JLabel(title);
        titleLabel.setFont(Theme.pageTitleFont());
        JLabel subtitleLabel = new JLabel(subtitle);
        subtitleLabel.setFont(Theme.smallFont());
        subtitleLabel.setForeground(Theme.TEXT_MUTED);
        texts.add(titleLabel);
        texts.add(subtitleLabel);
        add(texts);
        add(actions);
    }

    public void addAction(JComponent action) {
        actions.add(action);
        revalidate();
    }
}
