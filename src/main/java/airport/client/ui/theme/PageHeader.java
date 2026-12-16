package airport.client.ui.theme;

import net.miginfocom.swing.MigLayout;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;

// Заголовок страницы 20, подзаголовок 12 TEXT_MUTED, справа действия страницы.
public class PageHeader extends JPanel {
    private final JPanel actions = new JPanel(new MigLayout("insets 0, gap 8", "", "[center]"));

    public PageHeader(String title, String subtitle) {
        super(new MigLayout("insets 0 0 16 0, fillx, gap 0 2", "[grow,fill][]", "[][]"));
        setOpaque(false);
        actions.setOpaque(false);
        JLabel titleLabel = new JLabel(title);
        titleLabel.setFont(Theme.pageTitleFont());
        JLabel subtitleLabel = new JLabel(subtitle);
        subtitleLabel.setFont(Theme.smallFont());
        subtitleLabel.setForeground(Theme.TEXT_MUTED);
        add(titleLabel, "cell 0 0");
        add(subtitleLabel, "cell 0 1");
        add(actions, "cell 1 0, spany 2, aligny center");
    }

    public void addAction(JComponent action) {
        actions.add(action);
    }
}
