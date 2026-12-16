package airport.client.ui.theme;

import javax.swing.Timer;
import java.awt.Color;
import java.util.function.DoubleConsumer;

// Короткие переходы интерфейса (DS §7): javax.swing.Timer, шаг 15 мс, сглаживание ease-out cubic, всё в EDT.
public final class Motion {
    private static final int STEP_MS = 15;
    private static boolean enabled = true;

    private Motion() {
    }

    // Флаг ui.animations из client.properties.
    public static void setEnabled(boolean value) {
        enabled = value;
    }

    public static boolean enabled() {
        return enabled;
    }

    // onFrame получает прогресс 0..1 после сглаживания; onEnd может быть null.
    // Без анимации onFrame(1.0) вызывается сразу.
    public static Handle animate(int durationMs, DoubleConsumer onFrame, Runnable onEnd) {
        Handle handle = new Handle();
        if (!enabled || durationMs <= 0) {
            onFrame.accept(1.0);
            if (onEnd != null) {
                onEnd.run();
            }
            return handle;
        }
        long start = System.nanoTime();
        handle.timer = new Timer(STEP_MS, null);
        handle.timer.addActionListener(e -> {
            double t = Math.min(1.0, (System.nanoTime() - start) / 1e6 / durationMs);
            onFrame.accept(1 - Math.pow(1 - t, 3));
            if (t >= 1.0) {
                handle.timer.stop();
                if (onEnd != null) {
                    onEnd.run();
                }
            }
        });
        handle.timer.setInitialDelay(0);
        handle.timer.start();
        return handle;
    }

    public static Color mix(Color a, Color b, double t) {
        return new Color(
                (int) Math.round(a.getRed() + (b.getRed() - a.getRed()) * t),
                (int) Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                (int) Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * t),
                (int) Math.round(a.getAlpha() + (b.getAlpha() - a.getAlpha()) * t));
    }

    // Запущенная анимация. Перед повторным запуском на том же компоненте предыдущую отменяют.
    public static final class Handle {
        private Timer timer;

        public void cancel() {
            if (timer != null) {
                timer.stop();
            }
        }
    }
}
