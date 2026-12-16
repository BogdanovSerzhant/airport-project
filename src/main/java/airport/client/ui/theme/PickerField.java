package airport.client.ui.theme;

import com.formdev.flatlaf.FlatClientProperties;
import com.formdev.flatlaf.util.UIScale;
import net.miginfocom.swing.MigLayout;

import javax.swing.AbstractAction;
import javax.swing.Action;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.Popup;
import javax.swing.PopupFactory;
import javax.swing.SwingUtilities;
import java.awt.AWTEvent;
import java.awt.AlphaComposite;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsConfiguration;
import java.awt.Insets;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.AWTEventListener;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

// Общая часть DateField и TimeField (DS §8): текстовое поле с иконкой справа, всплывающая карточка,
// проверка ручного ввода и подсказка под полем. Фокус всегда остаётся в поле: клавиши
// всплывающего окна перехватываются привязками поля и действуют, пока окно открыто.
abstract class PickerField extends JTextField {
    // Содержимое всплывающего окна: управление с клавиатуры.
    interface Navigator {
        void move(int dx, int dy);

        void page(int direction);

        void choose();
    }

    private static final int SLIDE_PX = 4;
    private static final int FADE_MS = 120;

    private final String hintText;
    private final JLabel hint = new JLabel();
    private final List<Runnable> listeners = new ArrayList<>();
    private JPanel hintPanel;
    private boolean invalid;
    private Popup popup;
    private Navigator navigator;
    private Motion.Handle fade;
    private AWTEventListener outsideClick;
    private ComponentAdapter windowListener;
    private Window listenedWindow;

    PickerField(String icon, int columns, String placeholder, String hintText) {
        super(columns);
        this.hintText = hintText;
        Forms.placeholder(this, placeholder);
        hint.setFont(Theme.smallFont());
        hint.setForeground(Theme.TEXT_MUTED);
        hint.setVisible(false);

        JButton button = Buttons.icon(icon, null);
        button.addActionListener(e -> {
            requestFocusInWindow();
            if (isOpen()) {
                closePopup();
            } else {
                openPopup();
            }
        });
        putClientProperty(FlatClientProperties.TEXT_FIELD_TRAILING_COMPONENT, button);

        addActionListener(e -> commit());
        addFocusListener(new FocusAdapter() {
            @Override
            public void focusLost(FocusEvent e) {
                if (!e.isTemporary()) {
                    closePopup();
                    commit();
                }
            }
        });
        installKeys();
    }

    // Разбирает текст поля, обновляет состояние и подсказку. Возвращает true, если значение изменилось.
    abstract boolean parseText();

    // Новое содержимое окна для текущего значения; ссылку на поле оно использует только в колбэках.
    abstract JComponent createPopupContent();

    // Вызывать после разбора текста вручную или по выбору во всплывающем окне.
    public final void commit() {
        if (parseText()) {
            fireChange();
        }
    }

    public final void addChangeListener(Runnable listener) {
        listeners.add(listener);
    }

    final void fireChange() {
        for (Runnable l : new ArrayList<>(listeners)) {
            l.run();
        }
    }

    // Текст не распознан (значение null), в отличие от пустого поля.
    public final boolean isInvalid() {
        return invalid;
    }

    // message == null — ввод верный. Рамка WARM и подсказка под полем.
    final void setInvalid(String message) {
        invalid = message != null;
        putClientProperty(FlatClientProperties.OUTLINE, invalid ? Theme.WARM : null);
        setToolTipText(invalid ? message : null);
        if (invalid) {
            int width = Math.max(Math.max(getWidth(), getPreferredSize().width), UiScale.px(150));
            hint.setText("<html><div style='width:" + Math.round(width / UIScale.getUserScaleFactor()) + "px'>"
                    + message + "</div></html>");
        }
        hint.setVisible(invalid);
        if (hintPanel != null) {
            hintPanel.revalidate();
        }
    }

    final String defaultHint() {
        return hintText;
    }

    // Поле с подсказкой об ошибке ввода под ним. Подсказка занимает место только при ошибке.
    public final JPanel withHint() {
        if (hintPanel == null) {
            hintPanel = new JPanel(new MigLayout("insets 0, gap 0, wrap 1, hidemode 3", "[grow,fill]"));
            hintPanel.setOpaque(false);
            hintPanel.add(this);
            hintPanel.add(hint, "gaptop 2");
        }
        return hintPanel;
    }

    final boolean isOpen() {
        return popup != null;
    }

    // ---- всплывающее окно ----

    final void openPopup() {
        if (isOpen() || !isShowing()) {
            return;
        }
        commit();
        JComponent content = createPopupContent();
        navigator = (Navigator) content;
        Fade fadePanel = new Fade(content);
        Dimension size = fadePanel.getPreferredSize();
        Point at = place(size);
        popup = PopupFactory.getSharedInstance().getPopup(this, fadePanel, at.x, at.y);
        popup.show();
        fade = Motion.animate(FADE_MS, fadePanel::setProgress, null);

        outsideClick = event -> {
            if (event instanceof MouseEvent me && me.getID() == MouseEvent.MOUSE_PRESSED
                    && !SwingUtilities.isDescendingFrom(me.getComponent(), fadePanel)
                    && !SwingUtilities.isDescendingFrom(me.getComponent(), this)) {
                closePopup();
            }
        };
        Toolkit.getDefaultToolkit().addAWTEventListener(outsideClick, AWTEvent.MOUSE_EVENT_MASK);
        listenedWindow = SwingUtilities.getWindowAncestor(this);
        windowListener = new ComponentAdapter() {
            @Override
            public void componentMoved(ComponentEvent e) {
                closePopup();
            }

            @Override
            public void componentResized(ComponentEvent e) {
                closePopup();
            }
        };
        if (listenedWindow != null) {
            listenedWindow.addComponentListener(windowListener);
        }
    }

    final void closePopup() {
        if (popup == null) {
            return;
        }
        if (fade != null) {
            fade.cancel();
        }
        popup.hide();
        popup = null;
        navigator = null;
        Toolkit.getDefaultToolkit().removeAWTEventListener(outsideClick);
        if (listenedWindow != null) {
            listenedWindow.removeComponentListener(windowListener);
            listenedWindow = null;
        }
    }

    @Override
    public void removeNotify() {
        closePopup();
        super.removeNotify();
    }

    // Под полем у его левого края; не помещается по высоте — над полем, по ширине — сдвиг влево.
    // Границы — рабочая область того экрана, на котором стоит поле.
    private Point place(Dimension size) {
        Point field = getLocationOnScreen();
        GraphicsConfiguration gc = getGraphicsConfiguration();
        Rectangle area = gc.getBounds();
        Insets in = Toolkit.getDefaultToolkit().getScreenInsets(gc);
        area.x += in.left;
        area.y += in.top;
        area.width -= in.left + in.right;
        area.height -= in.top + in.bottom;
        int gap = UiScale.px(4);

        int x = Math.max(area.x, Math.min(field.x, area.x + area.width - size.width));
        int y = field.y + getHeight() + gap;
        if (y + size.height > area.y + area.height) {
            int above = field.y - gap - size.height;
            y = above >= area.y ? above : Math.max(area.y, area.y + area.height - size.height);
        }
        return new Point(x, y);
    }

    // ---- клавиатура ----

    private void installKeys() {
        bind(KeyStroke.getKeyStroke(KeyEvent.VK_LEFT, 0), n -> n.move(-1, 0));
        bind(KeyStroke.getKeyStroke(KeyEvent.VK_RIGHT, 0), n -> n.move(1, 0));
        bind(KeyStroke.getKeyStroke(KeyEvent.VK_UP, 0), n -> n.move(0, -1));
        bind(KeyStroke.getKeyStroke(KeyEvent.VK_DOWN, 0), n -> n.move(0, 1));
        bind(KeyStroke.getKeyStroke(KeyEvent.VK_PAGE_UP, 0), n -> n.page(-1));
        bind(KeyStroke.getKeyStroke(KeyEvent.VK_PAGE_DOWN, 0), n -> n.page(1));
        bind(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), n -> closePopup());

        // Enter: в открытом окне — выбрать, иначе обычное действие поля (разбор текста и ActionListener).
        Object enter = getInputMap().get(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0));
        Action original = enter == null ? null : getActionMap().get(enter);
        getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "picker-enter");
        getActionMap().put("picker-enter", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (navigator != null) {
                    navigator.choose();
                } else if (original != null) {
                    original.actionPerformed(e);
                }
            }
        });

        KeyStroke altDown = KeyStroke.getKeyStroke(KeyEvent.VK_DOWN, InputEvent.ALT_DOWN_MASK);
        getInputMap().put(altDown, "picker-open");
        getActionMap().put("picker-open", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                openPopup();
            }
        });
    }

    // Клавиша работает как «в окне», пока оно открыто; иначе остаётся действие поля (курсор) или
    // клавиша уходит дальше (Esc закрывает диалог).
    private void bind(KeyStroke key, Consumer<Navigator> whenOpen) {
        Object name = getInputMap().get(key);
        Action original = name == null ? null : getActionMap().get(name);
        String id = "picker-" + key;
        getInputMap().put(key, id);
        getActionMap().put(id, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (navigator != null) {
                    whenOpen.accept(navigator);
                } else if (original != null) {
                    original.actionPerformed(e);
                }
            }

            @Override
            public boolean isEnabled() {
                return navigator != null || (original != null && original.isEnabled());
            }
        });
    }

    // Окно проявляется и сдвигается на 4 px вниз (DS §8); без анимации сразу на месте.
    private static final class Fade extends JPanel {
        private double progress;

        Fade(JComponent content) {
            super(new java.awt.BorderLayout());
            setOpaque(false);
            add(content);
            progress = Motion.enabled() ? 0 : 1;
        }

        void setProgress(double value) {
            progress = value;
            repaint();
        }

        @Override
        public void paint(Graphics g) {
            if (progress >= 1) {
                super.paint(g);
                return;
            }
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setComposite(AlphaComposite.SrcOver.derive((float) progress));
            g2.translate(0, -UiScale.px(SLIDE_PX) * (1 - progress));
            super.paint(g2);
            g2.dispose();
        }
    }
}
