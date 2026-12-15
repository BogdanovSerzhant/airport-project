
package airport.ui;

import airport.dao.FlightDAO;
import airport.model.Flight;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;

public class SchedulePanel extends JPanel {

    // Создаём объект DAO для получения информации о рейсах из базы данных.
    private final FlightDAO flightDAO = new FlightDAO();

    // Модель определяет данные и столбцы, отображаемые в таблице расписания.
    private DefaultTableModel model;

    // Таблица предназначена для отображения расписания авиарейсов.
    private JTable table;

    // Конструктор панели расписания авиарейсов.
    public SchedulePanel() {

        // Устанавливаем компоновку BorderLayout:
        // заголовок будет сверху, таблица по центру, кнопки снизу.
        setLayout(new BorderLayout(10, 10));

        // Добавляем внутренние отступы для более аккуратного расположения элементов.
        setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));

        // Создаём заголовок раздела расписания.
        JLabel title = new JLabel("Расписание авиарейсов");

        // Устанавливаем для заголовка увеличенный полужирный шрифт.
        title.setFont(new Font("Arial", Font.BOLD, 23));

        // Размещаем заголовок в верхней части панели.
        add(title, BorderLayout.NORTH);

        // Создаём модель таблицы и задаём названия её столбцов.
        model = new DefaultTableModel(
                new String[]{
                        "Номер рейса",
                        "Авиакомпания",
                        "Направление",
                        "Время вылета",
                        "Время прилёта",
                        "Статус",
                        "Выход"
                }, 0
        ) {
            // Запрещаем пользователю изменять данные непосредственно в таблице.
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        // Создаём таблицу на основе подготовленной модели данных.
        table = new JTable(model);

        // Устанавливаем высоту строк для удобства чтения информации.
        table.setRowHeight(28);

        // Включаем сортировку расписания по значениям столбцов.
        table.setAutoCreateRowSorter(true);

        // Размещаем таблицу в области с полосами прокрутки.
        add(new JScrollPane(table), BorderLayout.CENTER);

        // Создаём три кнопки для переключения режима отображения расписания.
        JButton departures = new JButton("Вылеты");
        JButton arrivals = new JButton("Прилёты");
        JButton all = new JButton("Все рейсы");

        // Создаём панель для размещения кнопок управления расписанием.
        JPanel buttons = new JPanel();

        // Добавляем кнопки на панель.
        buttons.add(departures);
        buttons.add(arrivals);
        buttons.add(all);

        // Размещаем панель управления в нижней части окна.
        add(buttons, BorderLayout.SOUTH);

        // При нажатии кнопки «Вылеты» вызываем обновление расписания
        // с параметром departure, обозначающим режим отображения вылетов.
        departures.addActionListener(
                e -> refresh("departure")
        );

        // При нажатии кнопки «Прилёты» вызываем обновление расписания
        // с параметром arrival, обозначающим режим отображения прилётов.
        arrivals.addActionListener(
                e -> refresh("arrival")
        );

        // При нажатии кнопки «Все рейсы» загружаем общий список рейсов.
        all.addActionListener(
                e -> refresh("all")
        );

        // При открытии панели сразу загружаем все доступные рейсы.
        refresh("all");
    }

    // Метод обновляет содержимое таблицы в зависимости от выбранного режима.
    // Параметр type определяет, какой режим отображения выбран пользователем.
    private void refresh(String type) {

        // Удаляем все строки из таблицы перед повторной загрузкой данных.
        model.setRowCount(0);

        // Получаем список всех рейсов из базы данных через FlightDAO.
        for (Flight f : flightDAO.getAll()) {

            // Переменная хранит текстовое обозначение выбранного режима.
            String direction;

            // Если выбран режим departure, указываем, что отображаются вылеты.
            if ("departure".equals(type)) {
                direction = "Вылет";

                // Если выбран режим arrival, указываем, что отображаются прилёты.
            } else if ("arrival".equals(type)) {
                direction = "Прилёт";

                // Для любого другого значения указываем общий режим расписания.
            } else {
                direction = "Вылет / прилёт";
            }

            // Добавляем информацию о текущем рейсе в таблицу.
            model.addRow(new Object[]{
                    // Отображаем номер авиарейса.
                    f.getFlightNumber(),

                    // Отображаем название авиакомпании.
                    f.getAirline(),

                    // Формируем направление из города вылета и города прилёта.
                    f.getDepartureCity() + " → " + f.getArrivalCity(),

                    // Отображаем запланированное время вылета.
                    f.getDepartureTime(),

                    // Отображаем запланированное время прилёта.
                    f.getArrivalTime(),

                    // Отображаем текущий статус рейса.
                    f.getStatus(),

                    // Отображаем номер выхода на посадку.
                    f.getGate()
            });
        }
    }
}
