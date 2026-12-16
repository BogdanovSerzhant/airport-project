import airport.client.api.ApiClient;
import airport.client.ui.LoginFrame;
import airport.client.ui.MainFrame;
import airport.client.ui.theme.Motion;
import airport.client.ui.theme.StatusChip;
import airport.client.ui.theme.Theme;
import airport.common.dto.BookingView;
import airport.common.dto.GateFlight;
import airport.common.dto.LoginRequest;
import airport.common.dto.LoginResponse;
import com.formdev.flatlaf.FlatClientProperties;
import com.formdev.flatlaf.FlatLightLaf;
import com.google.gson.reflect.TypeToken;

import javax.imageio.ImageIO;
import javax.swing.AbstractButton;
import javax.swing.CellRendererPane;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JRootPane;
import javax.swing.JScrollBar;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTextField;
import javax.swing.JViewport;
import javax.swing.RepaintManager;
import javax.swing.RootPaneContainer;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Frame;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Predicate;

// Проверка «всё помещается на экран» (Task 15.5). Утилита разработчика, в репозиторий не входит.
//
// Запуск (сервер должен работать: scripts/run-server.sh --reset-demo):
//   mvn -q compile dependency:build-classpath -Dmdep.outputFile=target/cp.txt
//   java -cp "target/classes:$(cat target/cp.txt)" tools/layout-audit/LayoutAudit.java [A|D]
// Без аргумента запускает обе конфигурации (A 1366×768 и D 1024×700, uiScale 1.0), каждую в своём процессе (flatlaf.uiScale читается один раз
// при FlatLightLaf.setup()). На Windows разделитель classpath — «;».
//
// Окно на экране может быть меньше нужного размера (macOS ограничивает окна размером монитора), поэтому
// корневая панель окна раскладывается в размере конфигурации вручную; проверка и снимок PNG делаются
// в той же задаче EDT, до любых событий изменения размера от системы.
public class LayoutAudit {
    record Cfg(String name, int width, int height, double scale) {
    }

    static final Cfg[] CONFIGS = {
            new Cfg("A", 1366, 768, 1.0),
            new Cfg("D", 1024, 700, 1.0),
    };
    static final Path OUT = Path.of(System.getProperty("os.name").startsWith("Windows")
            ? System.getProperty("java.io.tmpdir") : "/tmp", "fit");
    static final int WAIT = 900;

    static Cfg cfg;
    static final List<String> violations = new ArrayList<>();
    static final List<String> screens = new ArrayList<>();
    static final List<String> errors = Collections.synchronizedList(new ArrayList<>());
    static final Set<Window> seen = Collections.newSetFromMap(new IdentityHashMap<>());

    public static void main(String[] args) throws Exception {
        if (args.length == 0) {
            runAll();
            return;
        }
        for (Cfg c : CONFIGS) {
            if (c.name().equals(args[0])) {
                cfg = c;
            }
        }
        if (cfg == null) {
            throw new IllegalArgumentException("Конфигурация A или D");
        }
        try {
            runConfig();
        } catch (Exception e) {
            e.printStackTrace();
            System.exit(1);
        }
    }

    // ---- запуск всех конфигураций ----

    static void runAll() throws Exception {
        String java = ProcessHandle.current().info().command().orElse("java");
        String source = System.getProperty("jdk.launcher.sourcefile",
                "tools/layout-audit/LayoutAudit.java");
        StringBuilder summary = new StringBuilder();
        int total = 0;
        for (Cfg c : CONFIGS) {
            Process p = new ProcessBuilder(java, "-Djava.awt.headless=false", "-Dapple.awt.UIElement=true",
                    "-cp", System.getProperty("java.class.path"), source, c.name()).inheritIO().start();
            int exit = p.waitFor();
            Path result = OUT.resolve(c.name()).resolve("summary.txt");
            String line = Files.exists(result) ? Files.readString(result).trim() : "нет результата";
            summary.append(c.name()).append(" (").append(c.width()).append('×').append(c.height())
                    .append(", uiScale ").append(c.scale()).append("): ").append(line)
                    .append(exit == 0 ? "" : ", код выхода " + exit).append('\n');
            Path v = OUT.resolve(c.name()).resolve("violations.txt");
            if (Files.exists(v)) {
                total += (int) Files.readAllLines(v).stream().filter(s -> !s.isBlank()).count();
            }
        }
        System.out.println();
        System.out.println("==== ИТОГ ====");
        System.out.print(summary);
        System.out.println("Всего нарушений: " + total);
        System.out.println("PNG: " + OUT.toAbsolutePath() + "/<конфигурация>/<экран>.png");
    }

    // ---- одна конфигурация ----

    static void runConfig() throws Exception {
        System.setProperty("flatlaf.uiScale", String.valueOf(cfg.scale()));
        Theme.preSetup();
        FlatLightLaf.setup();
        Theme.install();
        Motion.setEnabled(false);
        Path dir = OUT.resolve(cfg.name());
        Files.createDirectories(dir);
        try (var files = Files.list(dir)) {
            for (Path f : files.toList()) {
                Files.delete(f);
            }
        }
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            errors.add(t.getName() + ": " + e);
            e.printStackTrace();
        });
        System.out.println("== Конфигурация " + cfg.name() + ": " + cfg.width() + "×" + cfg.height()
                + ", uiScale " + cfg.scale());

        loginScreens();
        guest();
        passenger();
        LoginResponse agent = login("agent", "agent1234");
        airportRole("agent", agent, true);
        LoginResponse admin = login("admin", "admin123");
        airportRole("admin", admin, false);

        finish(dir);
    }

    static void finish(Path dir) throws IOException {
        Files.write(dir.resolve("violations.txt"), violations);
        String summary = "экранов " + screens.size() + ", нарушений " + violations.size()
                + ", исключений " + errors.size();
        Files.writeString(dir.resolve("summary.txt"), summary);
        System.out.println("== " + cfg.name() + ": " + summary);
        for (String e : errors) {
            System.out.println("ИСКЛЮЧЕНИЕ: " + e);
        }
        System.exit(0);
    }

    // ---- сценарии ----

    static void loginScreens() throws Exception {
        LoginFrame lf = edt(() -> {
            LoginFrame f = new LoginFrame(null);
            f.setVisible(true);
            return f;
        });
        seen.add(lf);
        pause();
        auditWindow("login", lf, lf.getSize());
        edt(() -> {
            lf.dispose();
            return null;
        });
    }

    static void guest() throws Exception {
        ApiClient.get().setToken(null);
        MainFrame f = openMain(null);
        searchWithResults(f);
        auditMain("guest-search", f);
        showCard(f, "board");
        auditMain("guest-board", f);
        close(f);
    }

    static void passenger() throws Exception {
        LoginResponse user = login("ivanov", "pass1234");
        MainFrame f = openMain(user);
        searchWithResults(f);
        auditMain("passenger-search", f);
        showCard(f, "trips");
        auditMain("passenger-trips", f);
        showCard(f, "board");
        auditMain("passenger-board", f);

        showCard(f, "search");
        click(f, "Выбрать");
        Window wizard = nextDialog();
        pause();
        auditDialog("wizard-fare", wizard);
        clickNow(wizard, "Далее");
        click(wizard, "Выбрать на схеме");
        Window seats = nextDialog();
        pause();
        selectSeat(seats);
        auditDialog("seatmap", seats);
        dispose(seats);
        dispose(wizard);
        close(f);
    }

    static void airportRole(String role, LoginResponse user, boolean dialogs) throws Exception {
        MainFrame f = openMain(user);
        auditMain(role + "-board", f);
        searchWithResults(f);
        auditMain(role + "-search", f);
        String confirmed = pnr("CONFIRMED", true);
        String checkedIn = pnr("CHECKED_IN", false);

        showCard(f, "counter");
        counterQuery(f, airport.server.database.SeedData.demoPassport(1));
        auditMain(role + "-counter-list", f);
        counterQuery(f, confirmed);
        auditMain(role + "-counter-checkin", f);
        counterQuery(f, checkedIn);
        auditMain(role + "-counter-registered", f);
        setText(f, "Вес, кг", "35");
        pause();
        pause();
        auditMain(role + "-counter-bag-quote", f);
        if (dialogs) {
            click(f, "Посадочный талон");
            Window pass = nextDialog();
            auditDialog("boarding-pass", pass);
            dispose(pass);
        }
        setText(f, "Вес, кг", "");

        showCard(f, "bagdrop");
        counterQuery(f, confirmed);
        auditMain(role + "-bagdrop-confirmed", f);
        counterQuery(f, checkedIn);
        setText(f, "Вес, кг", "35");
        pause();
        pause();
        auditMain(role + "-bagdrop-quote", f);
        setText(f, "Вес, кг", "");

        showCard(f, "gate");
        selectGateFlight(f, "BOARDING");
        auditMain(role + "-gate-boarding", f);
        edt(() -> {
            JTextField code = find(f, JTextField.class, t -> "Код посадочного талона".equals(
                    t.getClientProperty(FlatClientProperties.PLACEHOLDER_TEXT)));
            code.setText("ZZZZ0000");
            code.postActionEvent();
            return null;
        });
        pause();
        auditMain(role + "-gate-scan-error", f);
        if (selectGateFlight(f, "SCHEDULED")) {
            auditMain(role + "-gate-scheduled", f);
        }
        if ("admin".equals(role)) {
            showCard(f, "flights");
            pause();
            auditMain(role + "-flights", f);
            click(f, "Создать");
            Window form = nextDialog();
            auditDialog(role + "-flight-form", form);
            dispose(form);
        }
        close(f);
    }

    // Бронь на рейс B2 761 (стойки открыты) в нужном статусе.
    // Поиск ограничен 100 строками, поэтому перебираются паспорта тестовых пассажиров.
    static String pnr(String status, boolean needCheckIn) {
        for (int i = 1; i <= 120; i++) {
            List<BookingView> found = ApiClient.get().get("/api/bookings?query="
                    + ApiClient.enc(airport.server.database.SeedData.demoPassport(i)),
                    new TypeToken<List<BookingView>>() { }.getType());
            for (BookingView b : found) {
                if ("B2 761".equals(b.flightNumber()) && status.equals(b.status())
                        && (!needCheckIn || b.checkInAvailable())) {
                    return b.pnr();
                }
            }
        }
        throw new IllegalStateException("Нет брони B2 761 в статусе " + status + " — запустите сервер с --reset-demo");
    }

    static void searchWithResults(MainFrame f) throws Exception {
        showCard(f, "search");
        edt(() -> {
            find(f, javax.swing.JCheckBox.class, c -> "±3 дня".equals(c.getText())).setSelected(true);
            return null;
        });
        clickNow(f, "Найти");
        pause();
        pause();
    }

    static void counterQuery(MainFrame f, String query) throws Exception {
        setText(f, "Код брони, фамилия или паспорт", query);
        clickNow(f, "Найти");
        pause();
        pause();
    }

    static boolean selectGateFlight(MainFrame f, String status) throws Exception {
        pause();
        boolean ok = edt(() -> {
            @SuppressWarnings("unchecked")
            JComboBox<GateFlight> box = find(f, JComboBox.class, b -> b.getItemCount() > 0
                    && b.getItemAt(0) instanceof GateFlight);
            if (box == null) {
                return false;
            }
            for (int i = 0; i < box.getItemCount(); i++) {
                if (status.equals(box.getItemAt(i).status())) {
                    box.setSelectedIndex(i);
                    return true;
                }
            }
            return false;
        });
        pause();
        return ok;
    }

    static void selectSeat(Window seats) throws Exception {
        edt(() -> {
            Object dialog = seats;
            Object canvas = field(dialog, "canvas");
            List<?> list = (List<?>) field(canvas, "seats");
            Method selectable = dialog.getClass().getDeclaredMethod("selectable", airport.common.dto.SeatDto.class);
            selectable.setAccessible(true);
            int pick = -1;
            for (int i = 0; i < list.size(); i++) {
                airport.common.dto.SeatDto s = (airport.common.dto.SeatDto) list.get(i);
                if ((boolean) selectable.invoke(dialog, s) && (pick < 0 || s.exitRow())) {
                    pick = i;
                    if (s.exitRow()) {
                        break;
                    }
                }
            }
            if (pick >= 0) {
                Method select = canvas.getClass().getDeclaredMethod("select", int.class);
                select.setAccessible(true);
                select.invoke(canvas, pick);
            }
            return null;
        });
    }

    // ---- окна ----

    static LoginResponse login(String user, String password) {
        LoginResponse r = ApiClient.get().post("/api/auth/login", new LoginRequest(user, password), LoginResponse.class);
        ApiClient.get().setToken(r.token());
        return r;
    }

    static MainFrame openMain(LoginResponse user) throws Exception {
        MainFrame f = edt(() -> {
            MainFrame m = new MainFrame(user);
            m.setVisible(true);
            return m;
        });
        seen.add(f);
        pause();
        pause();
        checkGeometry((user == null ? "guest" : user.username()) + "-frame", f);
        return f;
    }

    static void showCard(MainFrame f, String card) throws Exception {
        edt(() -> {
            f.showCard(card);
            return null;
        });
        pause();
    }

    static void close(Window w) throws Exception {
        dispose(w);
    }

    static void dispose(Window w) throws Exception {
        edt(() -> {
            w.dispose();
            return null;
        });
        pause();
    }

    // Ждёт новое показанное окно (диалог открывается модально, поэтому нажатие — через invokeLater).
    static Window nextDialog() throws Exception {
        for (int i = 0; i < 100; i++) {
            Thread.sleep(100);
            Window w = edt(() -> {
                for (Window x : Window.getWindows()) {
                    if (x.isShowing() && !seen.contains(x)) {
                        return x;
                    }
                }
                return null;
            });
            if (w != null) {
                seen.add(w);
                Thread.sleep(400);
                return w;
            }
        }
        throw new IllegalStateException("Диалог не открылся");
    }

    // Нажатие, которое может открыть модальный диалог.
    static void click(Container root, String text) throws Exception {
        AbstractButton b = edt(() -> find(root, AbstractButton.class, x -> text.equals(x.getText()) && x.isEnabled()));
        if (b == null) {
            throw new IllegalStateException("Нет кнопки «" + text + "»");
        }
        SwingUtilities.invokeLater(b::doClick);
    }

    static void clickNow(Container root, String text) throws Exception {
        edt(() -> {
            AbstractButton b = find(root, AbstractButton.class, x -> text.equals(x.getText()) && x.isEnabled());
            if (b == null) {
                throw new IllegalStateException("Нет кнопки «" + text + "»");
            }
            b.doClick();
            return null;
        });
        pause();
    }

    static void setText(Container root, String placeholder, String text) throws Exception {
        edt(() -> {
            JTextField t = find(root, JTextField.class, x -> x.isShowing()
                    && placeholder.equals(x.getClientProperty(FlatClientProperties.PLACEHOLDER_TEXT)));
            if (t == null) {
                throw new IllegalStateException("Нет поля «" + placeholder + "»");
            }
            t.setText(text);
            return null;
        });
    }

    static <T> T find(Container root, Class<T> type, Predicate<T> p) {
        for (Component c : root.getComponents()) {
            if (type.isInstance(c) && c.isShowing() && p.test(type.cast(c))) {
                return type.cast(c);
            }
            if (c instanceof Container k) {
                T t = find(k, type, p);
                if (t != null) {
                    return t;
                }
            }
        }
        return null;
    }

    static Object field(Object o, String name) throws ReflectiveOperationException {
        for (Class<?> c = o.getClass(); c != null; c = c.getSuperclass()) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                return f.get(o);
            } catch (NoSuchFieldException ignored) {
                // ищем выше по иерархии
            }
        }
        throw new NoSuchFieldException(name);
    }

    // ---- проверка ----

    static void auditMain(String screen, MainFrame f) throws Exception {
        pause();
        auditWindow(screen, f, new Dimension(cfg.width(), cfg.height()));
    }

    // Диалог проверяется в начальном размере для экрана конфигурации: размер, который ему дал бы
    // Dialogs.fitToScreen на таком экране (JOptionPane — pack()).
    static void auditDialog(String screen, Window w) throws Exception {
        pause();
        checkGeometry(screen, w);
        Rectangle screenRect = new Rectangle(0, 0, cfg.width(), cfg.height());
        Dimension size = edt(() -> {
            if (w instanceof JDialog d && isOptionPane(d)) {
                w.pack();
            } else if (w instanceof JDialog d && fitMethod() != null) {
                fitMethod().invoke(null, d, screenRect);
            }
            return w.getSize();
        });
        auditWindow(screen, w, size);
    }

    static boolean isOptionPane(JDialog d) {
        return d.getContentPane().getComponentCount() > 0 && d.getContentPane().getComponent(0) instanceof JOptionPane;
    }

    static Method fitMethod() {
        try {
            return Class.forName("airport.client.ui.theme.Dialogs").getMethod("fitToScreen", JDialog.class,
                    Rectangle.class);
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }

    static void auditWindow(String screen, Window w, Dimension size) throws Exception {
        screens.add(screen);
        List<String> found = edt(() -> {
            List<String> out = new ArrayList<>();
            if (size.width > cfg.width() || size.height > cfg.height()) {
                out.add(screen + " / окно / " + size.width + "×" + size.height + " / больше экрана "
                        + cfg.width() + "×" + cfg.height());
            }
            JRootPane root = ((RootPaneContainer) w).getRootPane();
            Insets in = w.getInsets();
            int rw = Math.min(size.width, cfg.width()) - in.left - in.right;
            int rh = Math.min(size.height, cfg.height()) - in.top - in.bottom;
            layout(root, rw, rh);
            Set<String> lines = new LinkedHashSet<>();
            walk(root, root, screen, lines);
            out.addAll(lines);
            snapshot(root, OUT.resolve(cfg.name()).resolve(screen + ".png"));
            // Вернуть настоящую раскладку окна (корневая панель под заголовком, размер окна).
            w.invalidate();
            w.validate();
            root.repaint();
            return out;
        });
        violations.addAll(found);
        System.out.println(screen + ": " + (found.isEmpty() ? "OK" : found.size() + " нарушений"));
        for (String v : found) {
            System.out.println("  " + v);
        }
    }

    // Раскладка корневой панели в заданном размере до устойчивого состояния (отложенные revalidate тоже).
    static void layout(JRootPane root, int w, int h) {
        for (int i = 0; i < 4; i++) {
            root.setBounds(0, 0, w, h);
            invalidateAll(root);
            root.validate();
            RepaintManager.currentManager(root).validateInvalidComponents();
        }
        root.setBounds(0, 0, w, h);
        root.validate();
    }

    static void invalidateAll(Component c) {
        c.invalidate();
        if (c instanceof Container k) {
            for (Component child : k.getComponents()) {
                invalidateAll(child);
            }
        }
    }

    static void walk(Container root, Component c, String screen, Set<String> out) {
        if (!c.isVisible()) {
            return;
        }
        // Кнопки заголовка окна FlatLaf на Windows ниже своей «обычной» высоты и не относятся к экрану.
        for (Component p = c; p != null; p = p.getParent()) {
            if (p.getClass().getName().contains("FlatTitlePane")) {
                return;
            }
        }
        if (checked(c)) {
            check(root, c, screen, out);
        }
        if (c instanceof JComboBox || c instanceof JScrollBar || c instanceof JSpinner
                || c instanceof CellRendererPane || c instanceof JTextComponent) {
            return;
        }
        if (c instanceof Container k) {
            for (Component child : k.getComponents()) {
                walk(root, child, screen, out);
            }
        }
    }

    static boolean checked(Component c) {
        return c instanceof AbstractButton || c instanceof JTextComponent || c instanceof JComboBox
                || c instanceof StatusChip
                || (c instanceof JLabel l && l.getText() != null && !l.getText().isBlank());
    }

    static void check(Container root, Component c, String screen, Set<String> out) {
        String who = screen + " / " + describe(c) + " / ";
        int w = c.getWidth();
        int h = c.getHeight();
        if (w == 0 || h == 0) {
            out.add(who + "нулевой размер " + w + "×" + h);
            return;
        }
        Dimension pref = c.getPreferredSize();
        if (w < pref.width) {
            out.add(who + "ширина " + w + " < предпочтительной " + pref.width);
        }
        if (h < pref.height) {
            out.add(who + "высота " + h + " < предпочтительной " + pref.height);
        }
        Rectangle r = new Rectangle(0, 0, w, h);
        Component cur = c;
        while (cur != root && cur.getParent() != null) {
            Container parent = cur.getParent();
            r.translate(cur.getX(), cur.getY());
            if (r.x < 0 || r.x + r.width > parent.getWidth()) {
                out.add(who + "выходит за край " + (parent instanceof JViewport ? "прокрутки" : parent == root
                        ? "окна" : parent.getClass().getSimpleName()) + " по горизонтали (x " + r.x + ".." + (r.x + r.width)
                        + ", ширина " + parent.getWidth() + ")");
                return;
            }
            boolean vScroll = parent instanceof JViewport && parent.getParent() instanceof JScrollPane sp
                    && sp.getVerticalScrollBarPolicy() != JScrollPane.VERTICAL_SCROLLBAR_NEVER;
            if (vScroll) {
                if (r.height > parent.getHeight()) {
                    out.add(who + "выше видимой части прокрутки (" + r.height + " > " + parent.getHeight() + ")");
                    return;
                }
                r = new Rectangle(r.x, 0, r.width, parent.getHeight());
            } else if (r.y < 0 || r.y + r.height > parent.getHeight()) {
                out.add(who + "выходит за край " + (parent == root ? "окна" : parent.getClass().getSimpleName())
                        + " по вертикали (y " + r.y + ".." + (r.y + r.height) + ", высота " + parent.getHeight() + ")");
                return;
            }
            cur = parent;
        }
    }

    static String describe(Component c) {
        String text = c instanceof AbstractButton b ? b.getText()
                : c instanceof JLabel l ? l.getText()
                : c instanceof JTextComponent t ? (t.getText().isEmpty()
                ? String.valueOf(((JComponent) t).getClientProperty(FlatClientProperties.PLACEHOLDER_TEXT)) : t.getText())
                : c instanceof JComboBox<?> b ? String.valueOf(b.getSelectedItem())
                : c instanceof StatusChip ? String.valueOf(c instanceof JComponent j ? j.getToolTipText() : "")
                : "";
        if (text == null || text.isEmpty()) {
            text = c instanceof AbstractButton b && b.getToolTipText() != null ? "[" + b.getToolTipText() + "]" : "";
        }
        text = text.replaceAll("<[^>]+>", " ").replaceAll("\\s+", " ").trim();
        if (text.length() > 60) {
            text = text.substring(0, 57) + "…";
        }
        return c.getClass().getSimpleName().isEmpty() ? c.getClass().getSuperclass().getSimpleName() + " «" + text + "»"
                : c.getClass().getSimpleName() + " «" + text + "»";
    }

    static void snapshot(JRootPane root, Path file) {
        BufferedImage img = new BufferedImage(Math.max(1, root.getWidth()), Math.max(1, root.getHeight()),
                BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        root.paint(g);
        g.dispose();
        try {
            ImageIO.write(img, "png", file.toFile());
        } catch (IOException e) {
            errors.add("PNG " + file + ": " + e);
        }
    }

    // ---- окно на экране: заголовок окна и устаревшие пиксели ----

    // Корневая панель реального окна начинается под заголовком окна (insets) и занимает всё остальное:
    // ничего не прячется под строкой заголовка.
    static void checkGeometry(String screen, Window w) throws Exception {
        List<String> found = edt(() -> {
            List<String> out = new ArrayList<>();
            JRootPane root = ((RootPaneContainer) w).getRootPane();
            Insets in = w.getInsets();
            Rectangle expected = new Rectangle(in.left, in.top, w.getWidth() - in.left - in.right,
                    w.getHeight() - in.top - in.bottom);
            if (!root.getBounds().equals(expected)) {
                out.add(screen + " / окно / " + root.getBounds() + " / корневая панель не совпадает с областью под "
                        + "заголовком окна " + expected);
            }
            if (w.isShowing() && root.isShowing() && root.getLocationOnScreen().y < w.getLocationOnScreen().y + in.top) {
                out.add(screen + " / окно / / содержимое заходит под заголовок окна");
            }
            return out;
        });
        report(screen + " (геометрия окна)", found);
    }

    static void report(String screen, List<String> found) {
        violations.addAll(found);
        if (!found.isEmpty()) {
            System.out.println(screen + ": " + found.size() + " нарушений");
            for (String v : found) {
                System.out.println("  " + v);
            }
        }
    }

    // ---- служебное ----

    static void pause() throws Exception {
        Thread.sleep(WAIT);
        edt(() -> null);
    }

    static <T> T edt(Callable<T> call) throws Exception {
        AtomicReference<T> result = new AtomicReference<>();
        AtomicReference<Exception> error = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            try {
                result.set(call.call());
            } catch (Exception e) {
                error.set(e);
            }
        });
        if (error.get() != null) {
            throw error.get();
        }
        return result.get();
    }
}
