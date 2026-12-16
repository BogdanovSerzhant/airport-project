package airport.client.ui.theme;

import com.formdev.flatlaf.FlatClientProperties;
import net.miginfocom.swing.MigLayout;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;

// Форма на MigLayout: подпись слева, поле справа, промежутки 12 / 8.
public final class Forms {
    private Forms() {
    }

    public static JPanel panel() {
        JPanel p = new JPanel(new MigLayout("fillx, insets 0, gap 12 8", "[right][grow,fill]"));
        p.setOpaque(false);
        return p;
    }

    public static void row(JPanel panel, String label, JComponent field) {
        panel.add(new JLabel(label));
        panel.add(field, "wrap");
    }

    public static <T extends JComponent> T placeholder(T field, String text) {
        field.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, text);
        return field;
    }
}
