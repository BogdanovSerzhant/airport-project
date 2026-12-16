package airport.client.ui.theme;

import com.formdev.flatlaf.util.UIScale;

import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.Window;

// Масштаб интерфейса от высоты экрана. FlatLaf применяет его поверх системного масштаба Java.
public final class UiScale {
    private static Double factor;

    private UiScale() {
    }

    // Высота экрана в логических пикселях / 900, в пределах 1.0..2.0. Считается один раз.
    public static synchronized double factor() {
        if (factor == null) {
            double f = 1.0;
            if (!GraphicsEnvironment.isHeadless()) {
                int h = GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice()
                        .getDefaultConfiguration().getBounds().height;
                f = Math.max(1.0, Math.min(2.0, h / 900.0));
            }
            factor = f;
        }
        return factor;
    }

    // Вызывается до FlatLightLaf.setup().
    public static void apply() {
        System.setProperty("flatlaf.uiScale", String.valueOf(factor()));
    }

    public static int px(int value) {
        return UIScale.scale(value);
    }

    // Шрифт с размером «до масштаба» -> шрифт нужного размера на экране.
    public static Font font(Font font) {
        return font.deriveFont(UIScale.scale(font.getSize2D()));
    }

    // Окно занимает долю экрана и встаёт по центру.
    public static void sizeToScreen(Window window, double fraction) {
        Rectangle screen = window.getGraphicsConfiguration().getBounds();
        window.setSize((int) (screen.width * fraction), (int) (screen.height * fraction));
        window.setLocationRelativeTo(null);
    }
}
