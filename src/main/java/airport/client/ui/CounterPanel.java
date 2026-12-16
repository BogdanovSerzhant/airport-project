package airport.client.ui;

import airport.client.api.ApiClient;
import airport.client.api.UiAsync;
import airport.client.ui.theme.Buttons;
import airport.client.ui.theme.Card;
import airport.client.ui.theme.EmptyState;
import airport.client.ui.theme.FlightStrip;
import airport.client.ui.theme.Forms;
import airport.client.ui.theme.ListPanel;
import airport.client.ui.theme.PageHeader;
import airport.client.ui.theme.StatusChip;
import airport.client.ui.theme.Tables;
import airport.client.ui.theme.Theme;
import airport.client.ui.theme.UiScale;
import airport.common.Times;
import airport.common.dto.BookingView;
import airport.common.dto.FareView;
import airport.common.dto.FlightDetails;
import com.google.gson.reflect.TypeToken;
import net.miginfocom.swing.MigLayout;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

// Общий каркас экранов агента: поиск брони (код, фамилия, паспорт), список найденных и карточка выбранной брони
// (полоса рейса, пассажир, тариф и норма багажа). Что показывать ниже, решает наследник.
abstract class CounterPanel extends JPanel {
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final String[] COLUMNS = {"Код брони", "Пассажир", "Рейс", "Вылет", "Статус"};

    private final JTextField queryField = Forms.placeholder(new JTextField(24), "Код брони, фамилия или паспорт");
    private final JButton searchButton = Buttons.primary("Найти");
    private final DefaultTableModel resultsModel = new DefaultTableModel(COLUMNS, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable resultsTable = new JTable(resultsModel);
    private final Card resultsCard = new Card();
    private final ListPanel content = new ListPanel(new MigLayout("insets 0, fillx, wrap 1, gap 0 16, hidemode 3", "[grow,fill]"));
    private final JPanel detail = new JPanel(new MigLayout("insets 0, fillx, wrap 1, gap 0 16", "[grow,fill]"));

    private List<BookingView> results = List.of();
    private String lastQuery;
    private int selectedId = -1;
    private boolean updatingSelection;

    CounterPanel(String title, String subtitle) {
        setLayout(new BorderLayout());
        setOpaque(false);
        add(new PageHeader(title, subtitle), BorderLayout.NORTH);

        JPanel searchRow = new JPanel(new MigLayout("insets 0, fillx, gap 8", "[grow,fill][]"));
        searchRow.setOpaque(false);
        searchRow.add(queryField);
        searchRow.add(searchButton);
        Card searchCard = new Card();
        searchCard.setContent(searchRow);

        Tables.style(resultsTable);
        resultsTable.setSelectionMode(javax.swing.ListSelectionModel.SINGLE_SELECTION);
        resultsTable.getColumnModel().getColumn(4).setCellRenderer(Tables.statusRenderer());
        JScrollPane tableScroll = new JScrollPane(resultsTable);
        tableScroll.setBorder(javax.swing.BorderFactory.createEmptyBorder());
        tableScroll.getViewport().setBackground(Theme.SURFACE);
        tableScroll.setPreferredSize(new Dimension(10, UiScale.px(32) * 5 + UiScale.px(36)));
        resultsCard.setContent(tableScroll);
        resultsCard.setVisible(false);

        detail.setOpaque(false);
        content.add(searchCard);
        content.add(resultsCard);
        content.add(detail);
        showEmpty("Найдите бронь по коду, фамилии или паспорту");
        add(content.scroll(), BorderLayout.CENTER);

        searchButton.addActionListener(e -> search());
        queryField.addActionListener(e -> search());
        resultsTable.getSelectionModel().addListSelectionListener(e -> {
            int row = resultsTable.getSelectedRow();
            if (!e.getValueIsAdjusting() && !updatingSelection && row >= 0) {
                select(results.get(row));
            }
        });
    }

    // Добавляет под карточкой пассажира разделы экрана. fare — тариф брони с рейса (норма багажа).
    protected abstract void buildSections(JPanel sections, BookingView booking, FareView fare);

    // Перечитывает бронь (статус, место) и перерисовывает экран; выбранная бронь остаётся выбранной.
    protected void reload() {
        runSearch(lastQuery, selectedId);
    }

    static JLabel muted(String text) {
        JLabel l = new JLabel(text);
        l.setFont(Theme.smallFont());
        l.setForeground(Theme.TEXT_MUTED);
        return l;
    }

    private void search() {
        String query = queryField.getText().trim();
        if (query.isEmpty()) {
            return;
        }
        runSearch(query, -1);
    }

    private void runSearch(String query, int keepId) {
        if (query == null) {
            return;
        }
        searchButton.setEnabled(false);
        UiAsync.run(this,
                () -> ApiClient.get().get("/api/bookings?query=" + ApiClient.enc(query),
                        new TypeToken<List<BookingView>>() { }.getType()),
                (List<BookingView> found) -> showResults(query, found, keepId),
                () -> searchButton.setEnabled(true));
    }

    private void showResults(String query, List<BookingView> found, int keepId) {
        lastQuery = query;
        results = found;
        resultsModel.setRowCount(0);
        for (BookingView b : found) {
            LocalDateTime dep = Times.parse(b.departureTime());
            resultsModel.addRow(new Object[]{b.pnr(), b.passengerName(), b.flightNumber() + " " + b.from() + " → "
                    + b.to(), dep.format(DATE) + " " + dep.format(CLOCK),
                    new StatusChip.Status(Labels.bookingStatusCode(b.status()), Labels.bookingStatus(b.status()))});
        }
        resultsCard.setVisible(found.size() > 1);
        if (found.isEmpty()) {
            selectedId = -1;
            showEmpty("Ничего не найдено по запросу «" + query + "»");
            return;
        }
        int index = 0;
        for (int i = 0; i < found.size(); i++) {
            if (found.get(i).id() == keepId) {
                index = i;
            }
        }
        updatingSelection = true;
        resultsTable.setRowSelectionInterval(index, index);
        updatingSelection = false;
        select(found.get(index));
    }

    private void select(BookingView b) {
        selectedId = b.id();
        UiAsync.run(this,
                () -> ApiClient.get().get("/api/flights/" + b.flightId(), FlightDetails.class),
                d -> {
                    if (b.id() == selectedId) {
                        FareView fare = d.fares().stream().filter(f -> f.code().equals(b.fareCode()))
                                .findFirst().orElse(null);
                        showBooking(b, fare);
                    }
                });
    }

    private void showEmpty(String text) {
        detail.removeAll();
        detail.add(new EmptyState("search", text, null, null), "growx, gaptop 40");
        detail.revalidate();
        detail.repaint();
    }

    private void showBooking(BookingView b, FareView fare) {
        detail.removeAll();
        detail.add(passengerCard(b, fare));
        buildSections(detail, b, fare);
        detail.revalidate();
        detail.repaint();
    }

    private Card passengerCard(BookingView b, FareView fare) {
        LocalDateTime dep = Times.parse(b.departureTime());
        LocalDateTime arr = Times.parse(b.arrivalTime());
        FlightStrip strip = new FlightStrip(dep.format(CLOCK), arr.format(CLOCK), b.from(), b.to(),
                b.flightNumber(), dep.format(DATE), Labels.bookingStatus(b.status()),
                Labels.bookingStatusCode(b.status()));
        strip.setCompact(true);

        JLabel name = new JLabel(b.passengerName());
        name.setFont(Theme.semibold(15));
        String allowance = fare == null ? "" : fare.checkedBags() == 0 ? "багаж не входит в тариф"
                : "норма: " + BaggageCard.places(fare.checkedBags()) + " до " + fare.bagMaxKg() + " кг";
        JPanel body = new JPanel(new MigLayout("insets 0, fillx, wrap 1, gap 0 4", "[grow,fill]"));
        body.setOpaque(false);
        body.add(strip);
        body.add(name, "gaptop 8");
        body.add(muted("Паспорт " + b.passport() + " · код брони " + b.pnr() + " · место "
                + (b.seatNumber() == null ? "не выбрано" : b.seatNumber())));
        body.add(muted("Тариф: " + Labels.fare(b.fareCode()) + (allowance.isEmpty() ? "" : " · " + allowance)));
        Card card = new Card();
        card.setContent(body);
        return card;
    }
}
