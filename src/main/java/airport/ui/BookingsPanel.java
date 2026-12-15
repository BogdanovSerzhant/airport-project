package airport.ui;

import airport.dao.BookingDAO;
import airport.dao.FlightDAO;
import airport.dao.PassengerDAO;
import airport.model.Booking;
import airport.model.Flight;
import airport.model.Passenger;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.LocalDateTime;

// Класс BookingsPanel отвечает за управление бронированиями авиабилетов.
// Он позволяет просматривать существующие бронирования, оформлять новые и отменять их.
public class BookingsPanel extends JPanel {

    // Создаём объект для выполнения операций с бронированиями в базе данных.
    private final BookingDAO bookingDAO = new BookingDAO();

    // Создаём объект для получения информации об авиарейсах.
    private final FlightDAO flightDAO = new FlightDAO();

    // Создаём объект для получения информации о пассажирах.
    private final PassengerDAO passengerDAO = new PassengerDAO();

    // Модель таблицы хранит данные, которые отображаются в графической таблице.
    private DefaultTableModel model;

    // Таблица для отображения списка оформленных бронирований.
    private JTable table;

    // Конструктор панели управления бронированиями.
    // Здесь создаются все элементы интерфейса и настраивается их взаимодействие.
    public BookingsPanel() {

        // Устанавливаем компоновщик BorderLayout для размещения элементов по областям панели.
        setLayout(new BorderLayout(10, 10));

        // Добавляем внутренние отступы, чтобы элементы интерфейса не располагались вплотную к краям.
        setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));

        // Создаём заголовок панели.
        JLabel title = new JLabel("Управление бронированиями");

        // Устанавливаем размер и жирное начертание шрифта заголовка.
        title.setFont(new Font("Arial", Font.BOLD, 23));

        // Размещаем заголовок в верхней части панели.
        add(title, BorderLayout.NORTH);

        // Создаём модель таблицы и задаём названия её столбцов.
        // Последний параметр 0 означает, что изначально таблица не содержит строк.
        model = new DefaultTableModel(
                new String[]{
                        "ID брони",
                        "ID пассажира",
                        "ID рейса",
                        "Место",
                        "Дата бронирования",
                        "Статус"
                }, 0
        ) {

            // Запрещаем редактирование ячеек таблицы непосредственно через интерфейс.
            // Изменение бронирований выполняется с помощью специальных кнопок.
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        // Создаём графическую таблицу на основе подготовленной модели данных.
        table = new JTable(model);

        // Устанавливаем высоту строк таблицы для более удобного отображения информации.
        table.setRowHeight(28);

        // Включаем возможность сортировки строк таблицы по значениям столбцов.
        table.setAutoCreateRowSorter(true);

        // Размещаем таблицу внутри JScrollPane.
        // Это позволяет прокручивать список, если количество бронирований большое.
        add(new JScrollPane(table), BorderLayout.CENTER);

        // Создаём кнопку для оформления нового бронирования.
        JButton addButton = new JButton("Забронировать билет");

        // Создаём кнопку для отмены выбранного бронирования.
        JButton cancelButton = new JButton("Отменить бронирование");

        // Создаём кнопку для повторной загрузки данных из базы данных.
        JButton refreshButton = new JButton("Обновить");

        // Создаём отдельную панель для размещения управляющих кнопок.
        JPanel buttons = new JPanel();

        // Добавляем кнопки на созданную панель.
        buttons.add(addButton);
        buttons.add(cancelButton);
        buttons.add(refreshButton);

        // Размещаем панель с кнопками в нижней части основного окна.
        add(buttons, BorderLayout.SOUTH);

        // Назначаем обработчики нажатий для каждой кнопки.
        // При нажатии вызывается соответствующий метод класса.
        addButton.addActionListener(e -> addBooking());
        cancelButton.addActionListener(e -> cancelBooking());
        refreshButton.addActionListener(e -> refresh());

        // При открытии панели автоматически загружаем существующие бронирования.
        refresh();
    }

    // Обновляет содержимое таблицы, загружая актуальные данные из базы данных.
    private void refresh() {

        // Удаляем все строки из модели таблицы, чтобы не создавать повторяющиеся записи.
        model.setRowCount(0);

        // Получаем список всех бронирований из базы данных и перебираем его.
        for (Booking b : bookingDAO.getAll()) {

            // Добавляем в таблицу новую строку с данными текущего бронирования.
            model.addRow(new Object[]{
                    b.getId(),
                    b.getPassengerId(),
                    b.getFlightId(),
                    b.getSeatNumber(),
                    b.getBookingDate(),
                    b.getStatus()
            });
        }
    }

    // Оформляет новое бронирование авиабилета.
    // Метод проверяет введённые данные, существование пассажира и рейса,
    // а также наличие свободных мест перед сохранением бронирования.
    private void addBooking() {

        // Создаём текстовые поля для ввода идентификатора пассажира, рейса и номера места.
        JTextField passengerId = new JTextField();
        JTextField flightId = new JTextField();
        JTextField seatNumber = new JTextField();

        // Создаём панель с сеточным расположением элементов.
        // Используется три строки и два столбца с небольшими промежутками.
        JPanel panel = new JPanel(new GridLayout(3, 2, 5, 5));

        // Добавляем подписи и соответствующие поля для ввода данных.
        panel.add(new JLabel("ID пассажира:"));
        panel.add(passengerId);

        panel.add(new JLabel("ID авиарейса:"));
        panel.add(flightId);

        panel.add(new JLabel("Номер места:"));
        panel.add(seatNumber);

        // Показываем диалоговое окно для ввода данных нового бронирования.
        // Пользователь может подтвердить ввод или отменить операцию.
        int result = JOptionPane.showConfirmDialog(
                this,
                panel,
                "Новое бронирование",
                JOptionPane.OK_CANCEL_OPTION
        );

        // Если пользователь нажал кнопку отмены или закрыл окно, прекращаем выполнение метода.
        if (result != JOptionPane.OK_OPTION) {
            return;
        }

        try {

            // Получаем введённые идентификаторы, удаляем лишние пробелы
            // и преобразуем текстовые значения в целые числа.
            int pId = Integer.parseInt(passengerId.getText().trim());
            int fId = Integer.parseInt(flightId.getText().trim());

            // Получаем номер выбранного места и удаляем лишние пробелы по краям.
            String seat = seatNumber.getText().trim();

            // Проверяем, что номер места не оставлен пустым.
            // Если поле пустое, создаём исключение для обработки некорректного ввода.
            if (seat.isBlank()) {
                throw new IllegalArgumentException();
            }

            // Объявляем переменную для найденного пассажира.
            // Пока что она содержит null, поскольку поиск ещё не выполнен.
            Passenger passenger = null;

            // Получаем список пассажиров из базы данных и начинаем поиск по идентификатору.
            for (Passenger p : passengerDAO.getAll()) {

                // Сравниваем идентификатор каждого пассажира с введённым значением.
                if (p.getId() == pId) {

                    // Если пассажир найден, сохраняем его объект.
                    passenger = p;

                    // Прекращаем перебор, поскольку нужная запись уже найдена.
                    break;
                }
            }

            // Ищем авиарейс в базе данных по введённому идентификатору.
            Flight flight = flightDAO.findById(fId);

            // Проверяем, удалось ли найти одновременно пассажира и авиарейс.
            if (passenger == null || flight == null) {

                // Если хотя бы одна запись отсутствует, показываем сообщение об ошибке.
                JOptionPane.showMessageDialog(
                        this,
                        "Пассажир или авиарейс не найдены!"
                );

                // Прекращаем оформление бронирования.
                return;
            }

            // Проверяем статус рейса.
            // Бронирование разрешено только для рейсов со статусом «Запланирован».
            if (!"Запланирован".equals(flight.getStatus())) {

                // Выводим предупреждение, если рейс не подходит для оформления бронирования.
                JOptionPane.showMessageDialog(
                        this,
                        "Бронирование возможно только на запланированный рейс."
                );

                // Прекращаем выполнение метода.
                return;
            }

            // Получаем список занятых мест на выбранном рейсе.
            // Сравниваем количество занятых мест с общей вместимостью самолёта.
            if (bookingDAO.getBookedSeats(fId).size()
                    >= flight.getTotalSeats()) {

                // Если все места заняты, сообщаем пользователю об отсутствии свободных мест.
                JOptionPane.showMessageDialog(
                        this,
                        "На этом рейсе нет свободных мест!"
                );

                // Не допускаем оформления нового бронирования.
                return;
            }

            // Создаём объект нового бронирования с введёнными данными.
            // Идентификатор 0 используется до присвоения настоящего идентификатора базой данных.
            Booking booking = new Booking(
                    0,
                    pId,
                    fId,
                    seat,
                    LocalDateTime.now().toString(),
                    "Подтверждено"
            );

            // Передаём созданное бронирование в BookingDAO для сохранения в базе данных.
            if (bookingDAO.add(booking)) {

                // Если запись успешно добавлена, сообщаем пользователю о результате.
                JOptionPane.showMessageDialog(
                        this,
                        "Билет успешно забронирован!"
                );

                // Обновляем таблицу, чтобы в ней сразу отобразилось новое бронирование.
                refresh();

            } else {

                // Если сохранить запись не удалось, показываем сообщение об ошибке.
                // Одной из возможных причин может быть уже занятое место.
                JOptionPane.showMessageDialog(
                        this,
                        "Ошибка бронирования. Возможно, это место уже занято."
                );
            }

        } catch (NumberFormatException e) {

            // Обрабатываем ситуацию, когда вместо числового идентификатора
            // пользователь ввёл текст или оставил поле пустым.
            JOptionPane.showMessageDialog(
                    this,
                    "ID пассажира и ID рейса должны быть числами!"
            );

        } catch (Exception e) {

            // Обрабатываем остальные ошибки, которые могут возникнуть
            // во время проверки данных или оформления бронирования.
            JOptionPane.showMessageDialog(
                    this,
                    "Проверьте правильность введённых данных!"
            );
        }
    }

    // Отменяет ранее оформленное бронирование.
    // Для выполнения операции пользователь должен предварительно выбрать запись в таблице.
    private void cancelBooking() {

        // Получаем номер выбранной строки в графической таблице.
        int row = table.getSelectedRow();

        // Проверяем, выбрал ли пользователь какое-либо бронирование.
        if (row < 0) {

            // Если строка не выбрана, выводим предупреждение.
            JOptionPane.showMessageDialog(
                    this,
                    "Выберите бронирование!"
            );

            // Прекращаем выполнение метода, поскольку отменять нечего.
            return;
        }

        // Преобразуем номер строки из отображаемого порядка в исходный порядок модели.
        // Это необходимо, поскольку пользователь может предварительно отсортировать таблицу.
        int modelRow = table.convertRowIndexToModel(row);

        // Получаем идентификатор бронирования из первого столбца выбранной строки.
        int id = (int) model.getValueAt(modelRow, 0);

        // Показываем диалоговое окно с просьбой подтвердить отмену бронирования.
        int answer = JOptionPane.showConfirmDialog(
                this,
                "Отменить выбранное бронирование?",
                "Подтверждение",
                JOptionPane.YES_NO_OPTION
        );

        // Выполняем отмену только в том случае, если пользователь подтвердил действие.
        if (answer == JOptionPane.YES_OPTION) {

            // Передаём идентификатор выбранного бронирования в BookingDAO.
            if (bookingDAO.cancel(id)) {

                // Если отмена прошла успешно, сообщаем об этом пользователю.
                JOptionPane.showMessageDialog(
                        this,
                        "Бронирование отменено!"
                );

                // Повторно загружаем данные, чтобы обновить статус записи в таблице.
                refresh();

            } else {

                // Если отменить бронирование не удалось, выводим сообщение об ошибке.
                JOptionPane.showMessageDialog(
                        this,
                        "Не удалось отменить бронирование."
                );
            }
        }
    }
}
