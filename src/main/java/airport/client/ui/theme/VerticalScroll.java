package airport.client.ui.theme;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JViewport;
import javax.swing.Scrollable;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Rectangle;

// Вертикальная прокрутка без горизонтальной (DS §3 «Вмещаемость»): содержимое всегда шириной с окно.
// По высоте содержимое заполняет окно, пока в него помещается его минимальная высота
// (внутренние списки при этом прокручиваются сами), а в низком окне прокручивается целиком.
public final class VerticalScroll {
    private VerticalScroll() {
    }

    // Прокрутка без рамки на фоне CANVAS, шаг колеса px(16). Область прокрутки непрозрачная и закрашивается
    // целиком: при смене раздела или закрытии диалога на экране не остаётся пикселей прежнего содержимого.
    public static JScrollPane of(JComponent content) {
        JScrollPane scroll = new JScrollPane(new View(content), JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(true);
        scroll.getViewport().setBackground(Theme.CANVAS);
        scroll.getVerticalScrollBar().setUnitIncrement(UiScale.px(16));
        return scroll;
    }

    private static class View extends JPanel implements Scrollable {
        View(JComponent content) {
            super(new BorderLayout());
            setOpaque(false);
            add(content, BorderLayout.CENTER);
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) {
            return UiScale.px(16);
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) {
            return visible.height;
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return getParent() instanceof JViewport v && v.getHeight() >= getMinimumSize().height;
        }
    }
}
