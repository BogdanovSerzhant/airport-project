
package airport.ui;

// Импортируем модель User, которая хранит данные авторизованного пользователя.
import airport.model.User;

// Импортируем сервис AuthService, отвечающий за регистрацию и проверку учётных данных.
import airport.service.AuthService;

import javax.swing.*;
import java.awt.*;

public class LoginFrame extends JFrame {

    // Создаём объект сервиса авторизации для проверки логина, пароля и регистрации пользователей.
    private final AuthService authService =
            new AuthService();

    // Текстовое поле для ввода логина пользователя.
    private JTextField usernameField;

    // Специальное текстовое поле для ввода пароля, скрывающее введённые символы.
    private JPasswordField passwordField;

    public LoginFrame() {

        // Устанавливаем заголовок окна авторизации.
        setTitle("Система управления аэропортом");

        // Задаём ширину и высоту окна в пикселях.
        setSize(420, 300);

        // Размещаем окно по центру экрана.
        setLocationRelativeTo(null);

        // Завершаем работу приложения при закрытии окна авторизации.
        setDefaultCloseOperation(EXIT_ON_CLOSE);

        // Запрещаем изменение размеров окна пользователем.
        setResizable(false);

        // Создаём основную панель с расположением элементов по сетке с гибким выравниванием.
        JPanel panel = new JPanel(new GridBagLayout());

        // Устанавливаем светлый цвет фона панели авторизации.
        panel.setBackground(new Color(240, 244, 249));

        // Создаём объект для настройки положения и размеров элементов внутри GridBagLayout.
        GridBagConstraints gbc = new GridBagConstraints();

        // Задаём внешние отступы вокруг каждого элемента интерфейса.
        gbc.insets = new Insets(8, 15, 8, 15);

        // Указываем, что элементы должны растягиваться по горизонтали в пределах своих ячеек.
        gbc.fill = GridBagConstraints.HORIZONTAL;

        // Создаём заголовок окна и выравниваем его текст по центру.
        JLabel title = new JLabel(
                "АВТОРИЗАЦИЯ",
                SwingConstants.CENTER
        );

        // Устанавливаем для заголовка полужирный шрифт Arial размером 23.
        title.setFont(new Font("Arial", Font.BOLD, 23));

        // Указываем первый столбец для размещения заголовка.
        gbc.gridx = 0;

        // Указываем первую строку сетки.
        gbc.gridy = 0;

        // Объединяем две ячейки по горизонтали, чтобы заголовок занимал всю ширину.
        gbc.gridwidth = 2;

        // Добавляем заголовок на основную панель с учётом заданных параметров расположения.
        panel.add(title, gbc);

        // Возвращаем обычную ширину элементов — по одной ячейке на каждый столбец.
        gbc.gridwidth = 1;

        // Переходим к следующей строке сетки.
        gbc.gridy++;

        // Добавляем текстовую подпись для поля ввода логина.
        panel.add(new JLabel("Логин:"), gbc);

        // Создаём текстовое поле для ввода логина шириной 18 символов.
        usernameField = new JTextField(18);

        // Перемещаемся во второй столбец текущей строки.
        gbc.gridx = 1;

        // Добавляем поле ввода логина рядом с соответствующей подписью.
        panel.add(usernameField, gbc);

        // Возвращаемся в первый столбец.
        gbc.gridx = 0;

        // Переходим на следующую строку для размещения поля пароля.
        gbc.gridy++;

        // Добавляем текстовую подпись для поля ввода пароля.
        panel.add(new JLabel("Пароль:"), gbc);

        // Создаём специальное поле для ввода пароля шириной 18 символов.
        passwordField = new JPasswordField(18);

        // Перемещаемся во второй столбец текущей строки.
        gbc.gridx = 1;

        // Добавляем поле ввода пароля рядом с его подписью.
        panel.add(passwordField, gbc);

        // Создаём кнопку для входа в систему.
        JButton loginButton = new JButton("Войти");

        // Создаём кнопку для регистрации нового пользователя.
        JButton registerButton = new JButton("Регистрация");

        // Переходим к следующей строке и возвращаемся в первый столбец.
        gbc.gridx = 0;
        gbc.gridy++;

        // Размещаем кнопку входа в левом столбце.
        panel.add(loginButton, gbc);

        // Перемещаемся во второй столбец той же строки.
        gbc.gridx = 1;

        // Размещаем кнопку регистрации рядом с кнопкой входа.
        panel.add(registerButton, gbc);

        // При нажатии на кнопку входа вызываем метод login().
        loginButton.addActionListener(e -> login());

        // При нажатии на кнопку регистрации вызываем метод register().
        registerButton.addActionListener(
                e -> register()
        );

        // Добавляем подготовленную панель со всеми элементами в окно авторизации.
        add(panel);

        // Позволяем выполнять вход нажатием клавиши Enter в поле пароля.
        passwordField.addActionListener(e -> login());
    }

    // Метод выполняет проверку введённых пользователем логина и пароля.
    private void login() {

        // Получаем логин из текстового поля и удаляем пробелы по краям.
        String username = usernameField.getText().trim();

        // Получаем пароль из специального поля и преобразуем массив символов в строку.
        String password =
                new String(passwordField.getPassword());

        // Передаём введённые данные в AuthService для проверки по базе данных.
        // Если данные верны, сервис возвращает объект пользователя, иначе возвращает null.
        User user = authService.login(username, password);

        // Проверяем результат авторизации.
        if (user != null) {

            // Закрываем окно авторизации после успешного входа.
            dispose();

            // Создаём главное окно приложения в отдельной задаче очереди обработки событий Swing.
            SwingUtilities.invokeLater(() ->
                    new MainFrame(user).setVisible(true)
            );

        } else {

            // Если логин или пароль неверны, выводим сообщение об ошибке.
            JOptionPane.showMessageDialog(
                    this,
                    "Неверный логин или пароль!",
                    "Ошибка авторизации",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }

    // Метод отвечает за регистрацию нового пользователя в системе.
    private void register() {

        // Открываем диалоговое окно, в котором пользователь вводит желаемый логин.
        String username = JOptionPane.showInputDialog(
                this,
                "Введите логин:"
        );

        // Проверяем, не закрыл ли пользователь окно и не оставил ли поле логина пустым.
        if (username == null || username.isBlank()) {

            // Прерываем регистрацию, если логин не был введён.
            return;
        }

        // Создаём отдельное поле для ввода пароля во время регистрации.
        JPasswordField passwordField =
                new JPasswordField();

        // Показываем диалоговое окно с полем пароля и кнопками подтверждения или отмены.
        int result = JOptionPane.showConfirmDialog(
                this,
                passwordField,
                "Введите пароль (минимум 8 символов)",
                JOptionPane.OK_CANCEL_OPTION
        );

        // Если пользователь отменил ввод или закрыл окно, прекращаем регистрацию.
        if (result != JOptionPane.OK_OPTION) {
            return;
        }

        // Получаем введённый пароль из специального поля.
        String password =
                new String(passwordField.getPassword());

        // Передаём логин и пароль в AuthService для выполнения регистрации.
        // Сервис проверяет данные, формирует соль и хеширует пароль перед сохранением.
        boolean success =
                authService.register(username.trim(), password);

        // Показываем результат регистрации в зависимости от возвращённого значения.
        JOptionPane.showMessageDialog(
                this,
                success
                        ? "Регистрация успешно завершена!"
                        : "Не удалось зарегистрировать пользователя."
        );
    }
}
