package airport.ui;

import airport.dao.FlightDAO;
import airport.dao.PassengerDAO;
import airport.dao.BookingDAO;

import javax.swing.*;
import java.awt.*;

public class DashboardPanel extends JPanel {

    // Объекты для получения количества рейсов, пассажиров и бронирований.
    private final FlightDAO flightDAO = new FlightDAO();
    private final PassengerDAO passengerDAO = new PassengerDAO();
    private final BookingDAO bookingDAO = new BookingDAO();

    // Конструктор главной панели со статистикой аэропорта.
    public DashboardPanel() {

        // Устанавливаем расположение элементов панели.
        setLayout(new BorderLayout(20, 20));

        // Устанавливаем светлый фон главной панели.
        setBackground(new Color(245, 247, 250));

        // Добавляем внутренние отступы.
        setBorder(BorderFactory.createEmptyBorder(25, 25, 25, 25));

        // Создаём заголовок главной панели.
        JLabel title = new JLabel("Панель управления");

        // Настраиваем внешний вид заголовка.
        title.setFont(new Font("Arial", Font.BOLD, 26));

        // Размещаем заголовок в верхней части панели.
        add(title, BorderLayout.NORTH);

        // Создаём панель для размещения трёх карточек статистики.
        // ВАЖНО: здесь объявляется переменная statistics,
        // которая затем используется для добавления карточек.
        JPanel statistics = new JPanel(new GridLayout(1, 3, 20, 20));

        // Делаем фон панели статистики таким же, как у главной панели.
        statistics.setBackground(new Color(245, 247, 250));

        // Создаём карточку с общим количеством авиарейсов.
        statistics.add(createCard(
                "Всего рейсов",
                flightDAO.count()
        ));

        // Создаём карточку с общим количеством зарегистрированных пассажиров.
        statistics.add(createCard(
                "Пассажиры",
                passengerDAO.count()
        ));

        // Создаём карточку с общим количеством бронирований.
        statistics.add(createCard(
                "Бронирования",
                bookingDAO.count()
        ));

        // Размещаем панель с карточками в центральной части окна.
        add(statistics, BorderLayout.CENTER);

        // Создаём информационную подпись в нижней части панели.
        JLabel info = new JLabel(
                "Система автоматизации работы аэропорта"
        );

        // Настраиваем шрифт и цвет информационной подписи.
        info.setFont(new Font("Arial", Font.PLAIN, 14));
        info.setForeground(Color.GRAY);

        // Размещаем подпись в нижней части панели.
        add(info, BorderLayout.SOUTH);
    }

    // Метод создаёт отдельную карточку с названием показателя и его значением.
    private JPanel createCard(String name, int count) {

        // Создаём панель карточки с вертикальным расположением элементов.
        JPanel card = new JPanel(new BorderLayout(10, 10));

        // Устанавливаем белый фон карточки.
        card.setBackground(Color.WHITE);

        // Добавляем рамку и внутренние отступы.
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(220, 220, 220)),
                BorderFactory.createEmptyBorder(25, 20, 25, 20)
        ));

        // Создаём заголовок карточки с названием показателя.
        JLabel nameLabel = new JLabel(name, SwingConstants.CENTER);

        // Настраиваем внешний вид заголовка карточки.
        nameLabel.setFont(new Font("Arial", Font.PLAIN, 17));

        // Создаём надпись для отображения числового значения.
        JLabel countLabel = new JLabel(
                String.valueOf(count),
                SwingConstants.CENTER
        );

        // Устанавливаем увеличенный полужирный шрифт для числа.
        countLabel.setFont(new Font("Arial", Font.BOLD, 32));

        // Размещаем название показателя в верхней части карточки.
        card.add(nameLabel, BorderLayout.NORTH);

        // Размещаем числовое значение в центральной части карточки.
        card.add(countLabel, BorderLayout.CENTER);

        // Возвращаем готовую карточку для добавления на главную панель.
        return card;
    }
}
