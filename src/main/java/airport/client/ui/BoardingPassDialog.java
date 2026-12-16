package airport.client.ui;

import airport.client.ui.theme.Buttons;
import airport.client.ui.theme.Card;
import airport.client.ui.theme.FlightStrip;
import airport.client.ui.theme.Theme;
import airport.client.ui.theme.UiScale;
import airport.common.Times;
import airport.common.dto.BoardingPassDto;
import net.miginfocom.swing.MigLayout;

import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

// Посадочный талон: карточка с данными рейса и кодом талона; сохранение карточки в PNG.
public class BoardingPassDialog extends JDialog {
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final int EXPORT_SCALE = 2;

    private final BoardingPassDto pass;
    private final Card card;

    private BoardingPassDialog(Window owner, BoardingPassDto pass) {
        super(owner, "Посадочный талон", ModalityType.APPLICATION_MODAL);
        this.pass = pass;
        this.card = buildCard(pass);

        int pad = UiScale.px(Theme.PAD_PAGE);
        JPanel root = new JPanel(new MigLayout("insets 0, fill, wrap 1, gap 0 16", "[grow,fill]", "[][]"));
        root.setBorder(BorderFactory.createEmptyBorder(pad, pad, pad, pad));
        JButton save = Buttons.primary("Сохранить как PNG");
        JButton close = Buttons.secondary("Закрыть");
        save.addActionListener(e -> savePng());
        close.addActionListener(e -> dispose());
        JPanel buttons = new JPanel(new MigLayout("insets 0, gap 8", "push[][]"));
        buttons.setOpaque(false);
        buttons.add(close);
        buttons.add(save);
        root.add(card, "growx");
        root.add(buttons);
        setContentPane(root);
        getRootPane().setDefaultButton(save);
        pack();
        setMinimumSize(new Dimension(UiScale.px(640), getHeight()));
        setSize(Math.max(getWidth(), UiScale.px(640)), getHeight());
        setLocationRelativeTo(owner);
    }

    public static void show(Window owner, BoardingPassDto pass) {
        new BoardingPassDialog(owner, pass).setVisible(true);
    }

    // Карточка талона; она же рисуется в PNG.
    static Card buildCard(BoardingPassDto p) {
        LocalDateTime dep = Times.parse(p.date());
        LocalDateTime arr = Times.parse(p.arrivalTime());
        FlightStrip strip = new FlightStrip(dep.format(CLOCK), arr.format(CLOCK), p.from(), p.to(),
                p.flightNumber(), dep.format(DATE), null, null);
        strip.setCompact(true);

        JPanel grid = new JPanel(new MigLayout("insets 0, fillx, wrap 4, gap 16 12",
                "[grow,fill][grow,fill][grow,fill][grow,fill]"));
        grid.setOpaque(false);
        grid.add(field("Пассажир", p.passengerName(), 15), "span 4");
        grid.add(field("Рейс", p.flightNumber(), 15));
        grid.add(field("Дата", dep.format(DATE), 15));
        grid.add(field("Посадка до", Times.parse(p.boardingTime()).format(CLOCK), 15));
        grid.add(field("Выход", p.gate() == null ? "Уточняется" : p.gate(), 15));
        grid.add(field("Место", p.seat(), 15));
        grid.add(field("Класс", Labels.cabin(p.cabinClass()), 15));
        grid.add(field("Ручная кладь", p.carryOnKg() + " кг", 15), "span 2");
        grid.add(field("Код талона", p.boardingPassCode(), 28), "span 3");
        grid.add(field("Код брони", p.pnr(), 15));

        JPanel body = new JPanel(new MigLayout("insets 0, fillx, wrap 1, gap 0 12", "[grow,fill]"));
        body.setOpaque(false);
        JLabel title = new JLabel("ПОСАДОЧНЫЙ ТАЛОН");
        title.setFont(Theme.semibold(12));
        title.setForeground(Theme.WARM);
        body.add(title);
        body.add(strip);
        body.add(new Divider());
        body.add(grid, "gaptop 4");
        if (p.needBagDrop()) {
            body.add(new Note("Сдайте багаж на стойке Baggage Drop"), "gaptop 4");
        }
        Card card = new Card();
        card.setContent(body);
        return card;
    }

    private static JPanel field(String caption, String value, int size) {
        JPanel f = new JPanel(new MigLayout("insets 0, wrap 1, gap 0 2", "[grow,fill]"));
        f.setOpaque(false);
        JLabel c = new JLabel(caption);
        c.setFont(Theme.smallFont());
        c.setForeground(Theme.TEXT_MUTED);
        JLabel v = new JLabel(value);
        v.setFont(Theme.semibold(size));
        f.add(c);
        f.add(v);
        return f;
    }

    private void savePng() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Сохранить посадочный талон");
        chooser.setFileFilter(new FileNameExtensionFilter("Изображение PNG", "png"));
        chooser.setSelectedFile(new File("boarding-" + pass.pnr() + ".png"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        Path path = chooser.getSelectedFile().toPath();
        if (!path.getFileName().toString().toLowerCase().endsWith(".png")) {
            path = path.resolveSibling(path.getFileName() + ".png");
        }
        if (Files.exists(path) && JOptionPane.showConfirmDialog(this, "Файл уже существует. Заменить?",
                "Сохранение", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            renderPng(card, path);
            JOptionPane.showMessageDialog(this, "Талон сохранён: " + path, "Сохранение",
                    JOptionPane.INFORMATION_MESSAGE);
        } catch (IOException e) {
            JOptionPane.showMessageDialog(this, "Не удалось сохранить файл", "Ошибка", JOptionPane.ERROR_MESSAGE);
        }
    }

    // Рисует компонент в PNG с удвоенным разрешением. Если компонент ещё не показан — раскладывает его сам.
    static void renderPng(JComponent component, Path path) throws IOException {
        if (!component.isShowing()) {
            if (component.getWidth() == 0 || component.getHeight() == 0) {
                component.setSize(component.getPreferredSize());
            }
            layoutAll(component);
        }
        BufferedImage image = new BufferedImage(component.getWidth() * EXPORT_SCALE,
                component.getHeight() * EXPORT_SCALE, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setColor(Theme.CANVAS);
        g.fillRect(0, 0, image.getWidth(), image.getHeight());
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.scale(EXPORT_SCALE, EXPORT_SCALE);
        component.paint(g);
        g.dispose();
        if (!ImageIO.write(image, "png", path.toFile())) {
            throw new IOException("PNG не поддерживается");
        }
    }

    private static void layoutAll(Component c) {
        c.doLayout();
        if (c instanceof Container container) {
            for (Component child : container.getComponents()) {
                layoutAll(child);
            }
        }
    }

    // Тонкая линия-разделитель.
    private static class Divider extends JComponent {
        @Override
        public Dimension getPreferredSize() {
            return new Dimension(1, Math.max(1, UiScale.px(1)));
        }

        @Override
        protected void paintComponent(Graphics g) {
            g.setColor(Theme.BORDER);
            g.fillRect(0, 0, getWidth(), getHeight());
        }
    }

    // Заметка на тёплой плашке (багаж).
    private static class Note extends JPanel {
        Note(String text) {
            super(new MigLayout("insets 8 12 8 12, fillx", "[grow,fill]"));
            setOpaque(false);
            JLabel l = new JLabel(text);
            l.setFont(Theme.semibold(13));
            l.setForeground(new Color(0x9A3F1F));
            add(l);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(Theme.WARM_SOFT);
            float arc = UiScale.px(Theme.ARC_CONTROL);
            g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), arc, arc));
            g2.dispose();
        }
    }
}
