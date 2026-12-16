package airport.client.ui;

import airport.client.api.ApiClient;
import airport.client.api.UiAsync;
import airport.common.dto.LoginRequest;
import airport.common.dto.LoginResponse;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import java.awt.Color;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.function.Consumer;

// Форма «логин / пароль / Войти», общая для окна входа и диалога входа при бронировании.
public class LoginForm extends JPanel {
    private final JTextField usernameField = new JTextField(18);
    private final JPasswordField passwordField = new JPasswordField(18);
    private final JButton loginButton = new JButton("Войти");

    public LoginForm(Consumer<LoginResponse> onSuccess) {
        super(new GridBagLayout());
        setBackground(new Color(240, 244, 249));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(8, 15, 8, 15);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.gridx = 0;
        gbc.gridy = 0;
        add(new JLabel("Логин:"), gbc);
        gbc.gridx = 1;
        add(usernameField, gbc);
        gbc.gridx = 0;
        gbc.gridy = 1;
        add(new JLabel("Пароль:"), gbc);
        gbc.gridx = 1;
        add(passwordField, gbc);
        gbc.gridx = 0;
        gbc.gridy = 2;
        gbc.gridwidth = 2;
        add(loginButton, gbc);

        loginButton.addActionListener(e -> login(onSuccess));
        passwordField.addActionListener(e -> login(onSuccess));
    }

    public JButton getLoginButton() {
        return loginButton;
    }

    private void login(Consumer<LoginResponse> onSuccess) {
        String username = usernameField.getText().trim();
        String password = new String(passwordField.getPassword());
        if (username.isEmpty() || password.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Введите логин и пароль", "Вход", JOptionPane.WARNING_MESSAGE);
            return;
        }
        loginButton.setEnabled(false);
        UiAsync.run(this,
                () -> ApiClient.get().post("/api/auth/login", new LoginRequest(username, password), LoginResponse.class),
                onSuccess,
                () -> loginButton.setEnabled(true));
    }
}
