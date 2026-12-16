package airport.client.ui;

import airport.client.api.ApiClient;
import airport.client.api.UiAsync;
import airport.client.ui.theme.Buttons;
import airport.client.ui.theme.Card;
import airport.client.ui.theme.DateField;
import airport.client.ui.theme.DateTimeField;
import airport.client.ui.theme.Dialogs;
import airport.client.ui.theme.Forms;
import airport.client.ui.theme.Icons;
import airport.client.ui.theme.PageHeader;
import airport.client.ui.theme.StatusChip;
import airport.client.ui.theme.Tables;
import airport.client.ui.theme.Theme;
import airport.client.ui.theme.UiScale;
import airport.client.ui.theme.WrapLayout;
import airport.common.Times;
import airport.common.dto.ArriveRequest;
import airport.common.dto.CancelFlightResult;
import airport.common.dto.DelayRequest;
import airport.common.dto.DelayResult;
import airport.common.dto.FlightAdminRow;
import airport.common.dto.FlightForm;
import airport.common.dto.ResourcesRequest;
import airport.common.model.AircraftType;
import airport.common.model.Flight;
import com.google.gson.reflect.TypeToken;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.table.AbstractTableModel;
import java.awt.BorderLayout;
import java.awt.Dialog;
import java.awt.Window;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Экран диспетчера: список рейсов дня и действия над выбранным рейсом.
public class FlightsAdminPanel extends JPanel {
    private static final String[] FARE_CODES = {"ECO_LIGHT", "ECO_STANDARD", "BUSINESS"};
    private static final String[] FARE_LABELS = {"Эконом Лайт", "Эконом Стандарт", "Бизнес"};
    private static final Reason[] REASONS = {
            new Reason("LATE_AIRCRAFT", "позднее прибытие ВС"),
            new Reason("WEATHER", "метеоусловия"),
            new Reason("TECHNICAL", "техническая причина"),
            new Reason("AIRLINE", "решение авиакомпании"),
            new Reason("OTHER", "иное")};

    private final DateField dateField = new DateField();
    private final FlightModel model = new FlightModel();
    private final JTable table = new JTable(model);
    private List<AircraftType> types = List.of();

    public FlightsAdminPanel() {
        setLayout(new BorderLayout(0, UiScale.px(12)));
        setOpaque(false);
        dateField.setDate(LocalDate.now());
        JButton refresh = Buttons.secondary("Обновить");
        refresh.setIcon(Icons.get("refresh", 16));
        PageHeader header = new PageHeader("Рейсы", "Расписание и действия диспетчера");
        header.addAction(dateField);
        header.addAction(refresh);

        JPanel actions = new JPanel(new WrapLayout(8, 8));
        actions.setOpaque(false);
        actions.setBorder(BorderFactory.createEmptyBorder(0, 0, UiScale.px(8), 0));
        JButton create = Buttons.primary("Создать");
        JButton edit = Buttons.secondary("Изменить");
        JButton delay = Buttons.secondary("Задержать");
        JButton resources = Buttons.secondary("Гейт и стойки");
        JButton arrived = Buttons.secondary("Прибыл");
        JButton cancel = Buttons.danger("Отменить рейс");
        JButton delete = Buttons.danger("Удалить");
        actions.add(create);
        actions.add(edit);
        actions.add(delay);
        actions.add(resources);
        actions.add(arrived);
        actions.add(cancel);
        actions.add(delete);

        Tables.style(table);
        table.setSelectionMode(javax.swing.ListSelectionModel.SINGLE_SELECTION);
        table.getColumnModel().getColumn(3).setCellRenderer(Tables.statusRenderer());
        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        Card card = new Card();
        card.setContent(scroll);

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(header, BorderLayout.NORTH);
        top.add(actions, BorderLayout.SOUTH);
        add(top, BorderLayout.NORTH);
        add(card, BorderLayout.CENTER);

        refresh.addActionListener(e -> reload());
        dateField.addChangeListener(this::reload);
        create.addActionListener(e -> openForm(null));
        edit.addActionListener(e -> {
            FlightAdminRow row = selected();
            if (row != null) {
                openForm(row);
            }
        });
        delay.addActionListener(e -> openDelay());
        resources.addActionListener(e -> openResources());
        arrived.addActionListener(e -> markArrived());
        cancel.addActionListener(e -> cancelFlight());
        delete.addActionListener(e -> deleteFlight());

        loadTypes();
        reload();
    }

    private void loadTypes() {
        UiAsync.run(this, () -> ApiClient.get().<List<AircraftType>>get("/api/admin/aircraft-types",
                new TypeToken<List<AircraftType>>() { }.getType()), list -> types = list);
    }

    private void reload() {
        String date = dateField.getIso();
        if (date == null) {
            return;
        }
        UiAsync.run(this, () -> ApiClient.get().<List<FlightAdminRow>>get(
                        "/api/admin/flights?date=" + ApiClient.enc(date),
                        new TypeToken<List<FlightAdminRow>>() { }.getType()),
                rows -> model.setRows(rows));
    }

    private FlightAdminRow selected() {
        int row = table.getSelectedRow();
        if (row < 0) {
            JOptionPane.showMessageDialog(this, "Выберите рейс", "Рейсы", JOptionPane.INFORMATION_MESSAGE);
            return null;
        }
        return model.row(table.convertRowIndexToModel(row));
    }

    private void openForm(FlightAdminRow existing) {
        if (types.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Список типов воздушных судов ещё загружается",
                    "Рейсы", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        JTextField number = new JTextField(12);
        JTextField airline = new JTextField(12);
        JTextField fromCity = new JTextField(12);
        JTextField fromAirport = new JTextField(8);
        JTextField toCity = new JTextField(12);
        JTextField toAirport = new JTextField(8);
        DateTimeField departure = new DateTimeField();
        DateTimeField arrival = new DateTimeField();
        JComboBox<AircraftType> aircraft = new JComboBox<>(types.toArray(AircraftType[]::new));
        aircraft.setRenderer((list, value, index, selected, cellHasFocus) -> {
            javax.swing.JLabel label = new javax.swing.JLabel(value == null ? "" : value.getName());
            label.setOpaque(true);
            label.setBackground(selected ? list.getSelectionBackground() : list.getBackground());
            label.setForeground(selected ? list.getSelectionForeground() : list.getForeground());
            return label;
        });
        JTextField[] priceFields = {new JTextField(8), new JTextField(8), new JTextField(8)};
        if (existing != null) {
            Flight f = existing.flight();
            number.setText(f.getFlightNumber());
            airline.setText(f.getAirline());
            fromCity.setText(f.getDepartureCity());
            fromAirport.setText(f.getDepartureAirport());
            toCity.setText(f.getArrivalCity());
            toAirport.setText(f.getArrivalAirport());
            departure.setDateTime(Times.parse(f.getDepartureTime()));
            arrival.setDateTime(Times.parse(f.getArrivalTime()));
            for (int i = 0; i < aircraft.getItemCount(); i++) {
                if (aircraft.getItemAt(i).getId() == f.getAircraftTypeId()) {
                    aircraft.setSelectedIndex(i);
                }
            }
            for (int i = 0; i < FARE_CODES.length; i++) {
                Double price = existing.prices().get(FARE_CODES[i]);
                if (price != null) {
                    priceFields[i].setText(String.valueOf(price.intValue() == price ? price.intValue() : price));
                }
            }
        }
        JPanel form = Forms.panel();
        Forms.row(form, "Номер", number);
        Forms.row(form, "Авиакомпания", airline);
        Forms.row(form, "Город вылета", fromCity);
        Forms.row(form, "Аэропорт вылета", fromAirport);
        Forms.row(form, "Город прилёта", toCity);
        Forms.row(form, "Аэропорт прилёта", toAirport);
        Forms.row(form, "Вылет", departure);
        Forms.row(form, "Прилёт", arrival);
        Forms.row(form, "Самолёт", aircraft);
        for (int i = 0; i < FARE_CODES.length; i++) {
            Forms.row(form, FARE_LABELS[i], priceFields[i]);
        }
        dialog(existing == null ? "Новый рейс" : "Изменить рейс", form, () -> {
            FlightForm body = new FlightForm(number.getText(), airline.getText(), fromCity.getText(),
                    toCity.getText(), fromAirport.getText(), toAirport.getText(),
                    requiredTime(departure, "вылета"), requiredTime(arrival, "прилёта"),
                    ((AircraftType) aircraft.getSelectedItem()).getId(), prices(priceFields));
            if (existing == null) {
                UiAsync.run(this, () -> ApiClient.get().post("/api/admin/flights", body, Flight.class),
                        f -> reload());
            } else {
                UiAsync.run(this, () -> ApiClient.get().put("/api/admin/flights/" + existing.flight().getId(),
                        body, Flight.class), f -> reload());
            }
        });
    }

    private void openDelay() {
        FlightAdminRow row = selected();
        if (row == null) {
            return;
        }
        DateTimeField time = new DateTimeField();
        String current = row.flight().getEstimatedDeparture() != null
                ? row.flight().getEstimatedDeparture() : row.flight().getDepartureTime();
        time.setDateTime(Times.parse(current));
        JComboBox<Reason> reason = new JComboBox<>(REASONS);
        JPanel form = Forms.panel();
        Forms.row(form, "Новое время", time);
        Forms.row(form, "Причина", reason);
        dialog("Задержать рейс", form, () -> {
            DelayRequest body = new DelayRequest(requiredTime(time, "задержки"),
                    ((Reason) reason.getSelectedItem()).code());
            UiAsync.run(this, () -> ApiClient.get().post("/api/admin/flights/" + row.flight().getId() + "/delay",
                    body, DelayResult.class), result -> {
                reload();
                if (result.warnings() != null && !result.warnings().isEmpty()) {
                    JOptionPane.showMessageDialog(this, String.join("\n", result.warnings()),
                            "Задержка", JOptionPane.WARNING_MESSAGE);
                }
            });
        });
    }

    private void openResources() {
        FlightAdminRow row = selected();
        if (row == null) {
            return;
        }
        Flight f = row.flight();
        JTextField gate = Forms.placeholder(new JTextField(6), "пусто — подобрать");
        JTextField from = Forms.placeholder(new JTextField(4), "с");
        JTextField to = Forms.placeholder(new JTextField(4), "по");
        if (f.getGate() != null) {
            gate.setText(f.getGate());
        }
        if (f.getDeskFrom() != null) {
            from.setText(String.valueOf(f.getDeskFrom()));
        }
        if (f.getDeskTo() != null) {
            to.setText(String.valueOf(f.getDeskTo()));
        }
        JPanel form = Forms.panel();
        Forms.row(form, "Гейт", gate);
        Forms.row(form, "Стойки с", from);
        Forms.row(form, "Стойки по", to);
        dialog("Гейт и стойки", form, () -> {
            Integer deskFrom = integerOrNull(from, "Стойки с");
            Integer deskTo = integerOrNull(to, "Стойки по");
            if ((deskFrom == null) != (deskTo == null)) {
                throw new IllegalArgumentException("Укажите обе стойки или оставьте блок пустым");
            }
            ResourcesRequest body = new ResourcesRequest(gate.getText(), deskFrom, deskTo);
            UiAsync.run(this, () -> ApiClient.get().put("/api/admin/flights/" + f.getId() + "/resources",
                    body, Flight.class), saved -> reload());
        });
    }

    private void markArrived() {
        FlightAdminRow row = selected();
        if (row == null) {
            return;
        }
        UiAsync.run(this, () -> ApiClient.get().post("/api/admin/flights/" + row.flight().getId() + "/arrive",
                new ArriveRequest(null), Flight.class), f -> reload());
    }

    private void cancelFlight() {
        FlightAdminRow row = selected();
        if (row == null) {
            return;
        }
        String text = "Отменить рейс " + row.flight().getFlightNumber()
                + "? Будет отменено " + row.activeBookings() + " броней с полным возвратом";
        if (JOptionPane.showConfirmDialog(this, text, "Отмена рейса", JOptionPane.YES_NO_OPTION)
                != JOptionPane.YES_OPTION) {
            return;
        }
        UiAsync.run(this, () -> ApiClient.get().post("/api/admin/flights/" + row.flight().getId() + "/cancel",
                Map.of(), CancelFlightResult.class), result -> reload());
    }

    private void deleteFlight() {
        FlightAdminRow row = selected();
        if (row == null) {
            return;
        }
        if (JOptionPane.showConfirmDialog(this, "Удалить рейс " + row.flight().getFlightNumber() + "?",
                "Удаление рейса", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
            return;
        }
        UiAsync.run(this, () -> ApiClient.get().delete("/api/admin/flights/" + row.flight().getId(), Map.class),
                result -> reload());
    }

    private void dialog(String title, JPanel form, Runnable save) {
        Window owner = SwingUtilities.getWindowAncestor(this);
        JDialog dialog = new JDialog(owner, title, Dialog.ModalityType.APPLICATION_MODAL);
        JButton cancel = Buttons.secondary("Отмена");
        JButton ok = Buttons.primary("Сохранить");
        cancel.addActionListener(e -> dialog.dispose());
        ok.addActionListener(e -> {
            try {
                save.run();
                dialog.dispose();
            } catch (IllegalArgumentException ex) {
                JOptionPane.showMessageDialog(dialog, ex.getMessage(), "Проверьте поля",
                        JOptionPane.WARNING_MESSAGE);
            }
        });
        JPanel buttons = new JPanel(new WrapLayout(8, 8));
        buttons.setOpaque(false);
        buttons.add(cancel);
        buttons.add(ok);
        dialog.setContentPane(Dialogs.content(form, buttons));
        dialog.pack();
        Dialogs.fitToScreen(dialog);
        dialog.setLocationRelativeTo(this);
        dialog.setVisible(true);
    }

    private static String requiredTime(DateTimeField field, String what) {
        String iso = field.getIso();
        if (iso == null) {
            throw new IllegalArgumentException("Укажите дату и время " + what);
        }
        return iso;
    }

    private static Map<String, Double> prices(JTextField[] fields) {
        Map<String, Double> prices = new LinkedHashMap<>();
        for (int i = 0; i < FARE_CODES.length; i++) {
            String text = fields[i].getText().trim().replace(',', '.');
            if (text.isEmpty()) {
                continue;
            }
            try {
                prices.put(FARE_CODES[i], Double.parseDouble(text));
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Цена «" + FARE_LABELS[i] + "» — число");
            }
        }
        return prices;
    }

    private static Integer integerOrNull(JTextField field, String label) {
        String text = field.getText().trim();
        if (text.isEmpty()) {
            return null;
        }
        try {
            return Integer.valueOf(text);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Поле «" + label + "» — целое число");
        }
    }

    private record Reason(String code, String label) {
        @Override
        public String toString() {
            return label;
        }
    }

    private static final class FlightModel extends AbstractTableModel {
        private final String[] columns = {"Время", "Рейс", "Маршрут", "Статус", "Гейт", "Стойки", "Брони"};
        private List<FlightAdminRow> rows = List.of();

        void setRows(List<FlightAdminRow> rows) {
            this.rows = rows == null ? List.of() : new ArrayList<>(rows);
            fireTableDataChanged();
        }

        FlightAdminRow row(int index) {
            return rows.get(index);
        }

        @Override
        public int getRowCount() {
            return rows.size();
        }

        @Override
        public int getColumnCount() {
            return columns.length;
        }

        @Override
        public String getColumnName(int column) {
            return columns[column];
        }

        @Override
        public Class<?> getColumnClass(int column) {
            return column == 3 ? StatusChip.Status.class : String.class;
        }

        @Override
        public Object getValueAt(int row, int column) {
            Flight f = rows.get(row).flight();
            return switch (column) {
                case 0 -> time(f);
                case 1 -> f.getFlightNumber();
                case 2 -> f.getDepartureCity() + " — " + f.getArrivalCity();
                case 3 -> new StatusChip.Status(Labels.flightStatusCode(f.getStatus()),
                        Labels.flightStatus(f.getStatus()));
                case 4 -> f.getGate() == null ? "—" : f.getGate();
                case 5 -> desks(f);
                default -> String.valueOf(rows.get(row).activeBookings());
            };
        }

        private static String time(Flight f) {
            String dep = f.getDepartureTime().substring(11);
            String est = f.getEstimatedDeparture();
            if (est != null && !est.equals(f.getDepartureTime())) {
                return dep + " → " + est.substring(11);
            }
            return dep;
        }

        private static String desks(Flight f) {
            if (f.getDeskFrom() == null || f.getDeskTo() == null) {
                return "—";
            }
            return f.getDeskFrom().equals(f.getDeskTo())
                    ? String.valueOf(f.getDeskFrom()) : f.getDeskFrom() + "–" + f.getDeskTo();
        }
    }
}
