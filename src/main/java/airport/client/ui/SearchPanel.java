package airport.client.ui;

import airport.client.api.ApiClient;
import airport.client.api.UiAsync;
import airport.common.Times;
import airport.common.dto.DayPrice;
import airport.common.dto.FlightSearchResult;
import airport.common.dto.LoginResponse;
import airport.common.dto.SearchResponse;
import com.google.gson.reflect.TypeToken;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

// Поиск рейсов: город, дата, класс, окно времени, календарь цен ±3 дня и ближайшие рейсы вне окна.
public class SearchPanel extends JPanel {
    private static final String ANY_CITY = "Любой город";
    private static final String[] CLASS_LABELS = {"Любой", "Эконом", "Бизнес"};
    private static final String[] CLASS_CODES = {null, "ECONOMY", "BUSINESS"};
    private static final DateTimeFormatter SHORT_DATE = DateTimeFormatter.ofPattern("dd.MM");
    private static final DateTimeFormatter SHORT_DATE_TIME = DateTimeFormatter.ofPattern("dd.MM HH:mm");
    private static final String[] COLUMNS = {"Рейс", "Куда", "Вылет", "Прилёт", "В пути", "Эконом", "Бизнес"};

    private final LoginResponse user;
    private final JComboBox<String> fromBox = new JComboBox<>();
    private final JComboBox<String> toBox = new JComboBox<>();
    private final JComboBox<String> classBox = new JComboBox<>(CLASS_LABELS);
    private final JTextField dateField = new JTextField(LocalDate.now().toString(), 9);
    private final JCheckBox flexBox = new JCheckBox("±3 дня");
    private final JTextField timeFromField = new JTextField(5);
    private final JTextField timeToField = new JTextField(5);
    private final JButton searchButton = new JButton("Найти");
    private final JButton selectButton = new JButton("Выбрать тариф ►");
    private final JPanel calendarPanel = new JPanel(new GridLayout(1, 0, 4, 0));
    private final JPanel nearestPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
    private final DefaultTableModel model = new DefaultTableModel(COLUMNS, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable table = new JTable(model);
    private final JLabel statusLabel = new JLabel(" ");
    private List<FlightSearchResult> shown = new ArrayList<>();

    // user == null — гость.
    public SearchPanel(LoginResponse user) {
        this.user = user;
        setLayout(new BorderLayout());

        JPanel top = new JPanel();
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        top.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
        top.add(row(new JLabel("Откуда"), fromBox, new JLabel("Куда"), toBox, new JLabel("Класс"), classBox));

        JButton today = new JButton("Сегодня");
        JButton tomorrow = new JButton("Завтра");
        JButton afterTomorrow = new JButton("Послезавтра");
        today.addActionListener(e -> setDay(0));
        tomorrow.addActionListener(e -> setDay(1));
        afterTomorrow.addActionListener(e -> setDay(2));
        top.add(row(new JLabel("Дата (гггг-мм-дд)"), dateField, today, tomorrow, afterTomorrow, flexBox, searchButton));

        top.add(row(new JLabel("Время вылета с"), timeFromField, new JLabel("до"), timeToField,
                partButton("Утро", "06:00", "11:59"), partButton("День", "12:00", "17:59"),
                partButton("Вечер", "18:00", "23:59"), partButton("Ночь", "00:00", "05:59"),
                clearTimeButton()));

        calendarPanel.setBorder(BorderFactory.createEmptyBorder(2, 8, 2, 8));
        calendarPanel.setVisible(false);
        top.add(calendarPanel);
        top.add(nearestPanel);
        add(top, BorderLayout.NORTH);

        table.setRowHeight(24);
        table.getTableHeader().setReorderingAllowed(false);
        add(new JScrollPane(table), BorderLayout.CENTER);

        JPanel bottom = new JPanel(new BorderLayout());
        bottom.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
        bottom.add(statusLabel, BorderLayout.CENTER);
        selectButton.setEnabled(false);
        bottom.add(selectButton, BorderLayout.EAST);
        add(bottom, BorderLayout.SOUTH);

        searchButton.setEnabled(false);
        searchButton.addActionListener(e -> search());
        dateField.addActionListener(e -> search());
        selectButton.addActionListener(e -> openWizard(selectedFlight()));
        table.getSelectionModel().addListSelectionListener(e -> selectButton.setEnabled(selectedFlight() != null));
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    openWizard(selectedFlight());
                }
            }
        });

        loadCities();
    }

    private static JPanel row(java.awt.Component... items) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 3));
        for (java.awt.Component c : items) {
            p.add(c);
        }
        return p;
    }

    private JButton partButton(String text, String from, String to) {
        JButton b = new JButton(text);
        b.addActionListener(e -> {
            timeFromField.setText(from);
            timeToField.setText(to);
        });
        return b;
    }

    private JButton clearTimeButton() {
        JButton b = new JButton("Любое время");
        b.addActionListener(e -> {
            timeFromField.setText("");
            timeToField.setText("");
        });
        return b;
    }

    private void setDay(int plusDays) {
        dateField.setText(LocalDate.now().plusDays(plusDays).toString());
        search();
    }

    private void loadCities() {
        UiAsync.run(this,
                () -> ApiClient.get().get("/api/cities", new TypeToken<List<String>>() { }.getType()),
                (List<String> cities) -> {
                    for (String c : cities) {
                        fromBox.addItem(c);
                        toBox.addItem(c);
                    }
                    toBox.insertItemAt(ANY_CITY, 0);
                    toBox.setSelectedIndex(0);
                    fromBox.setSelectedItem("Минск");
                    searchButton.setEnabled(true);
                });
    }

    private FlightSearchResult selectedFlight() {
        int r = table.getSelectedRow();
        return r >= 0 && r < shown.size() ? shown.get(r) : null;
    }

    private void search() {
        if (!searchButton.isEnabled() || fromBox.getSelectedItem() == null) {
            return;
        }
        String url;
        try {
            url = buildUrl();
        } catch (IllegalArgumentException e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "Поиск", JOptionPane.WARNING_MESSAGE);
            return;
        }
        searchButton.setEnabled(false);
        UiAsync.run(this, () -> ApiClient.get().get(url, SearchResponse.class), this::show,
                () -> searchButton.setEnabled(true));
    }

    private String buildUrl() {
        LocalDate date = Inputs.parseDate(dateField.getText());
        dateField.setText(date.toString());
        StringBuilder sb = new StringBuilder("/api/flights/search?from=")
                .append(ApiClient.enc((String) fromBox.getSelectedItem()))
                .append("&date=").append(date)
                .append("&flex=").append(flexBox.isSelected() ? 3 : 0);
        String to = (String) toBox.getSelectedItem();
        if (to != null && !ANY_CITY.equals(to)) {
            sb.append("&to=").append(ApiClient.enc(to));
        }
        String cabin = CLASS_CODES[classBox.getSelectedIndex()];
        if (cabin != null) {
            sb.append("&class=").append(cabin);
        }
        String tf = timeFromField.getText().trim();
        String tt = timeToField.getText().trim();
        if (!tf.isEmpty() || !tt.isEmpty()) {
            if (tf.isEmpty() || tt.isEmpty()) {
                throw new IllegalArgumentException("Заполните оба поля времени или очистите оба");
            }
            sb.append("&timeFrom=").append(ApiClient.enc(Inputs.parseClock(tf)))
                    .append("&timeTo=").append(ApiClient.enc(Inputs.parseClock(tt)));
        }
        return sb.toString();
    }

    private void show(SearchResponse resp) {
        shown = resp.flights() == null ? new ArrayList<>() : resp.flights();
        model.setRowCount(0);
        for (FlightSearchResult f : shown) {
            model.addRow(new Object[]{f.flightNumber(), f.to(), time(f.departureTime()), time(f.arrivalTime()),
                    duration(f.durationMinutes()), seats(f.freeEconomy(), f.minPriceEconomy()),
                    seats(f.freeBusiness(), f.minPriceBusiness())});
        }
        showCalendar(resp.calendar());
        showNearest(resp);
        statusLabel.setText(shown.isEmpty() ? "Рейсов не найдено" : "Найдено рейсов: " + shown.size());
    }

    private void showCalendar(List<DayPrice> calendar) {
        calendarPanel.removeAll();
        calendarPanel.setVisible(calendar != null && !calendar.isEmpty());
        if (calendar != null) {
            String current = dateField.getText().trim();
            for (DayPrice d : calendar) {
                String price = d.minPrice() == null ? "—" : String.format("%.0f", d.minPrice());
                JButton b = new JButton("<html><center>" + LocalDate.parse(d.date()).format(SHORT_DATE)
                        + "<br>" + price + "</center></html>");
                b.setEnabled(d.minPrice() != null || !d.date().equals(current));
                if (d.date().equals(current)) {
                    b.setBackground(new Color(190, 215, 250));
                }
                b.addActionListener(e -> {
                    dateField.setText(d.date());
                    search();
                });
                calendarPanel.add(b);
            }
            calendarPanel.add(new JLabel(" BYN от"));
        }
        calendarPanel.revalidate();
        calendarPanel.repaint();
    }

    private void showNearest(SearchResponse resp) {
        nearestPanel.removeAll();
        if (resp.nearestBefore() != null || resp.nearestAfter() != null) {
            nearestPanel.add(new JLabel("В выбранное время рейсов нет. Ближайшие:"));
            for (FlightSearchResult f : new FlightSearchResult[]{resp.nearestBefore(), resp.nearestAfter()}) {
                if (f != null) {
                    JButton b = new JButton("[" + time(f.departureTime()) + "] " + f.flightNumber());
                    b.addActionListener(e -> openWizard(f));
                    nearestPanel.add(b);
                }
            }
        }
        nearestPanel.revalidate();
        nearestPanel.repaint();
    }

    private void openWizard(FlightSearchResult flight) {
        if (flight == null) {
            return;
        }
        if (BookingWizardDialog.open(SwingUtilities.getWindowAncestor(this), flight, user)) {
            search();
        }
    }

    private static String time(String iso) {
        return Times.parse(iso).format(SHORT_DATE_TIME);
    }

    private static String duration(int minutes) {
        return minutes / 60 + "ч" + String.format("%02d", minutes % 60) + "м";
    }

    private static String seats(int free, Double price) {
        return free + " / " + (price == null ? "—" : String.format("%.0f", price));
    }
}
