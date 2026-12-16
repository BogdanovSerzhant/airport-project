package airport.client.ui.theme;

import com.formdev.flatlaf.FlatClientProperties;

import javax.swing.JButton;
import java.awt.Cursor;

// Кнопки дизайн-системы. Синяя — только главное действие экрана.
public final class Buttons {
    private Buttons() {
    }

    // Ключи default.* нужны, когда кнопка назначена кнопкой по умолчанию (Enter) в окне.
    public static JButton primary(String text) {
        JButton b = new JButton(text);
        b.putClientProperty(FlatClientProperties.STYLE, "borderWidth: 0;"
                + "background: #2563EB; foreground: #FFFFFF; hoverBackground: #1D4ED8;"
                + "pressedBackground: #1E40AF; focusedBorderColor: #1E40AF;"
                + "default.background: #2563EB; default.foreground: #FFFFFF; default.hoverBackground: #1D4ED8;"
                + "default.pressedBackground: #1E40AF; default.focusedBorderColor: #1E40AF; default.borderWidth: 0");
        return b;
    }

    // Белая с рамкой WARM, при наведении фон WARM_SOFT.
    public static JButton secondary(String text) {
        JButton b = new JButton(text);
        b.putClientProperty(FlatClientProperties.STYLE, "background: #FFFFFF; foreground: #1F2937;"
                + "borderColor: #D97757; hoverBorderColor: #D97757; focusedBorderColor: #D97757;"
                + "pressedBorderColor: #D97757; hoverBackground: #FBEAE4; pressedBackground: #F6D5C8;"
                + "focusedBackground: #FFFFFF");
        return b;
    }

    public static JButton danger(String text) {
        JButton b = new JButton(text);
        b.putClientProperty(FlatClientProperties.STYLE, "foreground: #B91C1C");
        return b;
    }

    // Кнопка-иконка без рамки, подпись во всплывающей подсказке.
    public static JButton icon(String svg, String tooltip) {
        JButton b = new JButton(Icons.get(svg, 16));
        b.setToolTipText(tooltip);
        b.setFocusable(false);
        b.setForeground(Theme.TEXT_MUTED);
        b.putClientProperty(FlatClientProperties.BUTTON_TYPE, FlatClientProperties.BUTTON_TYPE_TOOLBAR_BUTTON);
        return b;
    }

    // Ссылка: текст ACCENT без рамки.
    public static JButton link(String text) {
        JButton b = new JButton(text);
        b.setForeground(Theme.ACCENT);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.putClientProperty(FlatClientProperties.BUTTON_TYPE, FlatClientProperties.BUTTON_TYPE_BORDERLESS);
        return b;
    }
}
