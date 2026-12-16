package airport.client.ui;

import airport.client.api.ApiClient;
import airport.client.api.UiAsync;
import airport.client.ui.theme.Buttons;
import airport.client.ui.theme.Forms;
import airport.common.dto.LoginRequest;
import airport.common.dto.LoginResponse;
import net.miginfocom.swing.MigLayout;

import javax.swing.JButton;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import java.util.function.Consumer;

// Форма «логин / пароль / Войти», общая для окна входа и диалога входа при бронировании.
public class LoginForm extends JPanel {
    private final JTextField usernameField = Forms.placeholder(new JTextField(18), "Ваш логин");
    private final JPasswordField passwordField = Forms.placeholder(new JPasswordField(18), "Пароль");
    private final JButton loginButton = Buttons.primary("Войти");

    public LoginForm(Consumer<LoginResponse> onSuccess) {
        super(new MigLayout("fillx, insets 0, gap 12 8", "[right][grow,fill]"));
        setOpaque(false);
        Forms.row(this, "Логин", usernameField);
        Forms.row(this, "Пароль", passwordField);
        add(loginButton, "span 2, growx, gaptop 8");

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
