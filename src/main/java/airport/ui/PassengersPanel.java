
package airport.ui;

import airport.dao.PassengerDAO;
import airport.model.Passenger;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;

public class PassengersPanel extends JPanel {

    // Объект для выполнения операций с пассажирами в базе данных.
    private final PassengerDAO passengerDAO = new PassengerDAO();

    // Модель хранит данные, которые отображаются в таблице.
    private DefaultTableModel model;

    // Таблица для отображения списка зарегистрированных пассажиров.
    private JTable table;

    // Конструктор панели управления пассажирами.
    public PassengersPanel() {

        // Устанавливаем расположение элементов: заголовок сверху,
        // таблица по центру, кнопки управления снизу.
        setLayout(new BorderLayout(10, 10));

        // Добавляем отступы между содержимым панели и её границами.
        setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));

        // Создаём заголовок раздела управления пассажирами.
        JLabel title = new JLabel("Управление пассажирами");

        // Настраиваем размер и начертание шрифта заголовка.
        title.setFont(new Font("Arial", Font.BOLD, 23));

        // Размещаем заголовок в верхней части панели.
        add(title, BorderLayout.NORTH);

        // Создаём модель таблицы и задаём названия её столбцов.
        model = new DefaultTableModel(
                new String[]{
                        "ID", "Имя", "Фамилия",
                        "Номер паспорта", "Телефон", "Email"
                }, 0
        ) {
            // Запрещаем редактирование данных непосредственно в таблице.
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        // Создаём таблицу на основе подготовленной модели данных.
        table = new JTable(model);

        // Устанавливаем высоту строк для более удобного отображения.
        table.setRowHeight(28);

        // Включаем возможность сортировки записей по столбцам.
        table.setAutoCreateRowSorter(true);

        // Добавляем полосу прокрутки, чтобы таблица могла отображать
        // большое количество пассажиров.
        add(new JScrollPane(table), BorderLayout.CENTER);

        // Создаём кнопки для основных операций с пассажирами.
        JButton addButton = new JButton("Добавить пассажира");
        JButton editButton = new JButton("Редактировать");
        JButton deleteButton = new JButton("Удалить");
        JButton refreshButton = new JButton("Обновить");

        // Создаём отдельную панель для размещения кнопок.
        JPanel buttons = new JPanel();

        // Добавляем кнопки на панель управления.
        buttons.add(addButton);
        buttons.add(editButton);
        buttons.add(deleteButton);
        buttons.add(refreshButton);

        // Размещаем панель с кнопками в нижней части окна.
        add(buttons, BorderLayout.SOUTH);

        // Назначаем действия, которые выполняются при нажатии кнопок.
        addButton.addActionListener(e -> addPassenger());
        editButton.addActionListener(e -> editPassenger());
        deleteButton.addActionListener(e -> deletePassenger());
        refreshButton.addActionListener(e -> refresh());

        // Загружаем данные пассажиров при открытии раздела.
        refresh();
    }

    // Метод обновляет содержимое таблицы данными из базы данных.
    private void refresh() {

        // Удаляем все ранее отображённые строки, чтобы избежать дублирования.
        model.setRowCount(0);

        // Получаем список всех пассажиров через объект DAO.
        for (Passenger p : passengerDAO.getAll()) {

            // Добавляем информацию о каждом пассажире в отдельную строку.
            model.addRow(new Object[]{
                    p.getId(),
                    p.getFirstName(),
                    p.getLastName(),
                    p.getPassportNumber(),
                    p.getPhone(),
                    p.getEmail()
            });
        }
    }

    // Метод создаёт диалоговое окно для добавления или редактирования пассажира.
    // Если old равен null, открывается пустая форма для нового пассажира.
    // Если old содержит объект, поля заполняются его текущими данными.
    private Passenger showDialog(Passenger old) {

        // Создаём текстовое поле для имени пассажира.
        // При редактировании в него подставляется существующее значение.
        JTextField firstName = new JTextField(
                old == null ? "" : old.getFirstName()
        );

        // Создаём текстовое поле для фамилии пассажира.
        JTextField lastName = new JTextField(
                old == null ? "" : old.getLastName()
        );

        // Создаём текстовое поле для номера паспорта.
        JTextField passport = new JTextField(
                old == null ? "" : old.getPassportNumber()
        );

        // Создаём текстовое поле для контактного телефона.
        JTextField phone = new JTextField(
                old == null ? "" : old.getPhone()
        );

        // Создаём текстовое поле для адреса электронной почты.
        JTextField email = new JTextField(
                old == null ? "" : old.getEmail()
        );

        // Создаём сетку из пяти строк и двух столбцов:
        // в первом столбце будут подписи, во втором — поля ввода.
        JPanel panel = new JPanel(new GridLayout(5, 2, 5, 5));

        // Добавляем подпись и поле для имени.
        panel.add(new JLabel("Имя:"));
        panel.add(firstName);

        // Добавляем подпись и поле для фамилии.
        panel.add(new JLabel("Фамилия:"));
        panel.add(lastName);

        // Добавляем подпись и поле для номера паспорта.
        panel.add(new JLabel("Номер паспорта:"));
        panel.add(passport);

        // Добавляем подпись и поле для телефона.
        panel.add(new JLabel("Телефон:"));
        panel.add(phone);

        // Добавляем подпись и поле для электронной почты.
        panel.add(new JLabel("Email:"));
        panel.add(email);

        // Показываем диалоговое окно с формой и кнопками подтверждения.
        int result = JOptionPane.showConfirmDialog(
                this,
                panel,
                "Данные пассажира",
                JOptionPane.OK_CANCEL_OPTION
        );

        // Если пользователь нажал «Отмена» или закрыл окно,
        // прекращаем выполнение метода и возвращаем null.
        if (result != JOptionPane.OK_OPTION) {
            return null;
        }

        // Проверяем заполнение обязательных полей:
        // имени, фамилии и номера паспорта.
        if (firstName.getText().isBlank()
                || lastName.getText().isBlank()
                || passport.getText().isBlank()) {

            // Выводим предупреждение, если обязательные данные отсутствуют.
            JOptionPane.showMessageDialog(
                    this,
                    "Имя, фамилия и паспорт обязательны!"
            );

            // Не создаём объект пассажира с незаполненными обязательными полями.
            return null;
        }

        // Создаём объект Passenger на основе введённых пользователем данных.
        return new Passenger(
                // Для нового пассажира устанавливаем ID равным нулю,
                // а при редактировании сохраняем прежний идентификатор.
                old == null ? 0 : old.getId(),

                // Получаем введённое имя и удаляем лишние пробелы по краям.
                firstName.getText().trim(),

                // Получаем фамилию и удаляем лишние пробелы по краям.
                lastName.getText().trim(),

                // Получаем номер паспорта и удаляем лишние пробелы по краям.
                passport.getText().trim(),

                // Получаем номер телефона и удаляем лишние пробелы по краям.
                phone.getText().trim(),

                // Получаем адрес электронной почты и удаляем лишние пробелы.
                email.getText().trim()
        );
    }

    // Метод отвечает за добавление нового пассажира.
    private void addPassenger() {

        // Открываем пустую форму для ввода данных нового пассажира.
        Passenger p = showDialog(null);

        // Продолжаем операцию только в том случае,
        // если пользователь подтвердил ввод и форма вернула объект.
        if (p != null) {

            // Передаём данные пассажира в DAO для сохранения в базе данных.
            if (passengerDAO.add(p)) {

                // Сообщаем пользователю об успешном добавлении записи.
                JOptionPane.showMessageDialog(
                        this, "Пассажир добавлен!"
                );

                // Повторно загружаем таблицу, чтобы показать новую запись.
                refresh();
            } else {

                // Если сохранить запись не удалось, выводим сообщение об ошибке.
                // Одна из возможных причин — номер паспорта уже существует.
                JOptionPane.showMessageDialog(
                        this, "Ошибка добавления. Проверьте номер паспорта."
                );
            }
        }
    }

    // Метод отвечает за редактирование информации о выбранном пассажире.
    private void editPassenger() {

        // Получаем индекс выбранной строки таблицы.
        int row = table.getSelectedRow();

        // Проверяем, выбрал ли пользователь какую-либо запись.
        if (row < 0) {

            // Если строка не выбрана, сообщаем об этом пользователю.
            JOptionPane.showMessageDialog(
                    this, "Выберите пассажира!"
            );

            // Завершаем метод, поскольку редактировать нечего.
            return;
        }

        // Преобразуем индекс отображаемой строки в индекс модели.
        // Это необходимо, поскольку пользователь может отсортировать таблицу.
        int modelRow = table.convertRowIndexToModel(row);

        // Получаем уникальный идентификатор пассажира из первого столбца.
        int id = (int) model.getValueAt(modelRow, 0);

        // Переменная будет хранить найденный объект пассажира.
        Passenger old = null;

        // Получаем список пассажиров и ищем запись с нужным идентификатором.
        for (Passenger p : passengerDAO.getAll()) {
            if (p.getId() == id) {

                // Сохраняем найденного пассажира для дальнейшего редактирования.
                old = p;

                // Прекращаем поиск, поскольку нужная запись уже найдена.
                break;
            }
        }

        // Если пассажир не найден, дальнейшее редактирование невозможно.
        if (old == null) return;

        // Открываем форму, предварительно заполнив её текущими данными пассажира.
        Passenger updated = showDialog(old);

        // Проверяем, подтвердил ли пользователь изменение данных.
        if (updated != null) {

            // Передаём изменённый объект в DAO для обновления записи в базе.
            if (passengerDAO.update(updated)) {

                // Обновляем таблицу после успешного изменения данных.
                refresh();
            } else {

                // Сообщаем пользователю, если обновить запись не удалось.
                JOptionPane.showMessageDialog(
                        this, "Ошибка изменения пассажира!"
                );
            }
        }
    }

    // Метод отвечает за удаление выбранного пассажира.
    private void deletePassenger() {

        // Получаем индекс строки, которую выбрал пользователь.
        int row = table.getSelectedRow();

        // Проверяем наличие выбранной записи.
        if (row < 0) {

            // Если строка не выбрана, выводим соответствующее предупреждение.
            JOptionPane.showMessageDialog(
                    this, "Выберите пассажира!"
            );

            // Завершаем метод без выполнения удаления.
            return;
        }

        // Переводим индекс строки таблицы в индекс модели.
        // Это позволяет правильно определить пассажира даже после сортировки.
        int modelRow = table.convertRowIndexToModel(row);

        // Получаем ID пассажира из первого столбца модели.
        int id = (int) model.getValueAt(modelRow, 0);

        // Запрашиваем у пользователя подтверждение удаления записи.
        int answer = JOptionPane.showConfirmDialog(
                this,
                "Удалить пассажира?",
                "Подтверждение",
                JOptionPane.YES_NO_OPTION
        );

        // Выполняем удаление только после подтверждения пользователем.
        if (answer == JOptionPane.YES_OPTION) {

            // Передаём идентификатор пассажира в DAO для удаления из базы.
            if (passengerDAO.delete(id)) {

                // Если удаление прошло успешно, обновляем таблицу.
                refresh();
            } else {

                // Удаление может быть запрещено, если с пассажиром
                // связаны существующие бронирования.
                JOptionPane.showMessageDialog(
                        this,
                        "Нельзя удалить пассажира, пока у него есть бронирования."
                );
            }
        }
    }
}
