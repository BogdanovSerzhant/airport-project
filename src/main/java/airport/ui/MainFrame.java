package airport.ui;

// Импортируем модель User, чтобы получить информацию о вошедшем пользователе.
import airport.model.User;

import javax.swing.*;
import java.awt.*;

public class MainFrame extends JFrame {

    // Создаём менеджер CardLayout для переключения между разделами приложения.
    // Он позволяет показывать одну панель и скрывать остальные без открытия новых окон.
    private final CardLayout cardLayout =
            new CardLayout();

    // Создаём основную панель, в которой будут размещаться все разделы приложения.
    private final JPanel contentPanel =
            new JPanel(cardLayout);

    // Задаём общий тёмно-синий цвет бокового меню.
    private final Color menuColor =
            new Color(25, 45, 70);

    // Конструктор главного окна принимает объект пользователя,
    // который успешно прошёл авторизацию.
    public MainFrame(User user) {

        // Устанавливаем заголовок главного окна приложения.
        setTitle("Система автоматизации работы аэропорта");

        // Задаём начальные размеры главного окна.
        setSize(1250, 750);

        // Устанавливаем минимально допустимые размеры окна.
        setMinimumSize(new Dimension(950, 600));

        // Размещаем главное окно по центру экрана.
        setLocationRelativeTo(null);

        // Завершаем работу приложения при закрытии главного окна.
        setDefaultCloseOperation(EXIT_ON_CLOSE);

        // Создаём боковую панель, которая будет содержать меню навигации.
        JPanel sidebar = new JPanel();

        // Устанавливаем для бокового меню тёмно-синий цвет фона.
        sidebar.setBackground(menuColor);

        // Располагаем элементы меню вертикально, оставляя между ними промежутки.
        // Значение 0 означает автоматическое количество строк,
        // а 1 — один столбец.
        sidebar.setLayout(new GridLayout(0, 1, 0, 5));

        // Устанавливаем ширину боковой панели 220 пикселей.
        sidebar.setPreferredSize(new Dimension(220, 0));

        // Создаём заголовок бокового меню.
        // HTML-разметка позволяет расположить текст в две строки по центру.
        JLabel title = new JLabel(
                "<html><center>АЭРОПОРТ<br>MANAGEMENT</center></html>",
                SwingConstants.CENTER
        );

        // Устанавливаем белый цвет текста заголовка.
        title.setForeground(Color.WHITE);

        // Задаём полужирный шрифт Arial размером 19.
        title.setFont(new Font("Arial", Font.BOLD, 19));

        // Добавляем заголовок в боковое меню.
        sidebar.add(title);

        // Добавляем кнопку перехода на главную панель статистики.
        // Строка dashboard используется как уникальное имя соответствующей панели.
        addMenuButton(sidebar, "Главная", "dashboard");

        // Добавляем кнопку перехода к управлению авиарейсами.
        addMenuButton(sidebar, "Авиарейсы", "flights");

        // Добавляем кнопку перехода к расписанию рейсов.
        addMenuButton(sidebar, "Расписание", "schedule");

        // Добавляем кнопку перехода к управлению пассажирами.
        addMenuButton(sidebar, "Пассажиры", "passengers");

        // Добавляем кнопку перехода к управлению бронированиями.
        addMenuButton(sidebar, "Бронирования", "bookings");

        // Создаём панель главной страницы и добавляем её в основную панель.
        // Имя dashboard позволяет обращаться к ней при переключении разделов.
        contentPanel.add(
                new DashboardPanel(),
                "dashboard"
        );

        // Создаём панель управления авиарейсами и добавляем её в основную панель.
        contentPanel.add(
                new FlightsPanel(),
                "flights"
        );

        // Создаём панель расписания и добавляем её в основную панель.
        contentPanel.add(
                new SchedulePanel(),
                "schedule"
        );

        // Создаём панель управления пассажирами и добавляем её в основную панель.
        contentPanel.add(
                new PassengersPanel(),
                "passengers"
        );

        // Создаём панель управления бронированиями и добавляем её в основную панель.
        contentPanel.add(
                new BookingsPanel(),
                "bookings"
        );

        // Создаём верхнюю панель, в которой будет отображаться название системы,
        // информация о пользователе и кнопка выхода.
        JPanel header = new JPanel(new BorderLayout());

        // Устанавливаем белый цвет фона верхней панели.
        header.setBackground(Color.WHITE);

        // Добавляем внутренние отступы для более аккуратного расположения элементов.
        header.setBorder(
                BorderFactory.createEmptyBorder(12, 20, 12, 20)
        );

        // Создаём текстовую метку с логином и ролью текущего пользователя.
        // Данные берутся из объекта User, переданного в конструктор.
        JLabel userLabel = new JLabel(
                "Пользователь: " + user.getUsername()
                        + " | Роль: " + user.getRole()
        );

        // Устанавливаем обычный шрифт Arial размером 14.
        userLabel.setFont(new Font("Arial", Font.PLAIN, 14));

        // Создаём кнопку для завершения текущего сеанса работы.
        JButton logoutButton = new JButton("Выйти");

        // Назначаем обработчик нажатия на кнопку выхода.
        logoutButton.addActionListener(e -> {

            // Закрываем текущее главное окно приложения.
            dispose();

            // Создаём новое окно авторизации и отображаем его пользователю.
            new LoginFrame().setVisible(true);
        });

        // Создаём заголовок верхней панели и размещаем его слева.
        header.add(
                new JLabel("  СИСТЕМА УПРАВЛЕНИЯ АЭРОПОРТОМ"),
                BorderLayout.WEST
        );

        // Создаём отдельную панель для информации о пользователе и кнопки выхода.
        // FlowLayout.RIGHT выравнивает расположенные элементы по правому краю.
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT));

        // Устанавливаем белый цвет фона панели.
        right.setBackground(Color.WHITE);

        // Добавляем информацию о текущем пользователе.
        right.add(userLabel);

        // Добавляем кнопку выхода из системы.
        right.add(logoutButton);

        // Размещаем панель пользователя в правой части верхней панели.
        header.add(right, BorderLayout.EAST);

        // Размещаем боковое меню в левой части главного окна.
        add(sidebar, BorderLayout.WEST);

        // Размещаем основную панель с разделами в центральной части окна.
        add(contentPanel, BorderLayout.CENTER);

        // Размещаем верхнюю панель с информацией о системе и пользователе.
        add(header, BorderLayout.NORTH);

        // При первом открытии главного окна показываем главную панель статистики.
        cardLayout.show(contentPanel, "dashboard");
    }

    // Вспомогательный метод создаёт кнопку бокового меню
    // и связывает её с соответствующим разделом приложения.
    private void addMenuButton(
            JPanel sidebar,
            String text,
            String cardName) {

        // Создаём кнопку с названием раздела, которое будет видно пользователю.
        JButton button = new JButton(text);

        // Устанавливаем белый цвет текста кнопки.
        button.setForeground(Color.WHITE);

        // Устанавливаем для кнопки общий цвет бокового меню.
        button.setBackground(menuColor);

        // Отключаем стандартную рамку выделения при получении фокуса.
        button.setFocusPainted(false);

        // Отключаем отображение стандартной рамки кнопки.
        button.setBorderPainted(false);

        // Устанавливаем обычный шрифт Arial размером 15.
        button.setFont(new Font("Arial", Font.PLAIN, 15));

        // Назначаем обработчик нажатия на кнопку.
        // При нажатии CardLayout показывает панель с переданным именем.
        button.addActionListener(
                e -> cardLayout.show(contentPanel, cardName)
        );

        // Добавляем готовую кнопку в боковую панель.
        sidebar.add(button);
    }
}
