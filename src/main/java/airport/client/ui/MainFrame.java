package airport.client.ui;

import airport.client.ClientMain;
import airport.client.api.ApiClient;
import airport.client.ui.theme.Buttons;
import airport.client.ui.theme.Motion;
import airport.client.ui.theme.Sidebar;
import airport.client.ui.theme.Theme;
import airport.client.ui.theme.UiScale;
import airport.client.ui.theme.VerticalScroll;
import airport.common.dto.LoginResponse;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLayer;
import javax.swing.JPanel;
import javax.swing.Timer;
import javax.swing.plaf.LayerUI;
import java.awt.AlphaComposite;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.image.BufferedImage;

// Каркас окна (DS §3): боковая панель слева, справа разделы на CardLayout поверх CANVAS.
public class MainFrame extends JFrame {
    private final CardLayout cardLayout = new CardLayout();
    private final JPanel contentPanel = new JPanel(cardLayout);
    private final Sidebar sidebar = new Sidebar();
    private final PageFade fade = new PageFade();
    private final JLayer<JComponent> contentLayer = new JLayer<>(contentPanel, fade);
    private String currentCard;

    // user == null — гость.
    public MainFrame(LoginResponse user) {
        setTitle("Система автоматизации работы аэропорта");
        setMinimumSize(new Dimension(1024, 700));
        UiScale.sizeToScreen(this, 0.8);
        maximize();
        setDefaultCloseOperation(EXIT_ON_CLOSE);

        int pad = UiScale.px(Theme.PAD_PAGE);
        contentPanel.setBackground(Theme.CANVAS);
        contentPanel.setBorder(BorderFactory.createEmptyBorder(pad, pad, pad, pad));
        sidebar.setOnSelect(this::switchTo);
        sidebar.setFooter(user == null ? "Гость" : user.displayName(),
                user == null ? "Вход не выполнен" : Labels.role(user.role()), userAction(user));

        buildMenu(user == null ? "GUEST" : user.role(), user);

        add(sidebar, BorderLayout.WEST);
        add(contentLayer, BorderLayout.CENTER);
        repaintAfterWindowChanges();
    }

    // Окно на весь экран. На macOS MAXIMIZED_BOTH до показа окна раскладывает содержимое с неверными отступами
    // рамки (верх уходит под заголовок окна), поэтому там окно сразу получает размер рабочей области экрана.
    private void maximize() {
        if (System.getProperty("os.name", "").toLowerCase().contains("mac")) {
            setBounds(GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds());
        } else {
            setExtendedState(MAXIMIZED_BOTH);
        }
    }

    // После показа, изменения размера и возврата из диалога окно заново раскладывается и перерисовывается
    // целиком (не чаще раза в 100 мс): на macOS иначе в буфере окна остаются пиксели прежней раскладки
    // (двойной блок пользователя в боковой панели).
    private void repaintAfterWindowChanges() {
        Timer relayout = new Timer(100, e -> {
            invalidate();
            validate();
            getRootPane().repaint();
        });
        relayout.setRepeats(false);
        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                relayout.restart();
            }

            @Override
            public void componentShown(ComponentEvent e) {
                relayout.restart();
            }
        });
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowActivated(WindowEvent e) {
                relayout.restart();
            }
        });
    }

    // Меню по роли (PRD §9), группы — DS §3. Остальные пункты добавляют следующие задачи через addNavItem,
    // ветвясь по role. Открывается первый добавленный раздел.
    private void buildMenu(String role, LoginResponse user) {
        switch (role) {
            case "PASSENGER" -> {
                addNavItem(Sidebar.PASSENGER, "search", "Поиск рейсов", "search", new SearchPanel(user));
                addNavItem(Sidebar.PASSENGER, "ticket", "Мои поездки", "trips",
                        new MyTripsPanel(() -> showCard("search")));
                addNavItem(Sidebar.PASSENGER, "board", "Табло", "board", new BoardPanel());
            }
            case "GUEST" -> {
                addNavItem(Sidebar.PASSENGER, "search", "Поиск рейсов", "search", new SearchPanel(null));
                addNavItem(Sidebar.PASSENGER, "board", "Табло", "board", new BoardPanel());
            }
            default -> {
                addNavItem(Sidebar.AIRPORT, "board", "Табло", "board", new BoardPanel());
                addNavItem(Sidebar.AIRPORT, "search", "Поиск рейсов", "search", new SearchPanel(user));
                if ("AGENT".equals(role) || "ADMIN".equals(role)) {
                    addNavItem(Sidebar.AIRPORT, "desk", "Стойка регистрации", "counter", new CheckInCounterPanel());
                    addNavItem(Sidebar.AIRPORT, "bag", "Сдача багажа", "bagdrop", new BaggageDropPanel());
                    addNavItem(Sidebar.AIRPORT, "gate", "Гейт", "gate", new GatePanel());
                }
                if ("ADMIN".equals(role)) {
                    addNavItem(Sidebar.MANAGEMENT, "plane", "Рейсы", "flights", new FlightsAdminPanel());
                }
            }
        }
    }

    public void showCard(String card) {
        sidebar.select(card);
    }

    // group — Sidebar.PASSENGER / AIRPORT / MANAGEMENT; iconName — файл из resources/icons без .svg.
    // Раздел лежит в вертикальной прокрутке: в низком или узком окне ничего не обрезается (DS §3 «Вмещаемость»).
    public void addNavItem(String group, String iconName, String text, String card, JPanel panel) {
        contentPanel.add(VerticalScroll.of(panel), card);
        sidebar.addItem(group, iconName, text, card);
        if (currentCard == null) {
            sidebar.select(card);
        }
    }

    // Новый раздел проявляется поверх снимка старого (DS §7).
    private void switchTo(String card) {
        if (card.equals(currentCard)) {
            return;
        }
        if (currentCard != null && contentPanel.isShowing() && Motion.enabled()
                && contentPanel.getWidth() > 0 && contentPanel.getHeight() > 0) {
            fade.start(contentPanel, contentLayer);
        }
        currentCard = card;
        cardLayout.show(contentPanel, card);
    }

    @Override
    public void removeNotify() {
        fade.cancel();
        super.removeNotify();
    }

    private JButton userAction(LoginResponse user) {
        JButton button = user == null ? Buttons.secondary("Войти") : Buttons.icon("logout", "Выйти");
        button.addActionListener(e -> {
            button.setEnabled(false);
            if (user == null) {
                ClientMain.showLogin(null);
            } else {
                logout();
            }
        });
        return button;
    }

    // Выход не зависит от ответа сервера: токен всё равно сбрасывается.
    private void logout() {
        Thread t = new Thread(() -> {
            try {
                ApiClient.get().post("/api/auth/logout", null, Void.class);
            } catch (RuntimeException ignored) {
                // сервер недоступен или сеанс уже закрыт
            }
            javax.swing.SwingUtilities.invokeLater(() -> ClientMain.showLogin(null));
        });
        t.setDaemon(true);
        t.start();
    }

    // Рисует снимок прежнего раздела, а поверх — новый раздел с нарастающей непрозрачностью.
    private static class PageFade extends LayerUI<JComponent> {
        private BufferedImage snapshot;
        private float alpha = 1;
        private Motion.Handle motion = new Motion.Handle();

        void start(JComponent view, JComponent layer) {
            motion.cancel();
            double s = view.getGraphicsConfiguration().getDefaultTransform().getScaleX();
            BufferedImage img = new BufferedImage((int) Math.ceil(view.getWidth() * s),
                    (int) Math.ceil(view.getHeight() * s), BufferedImage.TYPE_INT_RGB);
            Graphics2D g = img.createGraphics();
            g.scale(s, s);
            view.paint(g);
            g.dispose();
            snapshot = img;
            alpha = 0;
            motion = Motion.animate(150, p -> {
                alpha = (float) p;
                layer.repaint();
            }, () -> {
                snapshot = null;
                layer.repaint();
            });
        }

        void cancel() {
            motion.cancel();
            snapshot = null;
        }

        @Override
        public void paint(Graphics g, JComponent c) {
            if (snapshot == null) {
                super.paint(g, c);
                return;
            }
            g.drawImage(snapshot, 0, 0, c.getWidth(), c.getHeight(), null);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setComposite(AlphaComposite.SrcOver.derive(alpha));
            super.paint(g2, c);
            g2.dispose();
        }
    }
}
