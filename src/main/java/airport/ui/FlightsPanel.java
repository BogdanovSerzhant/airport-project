
package airport.ui;

// Импортируем класс для выполнения операций с авиарейсами в базе данных.
import airport.dao.FlightDAO;

// Импортируем модель Flight, которая хранит информацию об одном авиарейсе.
import airport.model.Flight;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.List;

public class FlightsPanel extends JPanel {

    // Создаём объект для получения, добавления, изменения и удаления авиарейсов.
    private final FlightDAO flightDAO = new FlightDAO();

    // Таблица для отображения списка авиарейсов.
    private JTable table;

    // Модель таблицы хранит её столбцы и строки с данными о рейсах.
    private DefaultTableModel model;

    // Текстовое поле, в которое пользователь вводит поисковый запрос.
    private JTextField searchField;

    public FlightsPanel() {

        // Устанавливаем расположение элементов панели с промежутками между ними.
        setLayout(new BorderLayout(10, 10));

        // Добавляем внутренние отступы по краям панели.
        setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));

        // Создаём заголовок раздела управления авиарейсами.
        JLabel title = new JLabel("Управление авиарейсами");

        // Устанавливаем для заголовка полужирный шрифт Arial размером 23.
        title.setFont(new Font("Arial", Font.BOLD, 23));

        // Создаём верхнюю панель, в которой будут находиться заголовок и элементы поиска.
        JPanel top = new JPanel(new BorderLayout());

        // Размещаем заголовок в левой части верхней панели.
        top.add(title, BorderLayout.WEST);

        // Создаём текстовое поле для ввода поискового запроса.
        searchField = new JTextField(20);

        // Создаём кнопку для запуска поиска авиарейсов.
        JButton searchButton = new JButton("Поиск");

        // Создаём кнопку для повторной загрузки полного списка рейсов.
        JButton refreshButton = new JButton("Обновить");

        // Создаём отдельную панель для элементов поиска.
        JPanel searchPanel = new JPanel();

        // Добавляем текстовую подпись перед полем поиска.
        searchPanel.add(new JLabel("Поиск:"));

        // Добавляем поле для ввода поискового запроса.
        searchPanel.add(searchField);

        // Добавляем кнопку запуска поиска.
        searchPanel.add(searchButton);

        // Добавляем кнопку обновления списка.
        searchPanel.add(refreshButton);

        // Размещаем панель поиска в правой части верхней панели.
        top.add(searchPanel, BorderLayout.EAST);

        // Добавляем верхнюю панель в основную панель раздела.
        add(top, BorderLayout.NORTH);

        // Создаём модель таблицы и задаём названия всех её столбцов.
        // Последний параметр 0 означает, что изначально таблица не содержит строк.
        model = new DefaultTableModel(
                new String[]{
                        "ID", "Номер", "Авиакомпания",
                        "Откуда", "Куда", "Вылет",
                        "Прилёт", "Статус", "Выход",
                        "Самолёт", "Мест"
                }, 0
        ) {
            // Переопределяем метод, определяющий возможность редактирования ячеек.
            @Override
            public boolean isCellEditable(int row, int column) {

                // Возвращаем false, чтобы пользователь не мог изменять данные прямо в таблице.
                return false;
            }
        };

        // Создаём таблицу на основе подготовленной модели данных.
        table = new JTable(model);

        // Устанавливаем высоту каждой строки таблицы.
        table.setRowHeight(27);

        // Включаем автоматическую сортировку строк по выбранному столбцу.
        table.setAutoCreateRowSorter(true);

        // Помещаем таблицу в область прокрутки, чтобы можно было просматривать все записи.
        add(new JScrollPane(table), BorderLayout.CENTER);

        // Создаём кнопку для добавления нового авиарейса.
        JButton addButton = new JButton("Добавить рейс");

        // Создаём кнопку для изменения выбранного авиарейса.
        JButton editButton = new JButton("Изменить");

        // Создаём кнопку для удаления выбранного авиарейса.
        JButton deleteButton = new JButton("Удалить");

        // Создаём панель для размещения кнопок управления рейсами.
        JPanel buttons = new JPanel();

        // Добавляем на панель кнопку добавления рейса.
        buttons.add(addButton);

        // Добавляем на панель кнопку изменения рейса.
        buttons.add(editButton);

        // Добавляем на панель кнопку удаления рейса.
        buttons.add(deleteButton);

        // Размещаем панель с кнопками в нижней части основного окна раздела.
        add(buttons, BorderLayout.SOUTH);

        // При нажатии на кнопку добавления вызываем метод addFlight().
        addButton.addActionListener(e -> addFlight());

        // При нажатии на кнопку изменения вызываем метод editFlight().
        editButton.addActionListener(e -> editFlight());

        // При нажатии на кнопку удаления вызываем метод deleteFlight().
        deleteButton.addActionListener(e -> deleteFlight());

        // При нажатии на кнопку обновления загружаем полный список рейсов заново.
        refreshButton.addActionListener(e -> refresh());

        // При нажатии на кнопку поиска выполняем поиск по введённому запросу.
        searchButton.addActionListener(e -> search());

        // Позволяем запускать поиск нажатием клавиши Enter в текстовом поле.
        searchField.addActionListener(e -> search());

        // При открытии раздела сразу загружаем все существующие авиарейсы.
        refresh();
    }

    // Метод загружает все авиарейсы из базы данных и отображает их в таблице.
    private void refresh() {

        // Удаляем все строки из модели, чтобы не дублировать уже отображаемые записи.
        model.setRowCount(0);

        // Получаем из базы данных полный список авиарейсов.
        List<Flight> flights = flightDAO.getAll();

        // Перебираем полученный список и добавляем каждый рейс в таблицу.
        for (Flight f : flights) {
            addRow(f);
        }
    }

    // Метод выполняет поиск авиарейсов по тексту, введённому пользователем.
    private void search() {

        // Очищаем таблицу перед отображением результатов нового поиска.
        model.setRowCount(0);

        // Получаем текст из поля поиска и удаляем лишние пробелы по краям.
        // Метод search() класса FlightDAO выполняет поиск по базе данных.
        for (Flight f : flightDAO.search(searchField.getText().trim())) {

            // Добавляем каждый найденный авиарейс в таблицу.
            addRow(f);
        }
    }

    // Вспомогательный метод добавляет информацию об одном рейсе в таблицу.
    private void addRow(Flight f) {

        // Добавляем новую строку и заполняем её данными из объекта Flight.
        model.addRow(new Object[]{
                f.getId(),
                f.getFlightNumber(),
                f.getAirline(),
                f.getDepartureCity(),
                f.getArrivalCity(),
                f.getDepartureTime(),
                f.getArrivalTime(),
                f.getStatus(),
                f.getGate(),
                f.getAircraft(),
                f.getTotalSeats()
        });
    }

    // Метод отвечает за добавление нового авиарейса в систему.
    private void addFlight() {

        // Открываем форму ввода данных и получаем заполненный объект Flight.
        // Значение null означает, что создаётся новый рейс, а не редактируется существующий.
        Flight flight = showFlightDialog(null);

        // Продолжаем выполнение, только если пользователь подтвердил заполнение формы.
        if (flight != null) {

            // Передаём данные нового рейса в DAO для сохранения в базе данных.
            if (flightDAO.add(flight)) {

                // Сообщаем пользователю об успешном добавлении рейса.
                JOptionPane.showMessageDialog(this, "Рейс добавлен!");

                // Обновляем таблицу, чтобы в ней появилась новая запись.
                refresh();
            } else {

                // Если сохранить запись не удалось, показываем сообщение об ошибке.
                // Например, причиной может быть повторяющийся номер рейса.
                JOptionPane.showMessageDialog(
                        this,
                        "Не удалось добавить рейс. Проверьте номер рейса.",
                        "Ошибка",
                        JOptionPane.ERROR_MESSAGE
                );
            }
        }
    }

    // Метод позволяет изменить информацию о выбранном авиарейсе.
    private void editFlight() {

        // Получаем индекс выбранной строки таблицы.
        int row = table.getSelectedRow();

        // Проверяем, выбрал ли пользователь какой-либо авиарейс.
        if (row < 0) {

            // Если строка не выбрана, выводим предупреждение.
            JOptionPane.showMessageDialog(this, "Выберите рейс!");

            // Прерываем выполнение метода, так как изменять нечего.
            return;
        }

        // Преобразуем индекс строки таблицы в индекс строки модели.
        // Это необходимо, потому что пользователь может изменить порядок строк сортировкой.
        int modelRow = table.convertRowIndexToModel(row);

        // Получаем ID выбранного авиарейса из первого столбца модели.
        int id = (int) model.getValueAt(modelRow, 0);

        // По полученному ID загружаем полную информацию о рейсе из базы данных.
        Flight oldFlight = flightDAO.findById(id);

        // Если рейс не найден, прекращаем выполнение метода.
        if (oldFlight == null) return;

        // Открываем форму редактирования, предварительно заполнив её текущими данными рейса.
        Flight updated = showFlightDialog(oldFlight);

        // Проверяем, подтвердил ли пользователь изменения.
        if (updated != null) {

            // Сохраняем исходный ID, чтобы обновить именно выбранную запись.
            updated.setId(id);

            // Передаём изменённые данные в DAO для обновления записи в базе данных.
            if (flightDAO.update(updated)) {

                // Сообщаем пользователю об успешном изменении рейса.
                JOptionPane.showMessageDialog(this, "Рейс изменён!");

                // Повторно загружаем данные, чтобы отобразить изменения в таблице.
                refresh();
            } else {

                // Если обновление не удалось, показываем сообщение об ошибке.
                JOptionPane.showMessageDialog(this, "Ошибка изменения рейса!");
            }
        }
    }

    // Метод выполняет удаление выбранного авиарейса из базы данных.
    private void deleteFlight() {

        // Получаем индекс строки, которую пользователь выбрал в таблице.
        int row = table.getSelectedRow();

        // Проверяем, выбрана ли запись для удаления.
        if (row < 0) {

            // Если пользователь ничего не выбрал, выводим предупреждение.
            JOptionPane.showMessageDialog(this, "Выберите рейс!");

            // Прерываем выполнение метода.
            return;
        }

        // Преобразуем индекс выбранной строки в индекс строки модели.
        // Это позволяет правильно определить запись даже после сортировки таблицы.
        int modelRow = table.convertRowIndexToModel(row);

        // Получаем уникальный идентификатор выбранного авиарейса.
        int id = (int) model.getValueAt(modelRow, 0);

        // Запрашиваем у пользователя подтверждение удаления записи.
        int answer = JOptionPane.showConfirmDialog(
                this,
                "Удалить выбранный рейс?",
                "Подтверждение",
                JOptionPane.YES_NO_OPTION
        );

        // Выполняем удаление только в том случае, если пользователь подтвердил действие.
        if (answer == JOptionPane.YES_OPTION) {

            // Передаём ID рейса в DAO для удаления соответствующей записи.
            if (flightDAO.delete(id)) {

                // Если удаление прошло успешно, обновляем таблицу.
                refresh();
            } else {

                // Если удалить рейс не удалось, показываем возможную причину.
                // Например, с этим рейсом могут быть связаны существующие бронирования.
                JOptionPane.showMessageDialog(
                        this,
                        "Невозможно удалить рейс: возможно, с ним связаны бронирования."
                );
            }
        }
    }

    // Метод создаёт диалоговое окно для добавления нового рейса или редактирования существующего.
    private Flight showFlightDialog(Flight old) {

        // Создаём массив из 12 текстовых полей для ввода характеристик авиарейса.
        JTextField[] fields = new JTextField[12];

        // Задаём названия полей, которые будут отображаться рядом с текстовыми элементами.
        String[] labels = {
                "Номер рейса:",
                "Авиакомпания:",
                "Город отправления:",
                "Город прибытия:",
                "Аэропорт отправления:",
                "Аэропорт прибытия:",
                "Время вылета (yyyy-MM-dd HH:mm):",
                "Время прилёта (yyyy-MM-dd HH:mm):",
                "Статус:",
                "Выход:",
                "Самолёт:",
                "Количество мест:"
        };

        // Создаём массив для хранения начальных значений всех полей формы.
        String[] values = new String[12];

        // Если передан существующий рейс, заполняем форму его текущими данными.
        if (old != null) {

            // Получаем значения из объекта Flight и подготавливаем их для отображения.
            values = new String[]{
                    old.getFlightNumber(),
                    old.getAirline(),
                    old.getDepartureCity(),
                    old.getArrivalCity(),
                    old.getDepartureAirport(),
                    old.getArrivalAirport(),
                    old.getDepartureTime(),
                    old.getArrivalTime(),
                    old.getStatus(),
                    old.getGate(),
                    old.getAircraft(),
                    String.valueOf(old.getTotalSeats())
            };
        } else {

            // Если создаётся новый рейс, устанавливаем пустые значения и значения по умолчанию.
            values = new String[]{
                    "", "", "", "", "", "", "", "",
                    "Запланирован", "", "", "180"
            };
        }

        // Создаём панель формы с 12 строками и двумя столбцами.
        // В первом столбце будут подписи, во втором — поля для ввода данных.
        JPanel panel = new JPanel(new GridLayout(12, 2, 5, 5));

        // Последовательно создаём все текстовые поля и добавляем их на панель.
        for (int i = 0; i < fields.length; i++) {

            // Создаём текстовое поле и устанавливаем в него соответствующее начальное значение.
            fields[i] = new JTextField(values[i]);

            // Добавляем подпись текущего поля.
            panel.add(new JLabel(labels[i]));

            // Добавляем само поле для ввода данных.
            panel.add(fields[i]);
        }

        // Открываем диалоговое окно с подготовленной формой.
        // Заголовок зависит от того, добавляется новый рейс или редактируется существующий.
        int result = JOptionPane.showConfirmDialog(
                this,
                panel,
                old == null ? "Добавление рейса" : "Редактирование рейса",
                JOptionPane.OK_CANCEL_OPTION
        );

        // Если пользователь нажал кнопку отмены или закрыл окно, возвращаем null.
        if (result != JOptionPane.OK_OPTION) {
            return null;
        }

        try {

            // Получаем количество мест и преобразуем введённую строку в целое число.
            int seats = Integer.parseInt(fields[11].getText().trim());

            // Проверяем, что количество мест является положительным числом.
            if (seats <= 0) {
                throw new IllegalArgumentException();
            }

            // Проверяем обязательные поля: номер рейса, авиакомпанию и города отправления и прибытия.
            // Если хотя бы одно из них пустое, считаем введённые данные некорректными.
            if (fields[0].getText().isBlank()
                    || fields[1].getText().isBlank()
                    || fields[2].getText().isBlank()
                    || fields[3].getText().isBlank()) {
                throw new IllegalArgumentException();
            }

            // Преобразуем введённое время вылета в объект LocalDateTime.
            // Замена пробела на букву T приводит строку к формату, который понимает метод parse().
            java.time.LocalDateTime departure =
                    java.time.LocalDateTime.parse(
                            fields[6].getText().trim().replace(" ", "T")
                    );

            // Аналогично преобразуем время прилёта в объект LocalDateTime.
            java.time.LocalDateTime arrival =
                    java.time.LocalDateTime.parse(
                            fields[7].getText().trim().replace(" ", "T")
                    );

            // Проверяем, что время прилёта позже времени вылета.
            if (!arrival.isAfter(departure)) {

                // Если условие не выполняется, сообщаем пользователю об ошибке.
                JOptionPane.showMessageDialog(
                        this, "Прилёт должен быть позже вылета!"
                );

                // Не создаём объект рейса с некорректным временем.
                return null;
            }

            // Если проверки пройдены, создаём новый объект Flight со всеми введёнными данными.
            return new Flight(
                    0,
                    fields[0].getText().trim(),
                    fields[1].getText().trim(),
                    fields[2].getText().trim(),
                    fields[3].getText().trim(),
                    fields[4].getText().trim(),
                    fields[5].getText().trim(),
                    fields[6].getText().trim(),
                    fields[7].getText().trim(),
                    fields[8].getText().trim(),
                    fields[9].getText().trim(),
                    fields[10].getText().trim(),
                    seats
            );

        } catch (Exception e) {

            // Если преобразование данных или проверка завершились ошибкой,
            // выводим пользователю сообщение о необходимости проверить заполнение формы.
            JOptionPane.showMessageDialog(
                    this,
                    "Проверьте введённые данные и формат даты!",
                    "Ошибка заполнения",
                    JOptionPane.ERROR_MESSAGE
            );

            // Возвращаем null, чтобы отменить добавление или изменение рейса.
            return null;
        }
    }
}
