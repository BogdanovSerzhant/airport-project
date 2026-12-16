package airport.client.ui.theme;

import net.miginfocom.swing.MigLayout;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

// Боковая навигация (DS §3): название, группы пунктов по ролям, блок пользователя внизу.
// Активный пункт подсвечен ACCENT_SOFT с полоской WARM; подсветка плавно переезжает между пунктами.
public class Sidebar extends JPanel {
    public static final String PASSENGER = "Пассажиру";
    public static final String AIRPORT = "Аэропорт";
    public static final String MANAGEMENT = "Управление";

    private final NavList nav = new NavList();
    private final Map<String, JPanel> groups = new LinkedHashMap<>();
    private final Map<String, Item> items = new HashMap<>();
    private final JPanel footer = new JPanel(new MigLayout("insets 12 20 12 12, fillx, gap 8 0",
            "[grow,fill][]", "[][]"));
    private Consumer<String> onSelect = id -> { };
    private Item active;
    private Rectangle indicatorFrom;
    private double indicatorProgress = 1;
    private Motion.Handle indicatorMotion = new Motion.Handle();

    public Sidebar() {
        super(new BorderLayout());
        setOpaque(true);
        setBackground(Theme.SIDEBAR);
        setBorder(BorderFactory.createMatteBorder(0, 0, 0, 1, Theme.BORDER));

        JLabel brand = new JLabel("Аэропорт Минск", Icons.get("plane", 16, Theme.TEXT), JLabel.LEFT);
        brand.setFont(Theme.semibold(15));
        brand.setIconTextGap(UiScale.px(8));
        brand.setBorder(BorderFactory.createEmptyBorder(UiScale.px(18), UiScale.px(20), UiScale.px(8), 0));
        add(brand, BorderLayout.NORTH);

        for (String g : new String[]{PASSENGER, AIRPORT, MANAGEMENT}) {
            group(g);
        }
        JPanel navHolder = new JPanel(new BorderLayout());
        // Все части панели непрозрачные и сами закрашивают фон SIDEBAR: при перерисовке любой области
        // (изменение размера окна, закрытие диалога) на экране не остаётся старых пикселей (DS §3 «Вмещаемость»).
        navHolder.setOpaque(true);
        navHolder.setBackground(Theme.SIDEBAR);
        navHolder.add(nav, BorderLayout.NORTH);
        JScrollPane scroll = new JScrollPane(navHolder);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(true);
        scroll.getViewport().setBackground(Theme.SIDEBAR);
        add(scroll, BorderLayout.CENTER);

        footer.setOpaque(true);
        footer.setBackground(Theme.SIDEBAR);
        footer.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.BORDER));
        add(footer, BorderLayout.SOUTH);
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(UiScale.px(232), super.getPreferredSize().height);
    }

    public void setOnSelect(Consumer<String> onSelect) {
        this.onSelect = onSelect;
    }

    // Пункт меню в группе PASSENGER / AIRPORT / MANAGEMENT; id — ключ раздела.
    public void addItem(String group, String icon, String text, String id) {
        JPanel g = group(group);
        g.setVisible(true);
        Item item = new Item(icon, text, id);
        g.add(item, "h 32!");
        items.put(id, item);
    }

    // Блок пользователя внизу: имя, роль и кнопка (выйти или войти).
    public void setFooter(String name, String caption, JButton action) {
        footer.removeAll();
        JLabel nameLabel = new JLabel(name);
        nameLabel.setFont(Theme.semibold(13));
        JLabel captionLabel = new JLabel(caption);
        captionLabel.setFont(Theme.smallFont());
        captionLabel.setForeground(Theme.TEXT_MUTED);
        footer.add(nameLabel, "cell 0 0");
        footer.add(captionLabel, "cell 0 1");
        footer.add(action, "cell 1 0, spany 2, aligny center, hmin pref");
        footer.revalidate();
    }

    // Делает пункт активным (с анимацией подсветки) и сообщает об этом onSelect.
    public void select(String id) {
        Item target = items.get(id);
        if (target == null || target == active) {
            return;
        }
        Rectangle start = active == null || !nav.isShowing() ? null : indicatorBounds();
        if (active != null) {
            active.setForeground(Theme.TEXT);
        }
        active = target;
        active.setForeground(Theme.ACCENT);
        indicatorMotion.cancel();
        if (start == null) {
            indicatorProgress = 1;
            nav.repaint();
        } else {
            indicatorFrom = start;
            indicatorMotion = Motion.animate(180, p -> {
                indicatorProgress = p;
                nav.repaint();
            }, null);
        }
        onSelect.accept(id);
    }

    @Override
    public void removeNotify() {
        indicatorMotion.cancel();
        items.values().forEach(i -> i.hoverMotion.cancel());
        super.removeNotify();
    }

    private JPanel group(String title) {
        return groups.computeIfAbsent(title, t -> {
            JPanel g = new JPanel(new MigLayout("insets 0, fillx, wrap 1, gap 0 2", "[grow,fill]"));
            g.setOpaque(false);
            JLabel header = new JLabel(t);
            header.setFont(Theme.smallFont());
            header.setForeground(Theme.TEXT_MUTED);
            header.setBorder(BorderFactory.createEmptyBorder(UiScale.px(12), UiScale.px(12), UiScale.px(4), 0));
            g.add(header);
            g.setVisible(false);
            nav.add(g);
            return g;
        });
    }

    private Rectangle indicatorBounds() {
        Rectangle to = SwingUtilities.convertRectangle(active.getParent(), active.getBounds(), nav);
        if (indicatorProgress >= 1 || indicatorFrom == null) {
            return to;
        }
        double p = indicatorProgress;
        return new Rectangle(to.x, (int) Math.round(indicatorFrom.y + (to.y - indicatorFrom.y) * p),
                to.width, (int) Math.round(indicatorFrom.height + (to.height - indicatorFrom.height) * p));
    }

    // Контейнер групп; под пунктами рисует подсветку активного пункта.
    private class NavList extends JPanel {
        NavList() {
            super(new MigLayout("insets 0 12 12 12, fillx, wrap 1, gap 0 4, hidemode 3", "[grow,fill]"));
            setOpaque(true);
            setBackground(Theme.SIDEBAR);
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (active == null) {
                return;
            }
            Rectangle r = indicatorBounds();
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int arc = UiScale.px(Theme.ARC_CONTROL);
            g2.setColor(Theme.ACCENT_SOFT);
            g2.fillRoundRect(r.x, r.y, r.width, r.height, arc, arc);
            int bar = UiScale.px(3);
            int inset = UiScale.px(8);
            g2.setColor(Theme.WARM);
            g2.fillRoundRect(r.x, r.y + inset, bar, r.height - 2 * inset, bar, bar);
            g2.dispose();
        }
    }

    // Пункт меню: иконка 16 + текст 13, высота 32, при наведении фон проявляется.
    private class Item extends JLabel {
        private Motion.Handle hoverMotion = new Motion.Handle();
        private double hover;

        Item(String icon, String text, String id) {
            super(text, Icons.get(icon, 16), LEFT);
            setFont(Theme.bodyFont());
            setForeground(Theme.TEXT);
            setIconTextGap(UiScale.px(10));
            setBorder(BorderFactory.createEmptyBorder(0, UiScale.px(12), 0, UiScale.px(8)));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                // Переход по отпусканию кнопки внутри пункта: щелчок со сдвигом указателя тоже срабатывает.
                @Override
                public void mouseReleased(MouseEvent e) {
                    if (SwingUtilities.isLeftMouseButton(e) && contains(e.getPoint())) {
                        select(id);
                    }
                }

                @Override
                public void mouseEntered(MouseEvent e) {
                    fadeHover(1);
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    fadeHover(0);
                }
            });
        }

        private void fadeHover(double target) {
            double start = hover;
            hoverMotion.cancel();
            hoverMotion = Motion.animate(120, p -> {
                hover = start + (target - start) * p;
                repaint();
            }, null);
        }

        @Override
        protected void paintComponent(Graphics g) {
            if (this != active && hover > 0) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                Color c = Theme.SIDEBAR_HOVER;
                g2.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), (int) Math.round(255 * hover)));
                int arc = UiScale.px(Theme.ARC_CONTROL);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), arc, arc);
                g2.dispose();
            }
            super.paintComponent(g);
        }
    }
}
