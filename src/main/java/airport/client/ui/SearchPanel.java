package airport.client.ui;

import airport.client.api.ApiClient;
import airport.client.api.ApiException;
import airport.client.api.UiAsync;
import airport.client.ui.theme.Buttons;
import airport.client.ui.theme.Card;
import airport.client.ui.theme.DateField;
import airport.client.ui.theme.EmptyState;
import airport.client.ui.theme.FlightStrip;
import airport.client.ui.theme.Forms;
import airport.client.ui.theme.ListPanel;
import airport.client.ui.theme.PageHeader;
import airport.client.ui.theme.Theme;
import airport.client.ui.theme.TimeField;
import airport.client.ui.theme.UiScale;
import airport.client.ui.theme.WrapLayout;
import airport.common.Times;
import airport.common.dto.DayPrice;
import airport.common.dto.FlightSearchResult;
import airport.common.dto.LoginResponse;
import airport.common.dto.SearchResponse;
import com.formdev.flatlaf.FlatClientProperties;
import com.google.gson.reflect.TypeToken;
import net.miginfocom.swing.MigLayout;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

// Поиск рейсов: карточка параметров (город, дата, класс, окно времени), полоса цен ±3 дня,
// список рейсов полосами FlightStrip и ближайшие рейсы вне окна времени.
public class SearchPanel extends JPanel {
    private static final String ANY_CITY = "Любой город";
    private static final String[] CLASS_LABELS = {"Любой", "Эконом", "Бизнес"};
    private static final String[] CLASS_CODES = {null, "ECONOMY", "BUSINESS"};
    private static final DateTimeFormatter SHORT_DATE = DateTimeFormatter.ofPattern("dd.MM");
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");

    private final LoginResponse user;
    private final JComboBox<String> fromBox = new JComboBox<>();
    private final JComboBox<String> toBox = new JComboBox<>();
    private final JComboBox<String> classBox = new JComboBox<>(CLASS_LABELS);
    private final DateField dateField = new DateField();
    private final JCheckBox flexBox = new JCheckBox("±3 дня");
    private final TimeField timeFromField = new TimeField();
    private final TimeField timeToField = new TimeField();
    private final JButton searchButton = Buttons.primary("Найти");
    private final ListPanel results = new ListPanel(new MigLayout("insets 0, fillx, wrap 1, gap 0 12", "[grow]"));

    // user == null — гость.
    public SearchPanel(LoginResponse user) {
        this.user = user;
        dateField.setMinDate(LocalDate.now());
        dateField.setDate(LocalDate.now());
        timeToField.setAllowEndOfDay(true);
        setLayout(new BorderLayout());
        setOpaque(false);
        add(new PageHeader("Поиск рейсов", "Найдите рейс и забронируйте место"), BorderLayout.NORTH);

        JPanel page = new JPanel(new BorderLayout(0, 0));
        page.setOpaque(false);
        page.add(paramsCard(), BorderLayout.NORTH);
        results.setBorder(BorderFactory.createEmptyBorder(UiScale.px(Theme.GAP_CARDS), 0, 0, 0));
        page.add(results.scroll(), BorderLayout.CENTER);
        add(page, BorderLayout.CENTER);

        searchButton.setEnabled(false);
        searchButton.addActionListener(e -> search());
        dateField.addActionListener(e -> search());
        showMessage(new EmptyState("search", "Задайте город и дату, затем нажмите «Найти»", null, null));
        loadCities();
    }

    // Карточка параметров не шире 760 и стоит слева (DS §3).
    private JPanel paramsCard() {
        JPanel form = new JPanel(new MigLayout("insets 0, gap 12 10", "[right][]"));
        form.setOpaque(false);

        Forms.row(form, "Откуда", flow(fromBox, new JLabel("Куда"), toBox, new JLabel("Класс"), classBox));

        JButton today = Buttons.secondary("Сегодня");
        JButton tomorrow = Buttons.secondary("Завтра");
        JButton afterTomorrow = Buttons.secondary("Послезавтра");
        today.addActionListener(e -> setDay(0));
        tomorrow.addActionListener(e -> setDay(1));
        afterTomorrow.addActionListener(e -> setDay(2));
        flexBox.setOpaque(false);
        Forms.row(form, "Дата", flow(dateField.withHint(), today, tomorrow, afterTomorrow, flexBox));

        Forms.row(form, "Вылет с", flow(timeFromField.withHint(), new JLabel("до"), timeToField.withHint(),
                partButton("Утро", "06:00", "12:00"), partButton("День", "12:00", "18:00"),
                partButton("Вечер", "18:00", "24:00"), partButton("Ночь", "00:00", "06:00"),
                partButton("Любое время", "", "")));
        form.add(searchButton, "skip 1, right, gaptop 4");

        Card card = new Card();
        card.setContent(form);
        JPanel holder = new JPanel(new MigLayout("insets 0, gap 0", "[]push"));
        holder.setOpaque(false);
        holder.add(card, "wmax 760");
        return holder;
    }

    private static JPanel flow(JComponent... items) {
        JPanel p = new JPanel(new MigLayout("insets 0, gap 8", "", "[center]"));
        p.setOpaque(false);
        for (JComponent c : items) {
            p.add(c);
        }
        return p;
    }

    // Пустые from/to — «Любое время».
    private JButton partButton(String text, String from, String to) {
        JButton b = Buttons.secondary(text);
        b.addActionListener(e -> {
            timeFromField.setText24(from);
            timeToField.setText24(to);
        });
        return b;
    }

    private void setDay(int plusDays) {
        dateField.setDate(LocalDate.now().plusDays(plusDays));
        search();
    }

    private void loadCities() {
        UiAsync.run(this,
                () -> ApiClient.get().get("/api/cities", new TypeToken<List<String>>() { }.getType()),
                (List<String> cities) -> {
                    fromBox.removeAllItems();
                    toBox.removeAllItems();
                    for (String c : cities) {
                        fromBox.addItem(c);
                        toBox.addItem(c);
                    }
                    toBox.insertItemAt(ANY_CITY, 0);
                    toBox.setSelectedIndex(0);
                    fromBox.setSelectedItem("Минск");
                    searchButton.setEnabled(true);
                    showMessage(new EmptyState("search", "Задайте город и дату, затем нажмите «Найти»",
                            null, null));
                },
                ex -> showError(ex, this::loadCities),
                null);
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
                ex -> showError(ex, this::search), () -> searchButton.setEnabled(true));
    }

    private String buildUrl() {
        dateField.commit();
        timeFromField.commit();
        timeToField.commit();
        LocalDate date = dateField.getDate();
        if (date == null) {
            throw new IllegalArgumentException(dateField.isInvalid() ? "Проверьте дату" : "Введите дату");
        }
        if (timeFromField.isInvalid() || timeToField.isInvalid()) {
            throw new IllegalArgumentException("Проверьте время вылета: нужно ЧЧ:ММ");
        }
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
        String tf = timeFromField.getText24();
        String tt = timeToField.getText24();
        if (tf != null || tt != null) {
            if (tf == null || tt == null) {
                throw new IllegalArgumentException("Заполните оба поля времени или очистите оба");
            }
            sb.append("&timeFrom=").append(ApiClient.enc(tf)).append("&timeTo=").append(ApiClient.enc(tt));
        }
        return sb.toString();
    }

    private void show(SearchResponse resp) {
        List<FlightSearchResult> flights = resp.flights() == null ? new ArrayList<>() : resp.flights();
        results.removeAll();
        if (resp.calendar() != null && !resp.calendar().isEmpty()) {
            results.add(priceStrip(resp.calendar()), "growx");
        }
        List<FlightSearchResult> nearest = new ArrayList<>();
        for (FlightSearchResult f : new FlightSearchResult[]{resp.nearestBefore(), resp.nearestAfter()}) {
            if (f != null) {
                nearest.add(f);
            }
        }
        if (!flights.isEmpty()) {
            results.add(muted("Найдено рейсов: " + flights.size()));
            results.add(flightCard(flights), "growx");
        } else if (!nearest.isEmpty()) {
            results.add(muted("В выбранное время рейсов нет. Ближайшие рейсы:"));
            results.add(flightCard(nearest), "growx");
        } else if (flexBox.isSelected()) {
            results.add(new EmptyState("search", "Рейсов не найдено. Измените город или дату", null, null),
                    "growx, gaptop 40");
        } else {
            results.add(new EmptyState("search", "На эту дату рейсов нет. Попробуйте ±3 дня", "Искать ±3 дня",
                    () -> {
                        flexBox.setSelected(true);
                        search();
                    }), "growx, gaptop 40");
        }
        results.revalidate();
        results.repaint();
    }

    private void showMessage(JComponent message) {
        results.removeAll();
        results.add(message, "growx, gaptop 40");
        results.revalidate();
        results.repaint();
    }

    // Ошибка загрузки: строка TEXT_MUTED и кнопка «Обновить» (DS §6).
    private void showError(ApiException ex, Runnable retry) {
        showMessage(new EmptyState("search", ex.getMessage(), "Обновить", retry));
    }

    // Полоса цен: минимальная цена по дням, выбранный день выделен. Дни одной ширины; в узком окне
    // полоса переносится на следующую строку.
    private JPanel priceStrip(List<DayPrice> calendar) {
        JPanel strip = new JPanel(new WrapLayout(8, 8));
        strip.setOpaque(false);
        String current = dateField.getIso();
        List<JButton> days = new ArrayList<>();
        int width = 0;
        for (DayPrice d : calendar) {
            boolean selected = d.date().equals(current);
            String price = d.minPrice() == null ? "нет рейсов" : "от " + Money.format(d.minPrice());
            JButton b = new JButton("<html><center>" + LocalDate.parse(d.date()).format(SHORT_DATE) + "<br>"
                    + price + "</center></html>");
            b.putClientProperty(FlatClientProperties.STYLE, selected
                    ? "background: #E8EFFD; foreground: #2563EB; borderColor: #2563EB; hoverBorderColor: #2563EB;"
                    + "focusedBorderColor: #2563EB; focusedBackground: #E8EFFD"
                    : "background: #FFFFFF; foreground: #1F2937; borderColor: #E5E7EB; hoverBorderColor: #D97757;"
                    + "hoverBackground: #FFFFFF; focusedBackground: #FFFFFF");
            b.setEnabled(d.minPrice() != null || selected);
            b.addActionListener(e -> {
                dateField.setDate(LocalDate.parse(d.date()));
                search();
            });
            days.add(b);
            width = Math.max(width, b.getPreferredSize().width);
        }
        for (JButton b : days) {
            b.setPreferredSize(new Dimension(width, b.getPreferredSize().height));
            strip.add(b);
        }
        strip.add(muted("Минимальная цена, BYN"));
        return strip;
    }

    // Рейсы одной карточкой, между полосами — разделитель.
    private Card flightCard(List<FlightSearchResult> flights) {
        JPanel list = new JPanel(new MigLayout("insets 0, fillx, wrap 1, gap 0", "[grow,fill]"));
        list.setOpaque(false);
        for (int i = 0; i < flights.size(); i++) {
            FlightStrip strip = strip(flights.get(i));
            if (i > 0) {
                strip.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.BORDER));
            }
            list.add(strip);
        }
        Card card = new Card();
        int pad = UiScale.px(Theme.PAD_CARD);
        card.setBorder(BorderFactory.createEmptyBorder(UiScale.px(4), pad, UiScale.px(4), pad));
        card.setContent(list);
        return card;
    }

    private FlightStrip strip(FlightSearchResult f) {
        LocalDateTime dep = Times.parse(f.departureTime());
        LocalDateTime arr = Times.parse(f.arrivalTime());
        long days = ChronoUnit.DAYS.between(dep.toLocalDate(), arr.toLocalDate());
        boolean scheduled = "SCHEDULED".equals(f.status());
        String date = dep.format(SHORT_DATE) + ", в пути " + duration(f.durationMinutes());
        FlightStrip strip = new FlightStrip(dep.format(CLOCK), arr.format(CLOCK) + (days > 0 ? " +" + days : ""),
                f.from(), f.to(), f.flightNumber(), date,
                scheduled ? null : Labels.flightStatus(f.status()), Labels.flightStatusCode(f.status()));
        strip.setTrailing(offer(f));
        return strip;
    }

    // Справа: цена от, свободные места по классам и «Выбрать».
    private JPanel offer(FlightSearchResult f) {
        Double price = null;
        if (f.freeEconomy() > 0 && f.minPriceEconomy() != null) {
            price = f.minPriceEconomy();
        }
        if (f.freeBusiness() > 0 && f.minPriceBusiness() != null && (price == null || f.minPriceBusiness() < price)) {
            price = f.minPriceBusiness();
        }
        List<String> free = new ArrayList<>();
        if (f.minPriceEconomy() != null) {
            free.add("эконом " + f.freeEconomy());
        }
        if (f.minPriceBusiness() != null) {
            free.add("бизнес " + f.freeBusiness());
        }
        JLabel priceLabel = new JLabel(price == null ? "Мест нет" : "от " + Money.format(price));
        priceLabel.setFont(Theme.semibold(15));
        JButton choose = Buttons.secondary("Выбрать");
        choose.setEnabled(price != null);
        choose.addActionListener(e -> openWizard(f));

        JPanel p = new JPanel(new MigLayout("insets 0, gap 16 0", "[right][]", "[][]"));
        p.setOpaque(false);
        p.add(priceLabel, "cell 0 0");
        p.add(muted("Свободно: " + String.join(", ", free)), "cell 0 1");
        p.add(choose, "cell 1 0, spany 2, aligny center");
        return p;
    }

    private void openWizard(FlightSearchResult flight) {
        if (BookingWizardDialog.open(SwingUtilities.getWindowAncestor(this), flight, user)) {
            search();
        }
    }

    private static JLabel muted(String text) {
        JLabel l = new JLabel(text);
        l.setFont(Theme.smallFont());
        l.setForeground(Theme.TEXT_MUTED);
        return l;
    }

    // 85 -> «1 ч 25 мин»
    private static String duration(int minutes) {
        int h = minutes / 60;
        int m = minutes % 60;
        return h == 0 ? m + " мин" : m == 0 ? h + " ч" : h + " ч " + m + " мин";
    }
}
