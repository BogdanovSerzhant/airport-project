package airport.client.ui.theme;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GraphicsConfiguration;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.Toolkit;

// Диалоги, которые целиком помещаются на экран (DS §3 «Вмещаемость»).
public final class Dialogs {
    private static final double MAX_SCREEN_SHARE = 0.9;

    private Dialogs() {
    }

    // Корень диалога: отступ 20, содержимое в вертикальной прокрутке, снизу панель кнопок вне прокрутки —
    // она видна всегда (buttons может быть null).
    public static JPanel content(JComponent body, JComponent buttons) {
        int pad = UiScale.px(Theme.PAD_PAGE);
        JPanel root = new JPanel(new BorderLayout(0, UiScale.px(16)));
        root.setBorder(BorderFactory.createEmptyBorder(pad, pad, pad, pad));
        root.add(VerticalScroll.of(body), BorderLayout.CENTER);
        if (buttons != null) {
            root.add(buttons, BorderLayout.SOUTH);
        }
        return root;
    }

    // pack(), затем не больше 90 % рабочей области экрана; минимум — по раскладке (панель кнопок целиком); по центру владельца (при первой подгонке).
    public static void fitToScreen(JDialog dialog) {
        GraphicsConfiguration gc = dialog.getGraphicsConfiguration();
        Rectangle screen = gc.getBounds();
        Insets taskbar = Toolkit.getDefaultToolkit().getScreenInsets(gc);
        fitToScreen(dialog, new Rectangle(screen.x + taskbar.left, screen.y + taskbar.top,
                screen.width - taskbar.left - taskbar.right, screen.height - taskbar.top - taskbar.bottom));
    }

    // То же для заданной рабочей области экрана.
    public static void fitToScreen(JDialog dialog, Rectangle screen) {
        dialog.setMinimumSize(null);
        dialog.pack();
        int width = Math.min(dialog.getWidth(), (int) (screen.width * MAX_SCREEN_SHARE));
        int height = Math.min(dialog.getHeight(), (int) (screen.height * MAX_SCREEN_SHARE));
        Dimension min = dialog.getMinimumSize();
        dialog.setMinimumSize(new Dimension(Math.min(min.width, width), Math.min(min.height, height)));
        dialog.setSize(width, height);
        // Повторная подгонка открытого диалога (данные пришли позже) не сдвигает его с места.
        if (!dialog.isShowing()) {
            dialog.setLocationRelativeTo(dialog.getOwner());
        }
    }
}
