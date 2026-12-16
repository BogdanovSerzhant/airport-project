package airport.client.ui;

import airport.client.ClientMain;
import airport.client.api.ApiClient;
import airport.client.api.UiAsync;
import airport.common.dto.LoginRequest;
import airport.common.dto.LoginResponse;
import airport.common.dto.RegisterRequest;
import airport.common.dto.RegisterResponse;

import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import java.awt.Color;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;

public class LoginFrame extends JFrame {
    private final JTextField usernameField = new JTextField(18);
    private final JPasswordField passwordField = new JPasswordField(18);
    private final JButton loginButton = new JButton("Войти");

    public LoginFrame(String message) {
        setTitle("Система управления аэропортом");
        setSize(440, message == null ? 380 : 420);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setResizable(false);

        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBackground(new Color(240, 244, 249));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(8, 15, 8, 15);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JLabel title = new JLabel("АВТОРИЗАЦИЯ", SwingConstants.CENTER);
        title.setFont(new Font("Arial", Font.BOLD, 23));
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.gridwidth = 2;
        panel.add(title, gbc);

        if (message != null) {
            JLabel note = new JLabel(message, SwingConstants.CENTER);
            note.setForeground(new Color(180, 40, 40));
            gbc.gridy++;
            panel.add(note, gbc);
        }

        gbc.gridwidth = 1;
        gbc.gridy++;
        panel.add(new JLabel("Логин:"), gbc);
        gbc.gridx = 1;
        panel.add(usernameField, gbc);
        gbc.gridx = 0;
        gbc.gridy++;
        panel.add(new JLabel("Пароль:"), gbc);
        gbc.gridx = 1;
        panel.add(passwordField, gbc);

        JButton registerButton = new JButton("Регистрация");
        JButton guestButton = new JButton("Продолжить без входа");
        JButton boardButton = new JButton("Табло на весь экран");
        boardButton.setEnabled(false); // включится в Task 18

        gbc.gridx = 0;
        gbc.gridwidth = 2;
        gbc.gridy++;
        panel.add(loginButton, gbc);
        gbc.gridy++;
        panel.add(registerButton, gbc);
        gbc.gridy++;
        panel.add(guestButton, gbc);
        gbc.gridy++;
        panel.add(boardButton, gbc);

        loginButton.addActionListener(e -> login());
        passwordField.addActionListener(e -> login());
        registerButton.addActionListener(e -> new RegisterDialog(this).setVisible(true));
        guestButton.addActionListener(e -> ClientMain.openMain(null));

        add(panel);
        getRootPane().setDefaultButton(loginButton);
    }

    private void login() {
        String username = usernameField.getText().trim();
        String password = new String(passwordField.getPassword());
        if (username.isEmpty() || password.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Введите логин и пароль", "Вход", JOptionPane.WARNING_MESSAGE);
            return;
        }
        loginButton.setEnabled(false);
        UiAsync.run(this,
                () -> ApiClient.get().post("/api/auth/login", new LoginRequest(username, password), LoginResponse.class),
                ClientMain::openMain,
                () -> loginButton.setEnabled(true));
    }

    // Форма регистрации пассажира (спецификация 6.16).
    private static class RegisterDialog extends JDialog {
        private final JTextField username = new JTextField(20);
        private final JPasswordField password = new JPasswordField(20);
        private final JTextField firstName = new JTextField(20);
        private final JTextField lastName = new JTextField(20);
        private final JTextField passport = new JTextField(20);
        private final JTextField phone = new JTextField(20);
        private final JTextField email = new JTextField(20);
        private final JButton submit = new JButton("Зарегистрироваться");

        RegisterDialog(JFrame owner) {
            super(owner, "Регистрация пассажира", true);
            JPanel panel = new JPanel(new GridBagLayout());
            panel.setBackground(new Color(240, 244, 249));
            GridBagConstraints gbc = new GridBagConstraints();
            gbc.insets = new Insets(6, 12, 6, 12);
            gbc.fill = GridBagConstraints.HORIZONTAL;
            addRow(panel, gbc, 0, "Логин:", username);
            addRow(panel, gbc, 1, "Пароль (от 8 символов):", password);
            addRow(panel, gbc, 2, "Имя:", firstName);
            addRow(panel, gbc, 3, "Фамилия:", lastName);
            addRow(panel, gbc, 4, "Паспорт:", passport);
            addRow(panel, gbc, 5, "Телефон:", phone);
            addRow(panel, gbc, 6, "Email:", email);
            gbc.gridx = 0;
            gbc.gridy = 7;
            gbc.gridwidth = 2;
            panel.add(submit, gbc);
            submit.addActionListener(e -> register());
            add(panel);
            getRootPane().setDefaultButton(submit);
            pack();
            setLocationRelativeTo(owner);
        }

        private static void addRow(JPanel p, GridBagConstraints gbc, int row, String label, java.awt.Component field) {
            gbc.gridy = row;
            gbc.gridwidth = 1;
            gbc.gridx = 0;
            p.add(new JLabel(label), gbc);
            gbc.gridx = 1;
            p.add(field, gbc);
        }

        private void register() {
            RegisterRequest req = new RegisterRequest(username.getText().trim(), new String(password.getPassword()),
                    firstName.getText().trim(), lastName.getText().trim(), passport.getText().trim(),
                    phone.getText().trim(), email.getText().trim());
            submit.setEnabled(false);
            UiAsync.run(this,
                    () -> ApiClient.get().post("/api/auth/register", req, RegisterResponse.class),
                    resp -> {
                        JOptionPane.showMessageDialog(this, resp.message(), "Регистрация", JOptionPane.INFORMATION_MESSAGE);
                        dispose();
                        ClientMain.openMain(resp.login());
                    },
                    () -> submit.setEnabled(true));
        }
    }
}
