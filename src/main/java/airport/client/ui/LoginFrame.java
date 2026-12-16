package airport.client.ui;

import airport.client.ClientMain;
import airport.client.api.ApiClient;
import airport.client.api.UiAsync;
import airport.client.ui.theme.Buttons;
import airport.client.ui.theme.Card;
import airport.client.ui.theme.Forms;
import airport.client.ui.theme.Icons;
import airport.client.ui.theme.Theme;
import airport.common.dto.RegisterRequest;
import airport.common.dto.RegisterResponse;
import net.miginfocom.swing.MigLayout;

import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;

// Экран входа: по центру карточка шириной 400 (MigLayout масштабирует размеры вместе с FlatLaf).
public class LoginFrame extends JFrame {
    private final LoginForm form = new LoginForm(ClientMain::openMain);

    public LoginFrame(String message) {
        setTitle("Система управления аэропортом");
        setDefaultCloseOperation(EXIT_ON_CLOSE);

        JPanel root = new JPanel(new MigLayout("fill, insets 32", "[center]", "[center]"));
        root.setBackground(Theme.CANVAS);
        JPanel body = new JPanel(new MigLayout("fillx, insets 8 8 0 8, wrap 1, gap 0 4", "[grow,fill]"));
        body.setOpaque(false);

        JLabel brand = new JLabel("Аэропорт Минск", Icons.get("plane", 16, Theme.TEXT_MUTED), JLabel.LEFT);
        brand.setFont(Theme.smallFont());
        brand.setForeground(Theme.TEXT_MUTED);
        body.add(brand, "gapbottom 8");
        JLabel title = new JLabel("Вход в систему");
        title.setFont(Theme.pageTitleFont());
        body.add(title);
        JLabel subtitle = new JLabel("Введите логин и пароль, чтобы продолжить");
        subtitle.setFont(Theme.smallFont());
        subtitle.setForeground(Theme.TEXT_MUTED);
        body.add(subtitle);
        if (message != null) {
            JLabel note = new JLabel(message);
            note.setForeground(Theme.BAD[0]);
            body.add(note, "gaptop 8");
        }
        body.add(form, "gaptop 16");

        JButton registerButton = Buttons.link("Регистрация");
        JButton guestButton = Buttons.link("Продолжить без входа");
        JButton boardButton = Buttons.link("Табло на весь экран");
        boardButton.setEnabled(false); // включится в Task 18
        JPanel links = new JPanel(new MigLayout("insets 0, fillx, gap 0 0", "[]push[]", "[][]"));
        links.setOpaque(false);
        links.add(registerButton);
        links.add(guestButton, "wrap");
        links.add(boardButton, "span 2, center");
        body.add(links, "gaptop 12");

        Card card = new Card();
        card.setContent(body);
        root.add(card, "w 400!");

        registerButton.addActionListener(e -> new RegisterDialog(this).setVisible(true));
        guestButton.addActionListener(e -> ClientMain.openMain(null));

        add(root);
        getRootPane().setDefaultButton(form.getLoginButton());
        pack();
        setMinimumSize(getSize());
        setLocationRelativeTo(null);
    }

    // Форма регистрации пассажира (спецификация 6.16).
    private static class RegisterDialog extends JDialog {
        private final JTextField username = Forms.placeholder(new JTextField(20), "Например, ivanov");
        private final JPasswordField password = Forms.placeholder(new JPasswordField(20), "Не короче 8 символов");
        private final JTextField firstName = new JTextField(20);
        private final JTextField lastName = new JTextField(20);
        private final JTextField passport = Forms.placeholder(new JTextField(20), "Номер паспорта");
        private final JTextField phone = Forms.placeholder(new JTextField(20), "Необязательно");
        private final JTextField email = Forms.placeholder(new JTextField(20), "Необязательно");
        private final JButton submit = Buttons.primary("Зарегистрироваться");

        RegisterDialog(JFrame owner) {
            super(owner, "Регистрация пассажира", true);
            JPanel root = new JPanel(new MigLayout("fill, insets 20", "[grow,fill]", "[grow,fill]"));
            root.setBackground(Theme.CANVAS);
            JPanel fields = Forms.panel();
            Forms.row(fields, "Логин", username);
            Forms.row(fields, "Пароль", password);
            Forms.row(fields, "Имя", firstName);
            Forms.row(fields, "Фамилия", lastName);
            Forms.row(fields, "Паспорт", passport);
            Forms.row(fields, "Телефон", phone);
            Forms.row(fields, "Email", email);
            fields.add(submit, "skip 1, right, gaptop 8");
            Card card = new Card("Данные пассажира");
            card.setContent(fields);
            root.add(card);
            submit.addActionListener(e -> register());
            add(root);
            getRootPane().setDefaultButton(submit);
            pack();
            setMinimumSize(getSize());
            setLocationRelativeTo(owner);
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
