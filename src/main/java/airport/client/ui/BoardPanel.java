package airport.client.ui;

import airport.client.api.ApiClient;
import airport.client.api.UiAsync;
import airport.client.ui.theme.Buttons;
import airport.client.ui.theme.Card;
import airport.client.ui.theme.EmptyState;
import airport.client.ui.theme.Forms;
import airport.client.ui.theme.Icons;
import airport.client.ui.theme.PageHeader;
import airport.client.ui.theme.Theme;
import airport.client.ui.theme.UiScale;
import airport.common.dto.BoardRow;
import com.formdev.flatlaf.FlatClientProperties;
import com.google.gson.reflect.TypeToken;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextField;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;

// Табло вылетов и прилётов с выбором даты и автообновлением раз в 15 секунд.
public class BoardPanel extends JPanel {
    private static final String[] TYPES = {"DEPARTURES", "ARRIVALS"};

    private final JTabbedPane tabs = new JTabbedPane();
    private final View[] views = {new View(), new View()};
    private final JTextField dateField = Forms.placeholder(new JTextField(LocalDate.now().toString(), 8), "гггг-мм-дд");
    private final JButton refreshButton = Buttons.secondary("Обновить");
    private final JLabel statusLabel = new JLabel(" ");
    // Таймер живёт, пока панель в окне: addNotify запускает, removeNotify (dispose окна) останавливает.
    private final Timer timer = new Timer(15_000, e -> {
        if (isShowing()) {
            refresh(false);
        }
    });
    private boolean loading;

    public BoardPanel() {
        setLayout(new BorderLayout());
        setOpaque(false);
        JButton prev = Buttons.secondary("‹");
        JButton next = Buttons.secondary("›");
        JButton today = Buttons.secondary("Сегодня");
        prev.setToolTipText("Предыдущий день");
        next.setToolTipText("Следующий день");
        dateField.setToolTipText("Дата в формате гггг-мм-дд");
        refreshButton.setIcon(Icons.get("refresh", 16));
        statusLabel.setFont(Theme.smallFont());
        statusLabel.setForeground(Theme.TEXT_MUTED);
        PageHeader header = new PageHeader("Табло", "Вылеты и прилёты аэропорта Минск");
        header.addAction(statusLabel);
        header.addAction(prev);
        header.addAction(dateField);
        header.addAction(next);
        header.addAction(today);
        header.addAction(refreshButton);
        tabs.putClientProperty(FlatClientProperties.TABBED_PANE_SHOW_CONTENT_SEPARATOR, false);
        tabs.addTab("Вылеты", views[0]);
        tabs.addTab("Прилёты", views[1]);
        add(header, BorderLayout.NORTH);
        add(tabs, BorderLayout.CENTER);

        refreshButton.addActionListener(e -> refresh(true));
        dateField.addActionListener(e -> refresh(true));
        tabs.addChangeListener(e -> refresh(true));
        prev.addActionListener(e -> shiftDate(-1));
        next.addActionListener(e -> shiftDate(1));
        today.addActionListener(e -> {
            dateField.setText(LocalDate.now().toString());
            refresh(true);
        });

        refresh(true);
    }

    @Override
    public void addNotify() {
        super.addNotify();
        timer.start();
    }

    @Override
    public void removeNotify() {
        timer.stop();
        super.removeNotify();
    }

    private void shiftDate(int days) {
        try {
            dateField.setText(LocalDate.parse(dateField.getText().trim()).plusDays(days).toString());
        } catch (DateTimeParseException e) {
            dateField.setText(LocalDate.now().toString());
        }
        refresh(true);
    }

    // manual == true: ошибка показывается окном; автообновление пишет её в строку состояния.
    private void refresh(boolean manual) {
        if (loading) {
            return;
        }
        LocalDate date;
        try {
            date = LocalDate.parse(dateField.getText().trim());
        } catch (DateTimeParseException e) {
            statusLabel.setText("Дата должна быть в формате гггг-мм-дд");
            return;
        }
        int idx = tabs.getSelectedIndex();
        loading = true;
        refreshButton.setEnabled(false);
        String path = "/api/board?type=" + TYPES[idx] + "&date=" + ApiClient.enc(date.toString());
        UiAsync.run(this,
                () -> ApiClient.get().<List<BoardRow>>get(path, new TypeToken<List<BoardRow>>() { }.getType()),
                rows -> {
                    views[idx].show(rows);
                    statusLabel.setText(" ");
                },
                ex -> {
                    if (manual) {
                        javax.swing.JOptionPane.showMessageDialog(this, ex.getMessage(), "Ошибка",
                                javax.swing.JOptionPane.ERROR_MESSAGE);
                    }
                    statusLabel.setText(ex.getMessage());
                },
                () -> {
                    loading = false;
                    refreshButton.setEnabled(true);
                    if (tabs.getSelectedIndex() != idx) {
                        refresh(false);
                    }
                });
    }

    // Карточка с таблицей или пустое состояние.
    private static class View extends JPanel {
        private final BoardTable table = new BoardTable(false);
        private final CardLayout cards = new CardLayout();

        View() {
            setLayout(cards);
            setOpaque(false);
            setBorder(BorderFactory.createEmptyBorder(UiScale.px(12), 0, 0, 0));
            Card card = new Card();
            JScrollPane scroll = new JScrollPane(table);
            scroll.setBorder(BorderFactory.createEmptyBorder());
            card.setContent(scroll);
            add(card, "table");
            add(new EmptyState("board", "На эту дату рейсов нет. Выберите другую дату", null, null), "empty");
        }

        void show(List<BoardRow> rows) {
            table.setRows(rows);
            cards.show(this, rows.isEmpty() ? "empty" : "table");
        }
    }
}
