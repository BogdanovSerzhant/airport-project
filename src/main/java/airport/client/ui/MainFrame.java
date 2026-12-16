package airport.client.ui;

import airport.client.ClientMain;
import airport.client.api.ApiClient;
import airport.common.dto.LoginResponse;

import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;

public class MainFrame extends JFrame {
    private final CardLayout cardLayout = new CardLayout();
    private final JPanel contentPanel = new JPanel(cardLayout);
    private final Color menuColor = new Color(25, 45, 70);
    private final JPanel sidebar = new JPanel();
    private boolean firstCard = true;

    // user == null — гость.
    public MainFrame(LoginResponse user) {
        setTitle("Система автоматизации работы аэропорта");
        setSize(1250, 750);
        setMinimumSize(new Dimension(950, 600));
        setLocationRelativeTo(null);
        setDefaultCloseOperation(EXIT_ON_CLOSE);

        sidebar.setBackground(menuColor);
        sidebar.setLayout(new GridLayout(0, 1, 0, 5));
        sidebar.setPreferredSize(new Dimension(220, 0));
        JLabel title = new JLabel("<html><center>АЭРОПОРТ<br>MANAGEMENT</center></html>", SwingConstants.CENTER);
        title.setForeground(Color.WHITE);
        title.setFont(new Font("Arial", Font.BOLD, 19));
        sidebar.add(title);

        buildMenu(user == null ? "GUEST" : user.role(), user);

        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(Color.WHITE);
        header.setBorder(javax.swing.BorderFactory.createEmptyBorder(12, 20, 12, 20));
        JLabel userLabel = new JLabel(user == null ? "Гость"
                : "Пользователь: " + user.username() + " | Роль: " + Labels.role(user.role()));
        userLabel.setFont(new Font("Arial", Font.PLAIN, 14));
        JButton exitButton = new JButton(user == null ? "Войти" : "Выйти");
        exitButton.addActionListener(e -> {
            exitButton.setEnabled(false);
            if (user == null) {
                ClientMain.showLogin(null);
            } else {
                logout();
            }
        });
        header.add(userLabel, BorderLayout.WEST);
        header.add(exitButton, BorderLayout.EAST);

        add(sidebar, BorderLayout.WEST);
        add(header, BorderLayout.NORTH);
        add(contentPanel, BorderLayout.CENTER);
    }

    // Меню по роли (PRD §9). Остальные пункты добавляют следующие задачи через addMenuButton, ветвясь по role.
    // Пассажир и гость открываются на поиске рейсов.
    private void buildMenu(String role, LoginResponse user) {
        switch (role) {
            case "PASSENGER" -> {
                addMenuButton("Поиск рейсов", "search", new SearchPanel(user));
                addMenuButton("Мои поездки", "trips", new MyTripsPanel());
                addMenuButton("Табло", "board", new BoardPanel());
            }
            case "GUEST" -> {
                addMenuButton("Табло", "board", new BoardPanel());
                addMenuButton("Поиск рейсов", "search", new SearchPanel(null));
                showCard("search");
            }
            default -> {
                addMenuButton("Табло", "board", new BoardPanel());
                addMenuButton("Поиск рейсов", "search", new SearchPanel(user));
            }
        }
    }

    public void showCard(String card) {
        cardLayout.show(contentPanel, card);
    }

    public void addMenuButton(String text, String card, JPanel panel) {
        contentPanel.add(panel, card);
        JButton button = new JButton(text);
        button.setForeground(Color.WHITE);
        button.setBackground(menuColor);
        button.setFocusPainted(false);
        button.setBorderPainted(false);
        button.setFont(new Font("Arial", Font.PLAIN, 15));
        button.addActionListener(e -> cardLayout.show(contentPanel, card));
        sidebar.add(button);
        if (firstCard) {
            firstCard = false;
            cardLayout.show(contentPanel, card);
        }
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
}
