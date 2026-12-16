package airport.client.ui.theme;

import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Insets;
import java.awt.LayoutManager;

// Основной блок слева и действия справа (DS §3 «Вмещаемость»): действия — второй видимый компонент
// контейнера, по центру высоты. Если рядом с основным блоком, сжатым до минимума, действиям не хватает
// ширины, они встают под него справа. Предпочтительная высота зависит от текущей ширины, поэтому при смене
// режима раскладка повторяется (revalidate).
public class TrailingLayout implements LayoutManager {
    private final Component main;
    private final int gap;
    private boolean below;

    // gap — промежуток до масштаба (UiScale.px).
    public TrailingLayout(Component main, int gap) {
        this.main = main;
        this.gap = gap;
    }

    private Component trailing(Container parent) {
        for (Component c : parent.getComponents()) {
            if (c != main && c.isVisible() && c.getPreferredSize().width > 0) {
                return c;
            }
        }
        return null;
    }

    // Ширина действий в одну строку: у ряда с WrapLayout — без учёта текущей (возможно, узкой) ширины,
    // иначе после сужения окна ряд остался бы перенесённым и при расширении.
    private static int naturalWidth(Component t) {
        if (t instanceof Container c && c.getLayout() instanceof WrapLayout wrap) {
            return wrap.naturalWidth(c);
        }
        return t.getPreferredSize().width;
    }

    private boolean below(Container parent, Component trailing) {
        if (trailing == null || parent.getWidth() == 0) {
            return false;
        }
        Insets in = parent.getInsets();
        return parent.getWidth() - in.left - in.right
                < main.getMinimumSize().width + UiScale.px(gap) + naturalWidth(trailing);
    }

    @Override
    public Dimension preferredLayoutSize(Container parent) {
        Component t = trailing(parent);
        below = below(parent, t);
        return size(parent, main.getPreferredSize(), t, false);
    }

    // По ширине минимум — режим «под блоком».
    @Override
    public Dimension minimumLayoutSize(Container parent) {
        return size(parent, main.getMinimumSize(), trailing(parent), true);
    }

    private Dimension size(Container parent, Dimension m, Component t, boolean minimum) {
        Insets in = parent.getInsets();
        Dimension d = new Dimension(m);
        if (t != null) {
            Dimension tp = t.getPreferredSize();
            int tw = naturalWidth(t);
            if (below || minimum) {
                d.width = Math.max(m.width, minimum ? t.getMinimumSize().width : tw);
            } else {
                d.width = m.width + UiScale.px(gap) + tw;
            }
            d.height = below ? m.height + tp.height + UiScale.px(8) : Math.max(m.height, tp.height);
        }
        return new Dimension(d.width + in.left + in.right, d.height + in.top + in.bottom);
    }

    @Override
    public void layoutContainer(Container parent) {
        Component t = trailing(parent);
        if (below(parent, t) != below) {
            below = !below;
            parent.revalidate();
        }
        Insets in = parent.getInsets();
        int w = parent.getWidth() - in.left - in.right;
        int h = parent.getHeight() - in.top - in.bottom;
        if (t == null) {
            main.setBounds(in.left, in.top, w, h);
            return;
        }
        Dimension tp = t.getPreferredSize();
        int tw = Math.min(naturalWidth(t), w);
        if (below) {
            int mh = Math.min(main.getPreferredSize().height, h);
            main.setBounds(in.left, in.top, w, mh);
            t.setBounds(in.left + w - tw, in.top + mh + UiScale.px(8), tw,
                    Math.max(0, Math.min(tp.height, h - mh - UiScale.px(8))));
        } else {
            main.setBounds(in.left, in.top, w - UiScale.px(gap) - tw, h);
            t.setBounds(in.left + w - tw, in.top + (h - tp.height) / 2, tw, tp.height);
        }
    }

    @Override
    public void addLayoutComponent(String name, Component comp) {
    }

    @Override
    public void removeLayoutComponent(Component comp) {
    }
}
