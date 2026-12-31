package app.punchplay.ui;

import app.punchplay.data.Book;
import app.punchplay.fuel.Form;
import app.punchplay.fuel.Mileage;
import app.punchplay.fuel.MonthReport;
import app.punchplay.fuel.Refuel;
import app.punchplay.ui.PhoneModel.Do;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;

/** The phone app, upright: 720 wide and as high as the phone. The same car, figures and look as on the stereo. */
public final class PhoneScreens {
    public static final float W = 720;
    private static final float X = 24, IN = W - 48;
    private static final String[] TABS = {"Home", "Petrol", "Trips", "Papers"}, ICONS = {"home", "pump", "car", "paper"}, TANK = {"E", "", "½", "", "F"};

    abstract static class Page { abstract void draw(); }
    public final Ui ui = new Ui();
    private final PhoneModel m;
    private final Deque<Page> open = new ArrayDeque<>();
    private int tab;
    private float h, top, bottom, y;
    private YearMonth month;
    private String[] question;
    private Runnable yes;

    public PhoneScreens(PhoneModel m) { this.m = m; }

    public boolean night() { String t = m.book.get("phone theme", "auto"); return t.equals("night") || t.equals("auto") && m.night; }
    /** False on the first page. */
    public boolean back() {
        if (question != null) { question = null; return true; }
        if (!open.isEmpty()) { open.pop(); ui.newPage(); return true; }
        if (tab != 0) { tab = 0; ui.newPage(); return true; }
        return false;
    }
    private void open(Page p) { open.push(p); ui.newPage(); }
    public boolean pairing() { return !open.isEmpty() && open.peek() instanceof Pair; }
    public void add() { open.clear(); question = null; open(new Add(null)); }
    private void ask(String title, String text, String act, Runnable go) { question = new String[] {title, text, act}; yes = go; }
    public int every() { return m.said() != null || m.syncing || m.looking || m.percent >= 0 ? 400 : 30000; }

    /** h: how high the phone is. top and bottom: what Android covers there. */
    public void draw(Pen p, float h, float top, float bottom) {
        this.h = h; this.top = top; this.bottom = bottom;
        ui.begin(p, night() ? Theme.NIGHT : Theme.DAY, W, h);
        if (!open.isEmpty()) open.peek().draw();
        else {
            y = top + 16;
            if (tab == 0) home(); else if (tab == 1) petrol(); else if (tab == 2) trips(); else papers();
            bar();
        }
        if (question != null) question();
        String s = m.said();
        if (s != null) {
            int n = ui.count(s, 28, true, IN - 60);
            float th = 44 + n * 36, ty = h - bottom - 140 - th;
            p.box(X, ty, IN, th, 14, ui.c.night ? 0xFFF3E9D8 : 0xFF1A1C1E);
            ui.words(s, W / 2, ty + 22, 28, 36, true, Pen.CENTRE, ui.c.night ? 0xFF14110F : 0xFFFFFFFF, IN - 60, 4);
        }
        ui.end();
    }

    private void question() {
        Theme c = ui.c;
        ui.cover();
        ui.p.box(0, 0, W, h, 0, 0x9E14110F);
        int n = ui.count(question[1], 28, false, IN - 64);
        float qh = 250 + n * 38, qy = (h - qh) / 2;
        ui.p.box(X, qy, IN, qh, 16, c.panel);
        ui.line(question[0], X + 32, qy + 28, 38, 48, true, Pen.LEFT, c.ink, IN - 60);
        ui.words(question[1], X + 32, qy + 88, 28, 38, false, Pen.LEFT, c.soft, IN - 64, 9);
        ui.button(question[2], X + 32, qy + qh - 128, 350, 96, 32, Theme.ACCENT, Theme.ON_ACCENT, () -> { question = null; yes.run(); });
        ui.button("Cancel", X + 398, qy + qh - 128, IN - 430, 96, 30, c.bg, c.ink, () -> question = null);
    }

    // ---- Shared pieces ----
    private static final float BAR = 116;
    private void bar() {
        float by = h - bottom - BAR, w = W / 4;
        ui.p.box(0, by, W, BAR + bottom, 0, ui.c.panel);
        for (int i = 0; i < 4; i++) {
            int k = i, colour = i == tab ? Theme.ACCENT : ui.c.soft;
            ui.icon(ICONS[i], i * w + w / 2 - 22, by + 16, 44, 2.1f, colour);
            ui.line(TABS[i], i * w + w / 2, by + 64, 24, 34, i == tab, Pen.CENTRE, i == tab ? ui.c.ink : ui.c.soft, w - 6);
            if (i == 3 && due() > 0) ui.p.circle(i * w + w / 2 + 30, by + 20, 8, Theme.ACCENT);
            ui.hit(i * w, by, w, BAR, TABS[i], () -> { tab = k; ui.newPage(); });
        }
    }
    private void title(String t) { ui.line(t, X + 4, y, 48, 84, true, Pen.LEFT, ui.c.ink, 500); }
    /** The scrolling part between y and the bar. */
    private void list(float length) { y = ui.list(X, y, IN, h - bottom - BAR - y - 14, length); }
    private void head(String t) {
        y = top + 16;
        ui.tile(X, y, 92, 84);
        ui.icon("back", X + 24, y + 20, 44, 2.6f, ui.c.ink);
        ui.hit(X, y, 92, 84, "Back", this::back);
        ui.line(t, X + 112, y, 42, 84, true, Pen.LEFT, ui.c.ink, IN - 116);
        y += 100;
    }
    private void figures(String... t) {
        int n = t.length / 2;
        float w = (IN - 14 * (n - 1f)) / n;
        for (int i = 0; i < n; i++) {
            float x = X + i * (w + 14);
            ui.tile(x, y, w, 118);
            ui.line(t[2 * i], x + 18, y + 16, 36, 48, true, Pen.LEFT, ui.c.ink, w - 26);
            ui.line(t[2 * i + 1], x + 18, y + 66, 25, 32, false, Pen.LEFT, ui.c.soft, w - 24);
        }
        y += 132;
    }
    private LocalDate today() { return m.now().toLocalDate(); }
    private int due() { int n = 0; for (int i = 0; i < 4; i++) { double[] p = MyPunch.paper(m.book, today(), i); if (p != null && p[1] != 0) n++; } return n; }
    private double price() { Refuel r = m.book.lastRefuel(); return r == null ? Double.NaN : r.price(); }
    /** Only then the odometer from the stereo is still what the car shows. Else it is left empty, to be typed. */
    private boolean fresh() { return m.synced != null && m.waiting == 0 && !m.synced.isBefore(m.now().minusMinutes(10)); }
    /** What is due soon, one line for each, for a notice. */
    public static List<String> due(Book b, LocalDate today) {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < 4; i++) { double[] p = MyPunch.paper(b, today, i); if (p != null && p[1] != 0) out.add(MyPunch.PAPERS[i][1] + ": " + MyPunch.paperLeft(i, p).toLowerCase(Locale.ROOT)); }
        return out;
    }
    private String perKm() { double v = price() / Mileage.average(m.book.refuels); return Double.isNaN(v) ? "–" : String.format(Locale.ROOT, "₹%.2f", v); }
    private double paid(YearMonth k) { double a = 0; for (Refuel r : m.book.refuels) if (YearMonth.from(r.when).equals(k)) a += r.paid; return a; }

    // ---- Home ----
    private void home() {
        Theme c = ui.c;
        Book b = m.book;
        title("My Punch");
        ui.tile(X + IN - 84, y, 84, 84);
        ui.icon("gear", X + IN - 62, y + 22, 40, 2.2f, c.ink);
        ui.hit(X + IN - 84, y, 84, 84, "Settings", () -> open(new Settings()));
        y += 98;
        list(112 + 14 + 540 + 14 + 112 + 14 + 132 + due() * 112);
        // Is the car up to date?
        boolean pair = m.car == null, fresh = m.synced != null && m.waiting == 0;
        ui.tile(X, y, IN, 112);
        ui.p.circle(X + 58, y + 56, 32, fresh ? c.ink : Theme.ACCENT);
        ui.icon(fresh ? "tick" : "sync", X + 38, y + 36, 40, 2.5f, fresh ? c.bg : Theme.ON_ACCENT);
        ui.line(pair ? "Not paired yet" : m.syncing ? "Looking for the car" : m.waiting > 0 ? m.waiting + (m.waiting == 1 ? " change waits" : " changes wait") : m.synced == null ? "Never synced" : "Same as the car", X + 108, y + 16, 32, 40, true, Pen.LEFT, c.ink, 370);
        ui.line(pair ? "Works alone until then" : m.synced == null ? "Open PunchPlay in the car" : "Synced " + Screens.moment(m.synced, m.now()).replace("Today", "today").replace("Yesterday", "yesterday"), X + 108, y + 58, 26, 34, false, Pen.LEFT, c.soft, 376);
        ui.button(pair ? "Pair" : "Sync", X + IN - 156, y + 18, 138, 76, 30, pair ? Theme.ACCENT : c.bg, pair ? Theme.ON_ACCENT : c.ink, () -> { if (pair) open(new Pair()); else if (!m.syncing) m.go(Do.SYNC); });
        y += 126;
        // The tank
        double left = b.left(), share = left / Book.TANK;
        boolean low = left < Book.RESERVE;
        ui.dial(W / 2, y + 270, 540, Double.isNaN(left) ? 0 : share, TANK, 3, c.fuel(share), 0);
        if (Double.isNaN(left)) { ui.line("Hello", W / 2, y + 190, 84, 100, true, Pen.CENTRE, c.ink, 400); ui.line("Add your first petrol", W / 2, y + 300, 28, 36, false, Pen.CENTRE, c.soft, 400); }
        else {
            ui.line(Screens.whole(left * b.average(), ""), W / 2, y + 160, 128, 130, true, Pen.CENTRE, low ? c.alert : c.ink, 420);
            ui.line(low ? "km left, fill up soon" : "km of petrol left", W / 2, y + 292, 29, 38, false, Pen.CENTRE, low ? c.alert : c.soft, 420);
            ui.line("About " + Screens.one(left, " litres"), W / 2, y + 400, 28, 36, true, Pen.CENTRE, c.ink, 360);
            ui.line(Double.isNaN(b.odometer) ? "" : "at " + Screens.whole(b.odometer, " km"), W / 2, y + 438, 26, 34, false, Pen.CENTRE, c.soft, 330);
        }
        y += 554;
        ui.button("Add petrol", X, y, IN, 112, 38, Theme.ACCENT, Theme.ON_ACCENT, () -> open(new Add(null)));
        y += 126;
        YearMonth now = YearMonth.from(today());
        figures(Screens.one(Mileage.average(b.refuels), ""), "km per litre", perKm(), "petrol per km", Screens.rupees(paid(now)), "in " + now.getMonth().getDisplayName(TextStyle.FULL, Locale.ENGLISH));
        for (int i = 0; i < 4; i++) {
            double[] p = MyPunch.paper(b, today(), i);
            if (p == null || p[1] == 0) continue;
            ui.tile(X, y, IN, 98);
            ui.icon(MyPunch.PAPERS[i][0], X + 22, y + 25, 48, 2, Theme.ACCENT);
            ui.line(MyPunch.PAPERS[i][1], X + 92, y, 32, 98, true, Pen.LEFT, c.ink, 320);
            ui.line(MyPunch.paperLeft(i, p), X + IN - 24, y, 30, 98, true, Pen.RIGHT, c.alert, 240);
            ui.hit(X, y, IN, 98, "due " + MyPunch.PAPERS[i][1], () -> { tab = 3; ui.newPage(); });
            y += 112;
        }
        ui.endList();
    }

    // ---- Petrol ----
    private void petrol() {
        Theme c = ui.c;
        Book b = m.book;
        title("Petrol");
        ui.button("Add petrol", X + IN - 220, y, 220, 84, 30, Theme.ACCENT, Theme.ON_ACCENT, () -> open(new Add(null)));
        y += 98;
        Mileage.Stretch last = Mileage.last(b.refuels);
        figures(last == null ? "–" : Screens.one(last.kmPerLitre(), ""), "km/L, last tank", perKm(), "petrol per km", Screens.rupees(paid(YearMonth.from(today()))), "this month");
        ui.tile(X, y, IN, 92);
        ui.icon("chart", X + 22, y + 24, 44, 2.2f, Theme.ACCENT);
        ui.line("Charts", X + 86, y, 32, 92, true, Pen.LEFT, c.ink, 130);
        ui.line("mileage and petrol price", X + IN - 22, y, 26, 92, false, Pen.RIGHT, c.soft, 420);
        ui.hit(X, y, IN, 92, "Charts", () -> open(new ChartsPage()));
        y += 106;
        List<Mileage.Stretch> exact = Mileage.exact(b.refuels);
        int n = b.refuels.size();
        list(n * 118 - 14);
        for (int i = 0; i < n; i++) {
            Refuel r = b.refuels.get(n - 1 - i);
            float ry = y + i * 118;
            if (!ui.shows(ry, 104)) continue;
            String km = r.full ? "First full tank" : "Counts at the next full tank";
            for (Mileage.Stretch x : exact) if (x.end == r) km = Screens.one(x.kmPerLitre(), " km/L");
            row(ry, r.when.format(Screens.SHORT) + (r.when.getYear() == today().getYear() ? "" : " " + r.when.getYear()), km, Screens.rupees(r.paid), Screens.one(r.litres, " L"));
            ui.hit(X, ry, IN, 104, "refuel " + i, () -> open(new Add(r)));
        }
        ui.endList();
        if (n == 0) empty("Your refuels show here. After two full tanks you see the real km per litre.");
    }
    private void row(float ry, String a, String b, String c1, String d) {
        ui.tile(X, ry, IN, 104);
        ui.line(a, X + 24, ry + 14, 32, 40, true, Pen.LEFT, ui.c.ink, 400);
        ui.line(b, X + 24, ry + 56, 26, 34, false, Pen.LEFT, ui.c.soft, 420);
        ui.line(c1, X + IN - 24, ry + 14, 32, 40, true, Pen.RIGHT, ui.c.ink, 220);
        ui.line(d, X + IN - 24, ry + 56, 26, 34, false, Pen.RIGHT, ui.c.soft, 200);
    }
    private void empty(String t) { ui.words(t, W / 2, h * .45f, 30, 42, false, Pen.CENTRE, ui.c.soft, IN - 80, 5); }

    private final class ChartsPage extends Page {
        private final Charts charts = new Charts();
        @Override void draw() {
            head("Charts");
            charts.spans(ui, X, y, IN, 80, 28);
            y += 94;
            charts.draw(ui, m.book, today(), X, y, IN, Math.min(1000, h - bottom - 16 - y), 14);
        }
    }

    // ---- Trips and the month ----
    private void trips() {
        Theme c = ui.c;
        Book b = m.book;
        YearMonth now = YearMonth.from(today());
        if (month == null) month = now;
        YearMonth first = b.days.isEmpty() ? now : YearMonth.from(b.days.firstKey());
        boolean older = month.isAfter(first), newer = month.isBefore(now);
        ui.tile(X, y, 92, 84);
        ui.icon("left", X + 26, y + 22, 40, 2.8f, older ? c.ink : c.minor);
        if (older) ui.hit(X, y, 92, 84, "Month before", () -> { month = month.minusMonths(1); ui.newPage(); });
        ui.line(month.format(Screens.MONTH), W / 2, y, 40, 84, true, Pen.CENTRE, c.ink, 420);
        ui.tile(X + IN - 92, y, 92, 84);
        ui.icon("right", X + IN - 66, y + 22, 40, 2.8f, newer ? c.ink : c.minor);
        if (newer) ui.hit(X + IN - 92, y, 92, 84, "Next month", () -> { month = month.plusMonths(1); ui.newPage(); });
        y += 98;
        MonthReport r = new MonthReport(month, b.days, b.refuels);
        figures(Screens.whole(r.km, " km"), "distance", Screens.time(r.minutes), "driving");
        figures(Screens.one(r.litres, " L"), "petrol used", Screens.rupees(r.cost), "petrol cost", Screens.one(r.kmPerLitre, ""), "km per litre");
        List<Book.Trip> l = new ArrayList<>();
        for (int i = b.trips.size() - 1; i >= 0; i--) if (YearMonth.from(b.trips.get(i).start).equals(month)) l.add(b.trips.get(i));
        list(l.size() * 118 - 14);
        for (int i = 0; i < l.size(); i++) {
            float ry = y + i * 118;
            if (!ui.shows(ry, 104)) continue;
            Book.Trip t = l.get(i);
            double used = Double.isNaN(t.litres) ? t.km / b.average() : t.litres * Mileage.correction(b.pairs);
            row(ry, Screens.moment(t.start, m.now()), Screens.time(t.minutes), Screens.one(t.km, " km"), Screens.rupees(used * price()));
        }
        ui.endList();
        if (l.isEmpty()) empty(m.car == null ? "The stereo writes down the trips. Pair with the car to see them here." : "No trips in this month.");
    }

    // ---- Papers ----
    private void papers() {
        Theme c = ui.c;
        title("Papers");
        y += 98;
        list(4 * 190 - 14);
        for (int i = 0; i < 4; i++) {
            float ry = y + i * 190;
            double[] p = MyPunch.paper(m.book, today(), i);
            boolean hot = p != null && p[1] != 0;
            int k = i;
            ui.tile(X, ry, IN, 176);
            ui.icon(MyPunch.PAPERS[i][0], X + 22, ry + 24, 56, 1.9f, c.ink);
            ui.line(MyPunch.PAPERS[i][1], X + 98, ry + 16, 34, 42, true, Pen.LEFT, c.ink, 340);
            ui.line(MyPunch.paperText(m.book, today(), i), X + 98, ry + 58, 26, 34, false, Pen.LEFT, c.soft, 370);
            ui.button(MyPunch.PAPERS[i][1] + " change", p == null ? "Fill in" : i == 2 ? "Done" : i == 3 ? "Checked" : "Renewed", X + IN - 184, ry + 18, 166, 80, 28, hot ? Theme.ACCENT : c.bg, hot ? Theme.ON_ACCENT : c.ink, () -> fill(k));
            if (p == null) continue;
            ui.line(MyPunch.paperLeft(i, p), X + 24, ry + 118, 28, 40, true, Pen.LEFT, hot ? c.alert : c.ink, 210);
            ui.p.box(X + 244, ry + 131, IN - 268, 14, 4, c.track);
            float w = (float) ((IN - 268) * Math.max(0, Math.min(1, p[0])));
            if (w > 0) ui.p.box(X + 244, ry + 131, w, 14, 4, hot ? Theme.ACCENT : c.ink);
        }
        ui.endList();
    }
    private void fill(int i) {
        Book b = m.book;
        String key = MyPunch.PAPERS[i][2];
        if (i == 3) { b.paper(key, today().toString()); m.go(Do.SAVED); m.say("Tyre air checked today"); return; }
        if (i == 2) { open(new Number("Next service", "km", "At which km on the meter is the next service due?", Double.isNaN(b.odometer) ? "" : String.valueOf(Math.round((b.odometer + MyPunch.EVERY_KM) / 100) * 100), n -> { b.paper(key, n > 0 ? String.valueOf(Math.round(n)) : null); m.go(Do.SAVED); })); return; }
        LocalDate now = b.date(key);
        open(new Day(i == 0 ? "PUC ends on" : "Insurance ends on", now == null || now.isBefore(today().plusDays(60)) ? today().plusYears(1) : now, d -> { b.paper(key, d.toString()); m.go(Do.SAVED); }));
    }

    // ---- Typing in a refuel ----
    private final class Add extends Page {
        private final Refuel was;
        private final Form f;
        Add(Refuel was) { this.was = was; f = was != null ? new Form(was) : new Form(m.book.lastRefuel() == null ? 0 : price(), fresh() ? m.book.odometer : Double.NaN); }
        private double before() { double b = 0; for (Refuel r : m.book.refuels) if (r != was && (was == null || r.when.isBefore(was.when))) b = Math.max(b, r.odometer); return b; }

        @Override void draw() {
            Theme c = ui.c;
            head(was == null ? "Add petrol" : "Change refuel");
            if (was != null) ui.button("Delete refuel", "Delete", X + IN - 150, y - 100, 150, 84, 28, c.panel, c.alert, () -> ask("Delete this refuel?", was.when.format(Screens.LONG_DAY) + ", " + Screens.rupees(was.paid) + ". It also goes from the stereo.", "Delete", () -> { m.book.correct(was, null); done("Refuel deleted"); }));
            String[] names = {"Litres", "Price for 1 litre", "Total paid", "Odometer"};
            float w = (IN - 14) / 2;
            for (int i = 0; i < 4; i++) {
                int k = i;
                float x = X + i % 2 * (w + 14), fy = y + i / 2 * 126;
                String t = f.text[i], show = t.isEmpty() ? "–" : (t.contains(".") ? Screens.group(Math.floor(f.num(i))) + t.substring(t.indexOf('.')) : Screens.group(f.num(i)));
                ui.tile(x, fy, w, 112);
                if (f.on == i) ui.p.frame(x + 2.5f, fy + 2.5f, w - 5, 107, 11, 5, Theme.ACCENT);
                ui.line(names[i], x + 22, fy + 12, 25, 32, false, Pen.LEFT, c.soft, w - 30);
                ui.line(t.isEmpty() ? show : i == 0 ? show + " L" : i == 3 ? show + " km" : "₹" + show, x + 22, fy + 44, 44, 54, true, Pen.LEFT, c.ink, w - 34);
                ui.hit(x, fy, w, 112, names[i], () -> f.pick(k));
            }
            y += 252;
            float tw = (IN - 28) / 3;
            flip("Tank is full", X, tw, f.full, () -> f.full = !f.full);
            flip("Light was on", X + tw + 14, tw, f.light, () -> f.light = !f.light);
            flip("Missed one", X + 2 * (tw + 14), tw, f.missed, () -> f.missed = !f.missed);
            y += 94;
            String[] wrong = f.wrong(Book.TANK, before());
            Refuel now = f.refuel(m.now(), was);
            List<Refuel> others = new ArrayList<>(m.book.refuels);
            others.remove(was);
            double avg = wrong == null ? Mileage.preview(others, now) : Double.NaN;
            boolean odd = avg < 6 || avg > 35;
            ui.p.box(X, y, IN, 108, 12, c.night ? 0xFFF3E9D8 : 0xFF1A1C1E);
            int ink = c.night ? 0xFF14110F : 0xFFFFFFFF, soft = c.night ? 0xFF4A4239 : 0xFFCDD3D8;
            String a = wrong != null ? wrong[0] : Double.isNaN(avg) ? (f.full ? "First full tank" : "Counted at the next full tank") : Screens.one(avg, " km per litre"), b = wrong != null ? wrong[1] : Double.isNaN(avg) ? "Then you see your km per litre" : odd ? "Is that right? Check the odometer and litres" : "Since the last full tank";
            ui.line(a, X + 26, y + 14, 34, 42, true, Pen.LEFT, ink, IN - 50);
            ui.line(b, X + 26, y + 58, 26, 34, false, Pen.LEFT, soft, IN - 50);
            y += 122;
            int[] quick = {500, 1000, 1500, 2000};
            float qw = (IN - 42) / 4;
            for (int i = 0; i < 4; i++) { int q = quick[i]; ui.button("₹" + Screens.group(q), X + i * (qw + 14), y, qw, 76, 28, c.panel, c.ink, () -> f.amount(q)); }
            y += 90;
            float end = h - bottom - 16;
            Inputs.keys(ui, X, y, IN, end - y - 116, 12, f.on != Form.ODOMETER, f::press);
            ui.button("Save", X, end - 104, IN, 104, 40, wrong == null ? Theme.ACCENT : c.track, wrong == null ? Theme.ON_ACCENT : c.soft, () -> {
                if (wrong != null) { m.say(wrong[0]); return; }
                if (was == null) m.book.refuel(now); else m.book.correct(was, now);
                done(Double.isNaN(avg) ? "Petrol saved" : "Saved: " + Screens.one(avg, " km per litre"));
            });
        }
        private void done(String t) { m.book.refuels.sort(java.util.Comparator.comparing(r -> r.when)); back(); m.say(t); m.go(Do.SAVED); }
        private void flip(String t, float x, float w, boolean on, Runnable go) { ui.button(t, x, y, w, 80, 28, on ? ui.c.ink : ui.c.panel, on ? ui.c.bg : ui.c.ink, go); }
    }

    private final class Number extends Page {
        private final String title, unit, help;
        private final DoubleConsumer done;
        private String v;
        private boolean fresh = true;
        Number(String title, String unit, String help, String start, DoubleConsumer done) { this.title = title; this.unit = unit; this.help = help; v = start; this.done = done; }
        @Override void draw() {
            head(title);
            ui.tile(X, y, IN, 160);
            ui.p.frame(X + 2, y + 2, IN - 4, 156, 12, 5, Theme.ACCENT);
            float w = ui.line(v.isEmpty() ? "0" : Screens.group(Double.parseDouble(v)), X + 36, y, 84, 160, true, Pen.LEFT, ui.c.ink, 460);
            ui.line(unit, X + 56 + w, y + 12, 38, 160, false, Pen.LEFT, ui.c.soft, 120);
            ui.words(help, X + 6, y + 178, 28, 38, false, Pen.LEFT, ui.c.soft, IN - 12, 3);
            float end = h - bottom - 16, ky = Math.max(y + 280, end - 116 - 560);
            Inputs.keys(ui, X, ky, IN, end - ky - 116, 12, false, k -> { String old = fresh && k != 'x' ? "" : v; fresh = false; if (k == 'x') v = old.isEmpty() ? "" : old.substring(0, old.length() - 1); else if (old.length() < 7) v = (old.equals("0") ? "" : old) + k; });
            ui.button("Save", X, end - 104, IN, 104, 40, Theme.ACCENT, Theme.ON_ACCENT, () -> { back(); done.accept(v.isEmpty() ? 0 : Double.parseDouble(v)); });
        }
    }

    private final class Day extends Page {
        private final String title;
        private final Consumer<LocalDate> done;
        private LocalDate d;
        Day(String title, LocalDate start, Consumer<LocalDate> done) { this.title = title; d = start; this.done = done; }
        @Override void draw() {
            head(title);
            y += 40;
            column(0, "Day", String.valueOf(d.getDayOfMonth()), () -> d = d.plusDays(1), () -> d = d.minusDays(1));
            column(1, "Month", d.getMonth().getDisplayName(TextStyle.SHORT, Locale.ENGLISH), () -> d = d.plusMonths(1), () -> d = d.minusMonths(1));
            column(2, "Year", String.valueOf(d.getYear()), () -> d = d.plusYears(1), () -> d = d.minusYears(1));
            ui.button("Save", X, y + 480, IN, 104, 40, Theme.ACCENT, Theme.ON_ACCENT, () -> { back(); done.accept(d); });
        }
        private void column(int i, String name, String v, Runnable up, Runnable down) {
            float w = (IN - 28) / 3, x = X + i * (w + 14);
            ui.button(name + " up", "+", x, y, w, 120, 60, ui.c.panel, ui.c.ink, up);
            ui.line(name, x + w / 2, y + 130, 26, 34, false, Pen.CENTRE, ui.c.soft, w);
            ui.line(v, x + w / 2, y + 164, 72, 130, true, Pen.CENTRE, ui.c.ink, w);
            ui.button(name + " down", "–", x, y + 310, w, 120, 60, ui.c.panel, ui.c.ink, down);
        }
    }

    // ---- Settings ----
    private final class Settings extends Page {
        @Override void draw() {
            head("Settings");
            Book b = m.book;
            y = ui.list(X, y, IN, h - bottom - 14 - y, 8 * 118 + 40);
            if (m.car == null) set("The car", "Not paired yet", "Pair", true, () -> open(new Pair())); else set("The car", m.car, "Forget", false, () -> ask("Forget this car?", "This phone no longer syncs with it. Nothing is deleted.", "Forget", () -> m.go(Do.FORGET)));
            boolean by = b.is("phone background", true);
            set("Sync by itself", "Now and then, also with the app closed", by ? "On" : "Off", false, () -> { b.set("phone background", !by); m.go(Do.SET); });
            set("Reminders", "Before PUC, insurance and service", m.reminders ? "On" : "Off", false, () -> m.go(Do.REMINDERS));
            String t = b.get("phone theme", "auto");
            set("Look", "Light or dark", t.equals("auto") ? "Auto" : t.equals("day") ? "Light" : "Dark", false, () -> { b.set("phone theme", t.equals("auto") ? "day" : t.equals("day") ? "night" : "auto"); m.go(Do.SET); });
            set("Save a backup", "One file, where you choose", "Save", false, () -> m.go(Do.SAVE_BACKUP));
            set("Open a backup", "Adds what is in the file", "Open", false, () -> m.go(Do.OPEN_BACKUP));
            set("Updates", m.newer == null ? "You have version " + m.version : "Version " + m.newer + " is ready", m.percent >= 0 ? m.percent + "%" : m.newer == null ? "Look" : "Update", m.newer != null, () -> { if (m.percent < 0) m.go(m.newer == null ? Do.FIND_UPDATE : Do.UPDATE); });
            ui.words("Everything stays on your phone and your stereo. No account, no ads, no tracking.", W / 2, y + 16, 26, 36, false, Pen.CENTRE, ui.c.soft, IN - 60, 3);
            ui.endList();
        }
        private void set(String title, String text, String act, boolean lit, Runnable go) {
            if (ui.shows(y, 104)) {
                ui.tile(X, y, IN, 104);
                ui.line(title, X + 24, y + 14, 32, 40, true, Pen.LEFT, ui.c.ink, 440);
                ui.outside(text, X + 24, y + 56, 26, 34, false, Pen.LEFT, ui.c.soft, 460);
                ui.button(title, act, X + IN - 164, y + 14, 146, 76, 28, lit ? Theme.ACCENT : ui.c.bg, lit ? Theme.ON_ACCENT : ui.c.ink, go);
            }
            y += 118;
        }
    }

    // ---- Pairing ----
    private final class Pair extends Page {
        @Override void draw() {
            Theme c = ui.c;
            head("Pair with the car");
            if (m.car != null) {
                ui.tile(X, y, IN, 420);
                ui.p.circle(W / 2, y + 120, 60, c.ink);
                ui.icon("tick", W / 2 - 38, y + 82, 76, 2.6f, c.bg);
                ui.line("Paired", W / 2, y + 210, 48, 60, true, Pen.CENTRE, c.ink, 500);
                ui.words("From now on " + m.car + " and this phone keep the same petrol, trips and papers.", W / 2, y + 280, 28, 38, false, Pen.CENTRE, c.soft, IN - 80, 3);
                ui.button("Done", X, y + 440, IN, 104, 38, Theme.ACCENT, Theme.ON_ACCENT, PhoneScreens.this::back);
                return;
            }
            if (m.digits != null) {
                ui.tile(X, y, IN, 560);
                ui.words(m.confirmed ? "Now tap Same on the stereo" : "Does the stereo show the same number?", W / 2, y + 40, 36, 46, true, Pen.CENTRE, c.ink, IN - 60, 2);
                ui.line(m.digits.substring(0, 3) + " " + m.digits.substring(3), W / 2, y + 170, 130, 170, true, Pen.CENTRE, Theme.ACCENT, IN - 20);
                if (!m.confirmed) {
                    ui.button("Same", X + 28, y + 410, 380, 116, 38, Theme.ACCENT, Theme.ON_ACCENT, () -> m.go(Do.SAME));
                    ui.button("No", X + 424, y + 410, IN - 452, 116, 34, c.bg, c.ink, () -> m.go(Do.NOT_SAME));
                }
                return;
            }
            String[] t = {"Turn on this phone's hotspot and join it on the stereo. The same Wi-Fi for both works too.", "On the stereo open Settings, Connections, PunchPlay Phone. Tap Pair a phone.", "Then tap the button below. Both show a number to compare."};
            for (int i = 0; i < 3; i++) {
                int n = ui.count(t[i], 29, false, IN - 130);
                float th = Math.max(104, 40 + n * 40);
                ui.tile(X, y, IN, th);
                ui.p.circle(X + 54, y + th / 2, 28, c.ink);
                ui.line(String.valueOf(i + 1), X + 54, y + th / 2 - 25, 32, 50, true, Pen.CENTRE, c.bg, 50);
                ui.words(t[i], X + 104, y + (th - n * 40) / 2, 29, 40, false, Pen.LEFT, c.ink, IN - 130, 4);
                y += th + 14;
            }
            y += 6;
            ui.button("Look for the car", m.looking ? "Looking for the car" : "Look for the car", X, y, IN, 112, 38, m.looking ? c.track : Theme.ACCENT, m.looking ? c.soft : Theme.ON_ACCENT, () -> { if (!m.looking) m.go(Do.LOOK); });
            if (!m.note.isEmpty()) ui.words(m.note, W / 2, y + 140, 29, 40, false, Pen.CENTRE, c.soft, IN - 40, 4);
        }
    }
}
