package airport.client.ui;

import airport.client.api.ApiClient;
import airport.client.api.UiAsync;
import airport.common.dto.BoardRow;
import com.google.gson.reflect.TypeToken;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;

// Табло вылетов и прилётов с выбором даты и автообновлением раз в 15 секунд.
public class BoardPanel extends JPanel {
    private static final String[] TYPES = {"DEPARTURES", "ARRIVALS"};

    private final JTabbedPane tabs = new JTabbedPane();
    private final View[] views = {new View(), new View()};
    private final JTextField dateField = new JTextField(LocalDate.now().toString(), 9);
    private final JButton refreshButton = new JButton("Обновить");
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
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 8));
        JButton prev = new JButton("<");
        JButton next = new JButton(">");
        JButton today = new JButton("Сегодня");
        top.add(new JLabel("Дата (гггг-мм-дд):"));
        top.add(prev);
        top.add(dateField);
        top.add(next);
        top.add(today);
        top.add(refreshButton);
        top.add(statusLabel);
        tabs.addTab("Вылеты", views[0]);
        tabs.addTab("Прилёты", views[1]);
        add(top, BorderLayout.NORTH);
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

    // Таблица или надпись «Рейсов нет».
    private static class View extends JPanel {
        private final BoardTable table = new BoardTable(false);
        private final CardLayout cards = new CardLayout();

        View() {
            setLayout(cards);
            JLabel empty = new JLabel("Рейсов нет", SwingConstants.CENTER);
            empty.setFont(new Font("Arial", Font.PLAIN, 18));
            JScrollPane scroll = new JScrollPane(table);
            scroll.setBorder(BorderFactory.createEmptyBorder());
            add(scroll, "table");
            add(empty, "empty");
        }

        void show(List<BoardRow> rows) {
            table.setRows(rows);
            cards.show(this, rows.isEmpty() ? "empty" : "table");
        }
    }
}
