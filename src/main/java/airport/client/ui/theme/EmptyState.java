package airport.client.ui.theme;

import net.miginfocom.swing.MigLayout;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;

// Пустое состояние: иконка 32 TEXT_MUTED, строка о том, что можно сделать, и кнопка действия (если есть).
public class EmptyState extends JPanel {

    public EmptyState(String icon, String text, String actionText, Runnable action) {
        super(new MigLayout("fill, insets 0, wrap 1, gap 0 12", "[center]", "push[][][]push"));
        setOpaque(false);
        add(new JLabel(Icons.get(icon, 32, Theme.TEXT_MUTED)));
        JLabel label = new JLabel(text);
        label.setForeground(Theme.TEXT_MUTED);
        add(label);
        if (actionText != null && action != null) {
            JButton button = Buttons.secondary(actionText);
            button.addActionListener(e -> action.run());
            add(button);
        }
    }
}
