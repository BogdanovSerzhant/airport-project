package airport.client.ui.theme;

import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Insets;
import java.awt.LayoutManager;

// Ряд элементов слева направо, который переносится на следующую строку, если не помещается по ширине
// (DS §3 «Вмещаемость»). Элементы — в предпочтительном размере, по вертикали по центру строки.
// Высота зависит от текущей ширины, поэтому при смене числа строк раскладка повторяется (revalidate).
public class WrapLayout implements LayoutManager {
    private final int hgap;
    private final int vgap;
    private int lastHeight = -1;

    // Промежутки до масштаба (UiScale.px).
    public WrapLayout(int hgap, int vgap) {
        this.hgap = hgap;
        this.vgap = vgap;
    }

    @Override
    public Dimension preferredLayoutSize(Container target) {
        Dimension d = size(target, target.getWidth() == 0 ? Integer.MAX_VALUE : target.getWidth());
        lastHeight = d.height;
        return d;
    }

    // Ширина ряда в одну строку, независимо от текущей ширины контейнера.
    public int naturalWidth(Container target) {
        return size(target, Integer.MAX_VALUE).width;
    }

    // По ширине — самый широкий элемент: уже ряд не сжимается, а переносится.
    @Override
    public Dimension minimumLayoutSize(Container target) {
        Insets in = target.getInsets();
        int w = 0;
        for (Component c : target.getComponents()) {
            if (c.isVisible()) {
                w = Math.max(w, c.getPreferredSize().width);
            }
        }
        Dimension d = size(target, target.getWidth() == 0 ? Integer.MAX_VALUE : target.getWidth());
        return new Dimension(w + in.left + in.right, d.height);
    }

    private Dimension size(Container target, int targetWidth) {
        Insets in = target.getInsets();
        int max = targetWidth == Integer.MAX_VALUE ? Integer.MAX_VALUE : targetWidth - in.left - in.right;
        int h = UiScale.px(hgap);
        int v = UiScale.px(vgap);
        int width = 0;
        int height = 0;
        int rowWidth = 0;
        int rowHeight = 0;
        for (Component c : target.getComponents()) {
            if (!c.isVisible()) {
                continue;
            }
            Dimension d = c.getPreferredSize();
            if (rowWidth > 0 && rowWidth + h + d.width > max) {
                width = Math.max(width, rowWidth);
                height += rowHeight + v;
                rowWidth = 0;
                rowHeight = 0;
            }
            rowWidth += (rowWidth > 0 ? h : 0) + d.width;
            rowHeight = Math.max(rowHeight, d.height);
        }
        width = Math.max(width, rowWidth);
        height += rowHeight;
        return new Dimension(width + in.left + in.right, height + in.top + in.bottom);
    }

    @Override
    public void layoutContainer(Container target) {
        Insets in = target.getInsets();
        int max = target.getWidth() - in.left - in.right;
        if (size(target, target.getWidth()).height != lastHeight) {
            target.revalidate();
        }
        int h = UiScale.px(hgap);
        int v = UiScale.px(vgap);
        Component[] all = target.getComponents();
        int y = in.top;
        int i = 0;
        while (i < all.length) {
            // Строка: элементы, которые помещаются по ширине (хотя бы один).
            int end = i;
            int rowWidth = 0;
            int rowHeight = 0;
            while (end < all.length) {
                Component c = all[end];
                if (c.isVisible()) {
                    Dimension d = c.getPreferredSize();
                    if (rowWidth > 0 && rowWidth + h + d.width > max) {
                        break;
                    }
                    rowWidth += (rowWidth > 0 ? h : 0) + d.width;
                    rowHeight = Math.max(rowHeight, d.height);
                }
                end++;
            }
            int x = in.left;
            for (int k = i; k < end; k++) {
                Component c = all[k];
                if (c.isVisible()) {
                    Dimension d = c.getPreferredSize();
                    int w = Math.min(d.width, max);
                    c.setBounds(x, y + (rowHeight - d.height) / 2, w, d.height);
                    x += w + h;
                }
            }
            y += rowHeight + v;
            i = end;
        }
    }

    @Override
    public void addLayoutComponent(String name, Component comp) {
    }

    @Override
    public void removeLayoutComponent(Component comp) {
    }
}
