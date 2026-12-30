package app.punchplay.ui;

import app.punchplay.data.Book;
import app.punchplay.fuel.Form;
import app.punchplay.fuel.Mileage;
import app.punchplay.fuel.MonthReport;
import app.punchplay.fuel.Refuel;
import app.punchplay.ui.Model.Do;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.List;

/** Trips, petrol, the monthly report and papers: everything private, away from the home screen. */
final class MyPunch {
    private final Screens s;
    MyPunch(Screens s) { this.s = s; }

    void enter() {
        String pin = s.book().get("pin", "");
        if (pin.isEmpty() || s.unlocked) { s.open(new Trips()); return; }
        s.open(new Inputs.Number(s, "Your PIN", "", "My Punch is locked. Type the 4 digits you chose in Settings.", "", 4, false, true, n -> {
            if (String.valueOf((int) n).equals(pin)) { s.unlocked = true; s.open(new Trips()); } else s.m.say("That is not the PIN");
        }));
    }

    /** The tabs at the top. */
    void tabs(int on) {
        Ui u = s.ui;
        s.head("", 24, 1);
        String[] n = {"Trips", "Petrol", "Report", "Papers", "Engine"};
        for (int i = 0; i < 5; i++) {
            int k = i;
            float w = (Screens.WIDE - 104 - 48) / 5, x = 128 + i * (w + 12);
            u.button(n[i], x, 24, w, 76, 30, i == on ? u.c.ink : u.c.panel, i == on ? u.c.bg : u.c.ink, () -> { if (k != on) s.swap(k == 0 ? new Trips() : k == 1 ? new Petrol() : k == 2 ? new Report(YearMonth.from(s.m.now())) : k == 3 ? new Papers() : s.engine.new Live()); });
        }
    }

    // ---- Tables ----
    private static final float HEAD = 56, ROW = 80;
    private interface Row { String[] at(int i); }
    private void table(String[] cols, float[] share, int n, Row rows, java.util.function.IntConsumer tap, String none) {
        Ui u = s.ui;
        float top = 246, h = Ui.H - 24 - top;
        u.tile(24, top, Screens.WIDE, n == 0 ? h : Math.min(h, HEAD + n * ROW));
        if (n == 0) { u.words(none, Screens.MIDDLE, top + h / 2 - 60, 34, 46, false, Pen.CENTRE, u.c.soft, 740, 3); return; }
        cells(cols, share, top, HEAD, 26, false, u.c.soft);
        float y0 = u.list(24, top + HEAD, Screens.WIDE, h - HEAD, n * ROW);
        for (int i = 0; i < n; i++) {
            float y = y0 + i * ROW;
            if (!u.shows(y, ROW)) continue;
            u.p.box(24, y, Screens.WIDE, 2, 0, u.c.bg);
            cells(rows.at(i), share, y, ROW, 28, true, u.c.ink);
            int k = i;
            if (tap != null) u.hit(24, y, Screens.WIDE, ROW, "row " + i, () -> tap.accept(k));
        }
        u.endList();
    }
    private void cells(String[] t, float[] share, float y, float h, float size, boolean first, int colour) {
        float x = 24;
        for (int i = 0; i < t.length; i++) {
            float w = Screens.WIDE * share[i] / 100;
            if (i == 0) s.ui.line(t[i], x + 24, y, size, h, first, Pen.LEFT, colour, w - 24); else s.ui.line(t[i], x + w - 24, y, size, h, false, Pen.RIGHT, colour, w - 12);
            x += w;
        }
    }

    double price() { Refuel r = s.book().lastRefuel(); return r == null ? Double.NaN : r.price(); }
    private double litres(Book.Trip t) { return Double.isNaN(t.litres) ? t.km / s.book().average() : t.litres * Mileage.correction(s.book().pairs); }

    // ---- Trips ----
    final class Trips extends Screens.Page {
        @Override void draw() {
            Book b = s.book();
            tabs(0);
            LocalDate from = Home.today(s.m).minusDays(6);
            double km = 0, min = 0, l = 0;
            for (double[] d : b.days.tailMap(from).values()) { km += d[0]; min += d[1]; }
            double tripKm = 0;
            for (Book.Trip t : b.trips) if (!t.start.toLocalDate().isBefore(from)) { l += litres(t); tripKm += t.km; }
            l += Math.max(0, km - tripKm) / b.average(); // The short moves that are no trip of their own.
            float w = (Screens.WIDE - 42) / 4f;
            s.figure(24, 114, w, 118, Screens.whole(km, " km"), "in the last 7 days");
            s.figure(24 + w + 14, 114, w, 118, Screens.time(min), "driving");
            s.figure(24 + 2 * (w + 14), 114, w, 118, Screens.one(l, " L"), "petrol, about");
            s.figure(24 + 3 * (w + 14), 114, w, 118, Screens.rupees(l * price()), "petrol cost");
            int n = b.trips.size();
            table(new String[] {"Trip", "Distance", "Time", "Petrol", "Cost"}, new float[] {38, 16, 19, 13, 14}, n, i -> {
                Book.Trip t = b.trips.get(n - 1 - i);
                return new String[] {Screens.moment(t.start, s.m.now()), Screens.one(t.km, " km"), Screens.time(t.minutes), Screens.one(litres(t), " L"), Screens.rupees(litres(t) * price())};
            }, null, s.m.location ? "Your trips show here by themselves after the first drive" : "Allow location in Settings, Get ready, and your trips show here");
        }
    }

    // ---- Petrol ----
    final class Petrol extends Screens.Page {
        @Override void draw() {
            Ui u = s.ui;
            Book b = s.book();
            tabs(1);
            float w = (Screens.WIDE - 42) / 4f;
            Mileage.Stretch last = Mileage.last(b.refuels);
            double month = 0;
            YearMonth now = YearMonth.from(s.m.now());
            for (Refuel r : b.refuels) if (YearMonth.from(r.when).equals(now)) month += r.paid;
            s.figure(24, 114, w, 118, last == null ? "–" : Screens.one(last.kmPerLitre(), " km/L"), "last tank");
            s.figure(24 + w + 14, 114, w, 118, last == null ? "–" : "₹" + String.format(java.util.Locale.ROOT, "%.2f", price() / Mileage.average(b.refuels)), "petrol per km");
            s.figure(24 + 2 * (w + 14), 114, w, 118, Screens.rupees(month), "in " + now.getMonth().getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH));
            u.button("Add petrol", 24 + 3 * (w + 14), 114, w, 118, 34, Theme.ACCENT, Theme.ON_ACCENT, MyPunch.this::addPetrol);
            List<Mileage.Stretch> exact = Mileage.exact(b.refuels);
            int n = b.refuels.size();
            table(new String[] {"Date", "Odometer", "Petrol", "Paid", "Mileage"}, new float[] {15, 21, 15, 17, 32}, n, i -> {
                Refuel r = b.refuels.get(n - 1 - i);
                String m = r.full ? "First full tank" : "Next full tank";
                for (Mileage.Stretch x : exact) if (x.end == r) m = Screens.one(x.kmPerLitre(), " km/L");
                return new String[] {r.when.format(Screens.SHORT), Screens.whole(r.odometer, " km"), Screens.one(r.litres, " L"), Screens.rupees(r.paid), m};
            }, i -> s.open(new Add(b.refuels.get(n - 1 - i))), "Add your next refuel here. After two full tanks you see the real km per litre");
        }
    }

    void addPetrol() { s.open(new Add(null)); }

    final class Add extends Screens.Page {
        private final Refuel was;
        final Form f;
        Add(Refuel was) { this.was = was; f = was != null ? new Form(was) : new Form(s.book().lastRefuel() == null ? 0 : price(), s.book().odometer); }

        private double before() {
            double b = 0;
            for (Refuel r : s.book().refuels) if (r != was && (was == null || r.when.isBefore(was.when))) b = Math.max(b, r.odometer);
            return b;
        }

        @Override boolean side() { return false; }
        @Override void draw() {
            Ui u = s.ui;
            Theme c = u.c;
            s.head(was == null ? "Add petrol" : "Change refuel", 24, 300);
            if (was != null) u.button("Delete refuel", "Delete", 488, 24, 176, 76, 30, c.panel, c.alert, () -> s.ask("Delete this refuel?", was.when.format(Screens.LONG_DAY) + ", " + Screens.rupees(was.paid) + ". This can't be undone.", "Delete", () -> { s.book().correct(was, null); s.refuelled(true); }));
            String[] names = {"Litres", "Price for 1 litre", "Total paid", "Odometer"};
            for (int i = 0; i < 4; i++) {
                int k = i;
                float x = 24 + i % 2 * 327, y = 114 + i / 2 * 142;
                String t = f.text[i], show = t.isEmpty() ? "–" : (t.contains(".") ? Screens.group(Math.floor(f.num(i))) + t.substring(t.indexOf('.')) : Screens.group(f.num(i)));
                u.tile(x, y, 313, 128);
                if (f.on == i) u.p.frame(x + 2.5f, y + 2.5f, 308, 123, 11, 5, Theme.ACCENT);
                u.line(names[i], x + 24, y + 21, 26, 32, false, Pen.LEFT, c.soft, 270);
                u.line(t.isEmpty() ? show : i == 0 ? show + " L" : i == 3 ? show + " km" : "₹" + show, x + 24, y + 53, 46, 54, true, Pen.LEFT, c.ink, 280);
                u.hit(x, y, 313, 128, names[i], () -> f.pick(k));
            }
            flip("Tank is full", 24, 204, f.full, () -> f.full = !f.full);
            flip("Light was on", 242, 204, f.light, () -> f.light = !f.light);
            flip("Missed one", 460, 204, f.missed, () -> f.missed = !f.missed);
            // The average, or what is still missing
            String[] wrong = f.wrong(Book.TANK, before());
            Refuel now = f.refuel(s.m.now(), was);
            List<Refuel> others = new java.util.ArrayList<>(s.book().refuels);
            others.remove(was);
            double avg = wrong == null ? Mileage.preview(others, now) : Double.NaN;
            float y = 504, h = 222;
            u.p.box(24, y, 640, h, 12, c.night ? 0xFFF3E9D8 : 0xFF1A1C1E);
            int ink = c.night ? 0xFF14110F : 0xFFFFFFFF, soft = c.night ? 0xFF4A4239 : 0xFFCDD3D8;
            if (wrong != null) two(wrong[0], wrong[1], 50, y, h, 590, ink, soft);
            else if (Double.isNaN(avg)) two(f.full ? "First full tank" : "Average comes at the next full tank", f.full ? "The next one shows your km per litre" : "These litres are counted then", 50, y, h, 590, ink, soft);
            else {
                float w = u.line(Screens.one(avg, ""), 50, y, 112, h, true, Pen.LEFT, ink, 300);
                boolean odd = avg < 6 || avg > 35;
                two(odd ? "Is that right?" : "km per litre", odd ? "Check the odometer and litres" : "Since the last full tank", 74 + w, y, h, 566 - w, ink, soft);
            }
            int[] quick = {500, 1000, 1500, 2000};
            for (int i = 0; i < 4; i++) { int q = quick[i]; u.button("₹" + Screens.group(q), 688 + i * 145, 24, 133, 76, 30, c.panel, c.ink, () -> f.amount(q)); }
            Inputs.keys(u, 688, 114, 568, 494, 12, f.on != Form.ODOMETER, f::press);
            u.button("Save", 688, 622, 568, 104, 42, wrong == null ? Theme.ACCENT : c.track, wrong == null ? Theme.ON_ACCENT : c.soft, () -> {
                if (wrong != null) { s.m.say(wrong[0]); return; }
                if (was == null) s.book().refuel(now); else s.book().correct(was, now);
                s.refuelled(false);
                s.m.say(Double.isNaN(avg) ? "Petrol saved" : "Saved: " + Screens.one(avg, " km per litre"));
            });
        }
        private void flip(String t, float x, float w, boolean on, Runnable go) { s.ui.button(t, x, 398, w, 92, 29, on ? s.ui.c.ink : s.ui.c.panel, on ? s.ui.c.bg : s.ui.c.ink, go); }
        private void two(String a, String b, float x, float y, float h, float room, int ink, int soft) { s.ui.line(a, x, y + h / 2 - 40, 34, 42, true, Pen.LEFT, ink, room); s.ui.line(b, x, y + h / 2 + 4, 27, 34, false, Pen.LEFT, soft, room); }
    }

    // ---- Report ----
    /** Real km per litre, and what a litre cost, over time. */
    final class ChartsPage extends Screens.Page {
        private final Charts charts = new Charts();
        @Override void draw() {
            s.head("Charts", 24, 200);
            charts.spans(s.ui, Screens.END - 460, 24, 460, 76, 28);
            charts.draw(s.ui, s.book(), Home.today(s.m), 24, 114, Screens.WIDE, 612, 14);
        }
    }

    final class Report extends Screens.Page {
        private YearMonth month;
        Report(YearMonth m) { month = m; }
        @Override void draw() {
            Ui u = s.ui;
            Theme c = u.c;
            Book b = s.book();
            tabs(2);
            LocalDate today = Home.today(s.m);
            YearMonth now = YearMonth.from(today), before = month.minusMonths(1);
            YearMonth first = b.days.isEmpty() ? now : YearMonth.from(b.days.firstKey());
            boolean older = month.isAfter(first), newer = month.isBefore(now);
            u.tile(24, 114, 92, 76);
            u.icon("left", 50, 132, 40, 2.8f, older ? c.ink : c.minor);
            if (older) u.hit(24, 114, 92, 76, "Month before", () -> month = month.minusMonths(1));
            u.line(month.format(Screens.MONTH), 261, 114, 34, 76, true, Pen.CENTRE, c.ink, 270);
            u.tile(406, 114, 92, 76);
            u.icon("right", 432, 132, 40, 2.8f, newer ? c.ink : c.minor);
            if (newer) u.hit(406, 114, 92, 76, "Next month", () -> month = month.plusMonths(1));
            u.button("Charts", 512, 114, 134, 76, 28, c.ink, c.face, () -> s.open(new ChartsPage()));
            u.button("Copy to USB", Screens.END - 174, 114, 174, 76, 26, c.panel, c.ink, () -> s.m.go(Do.USB));
            MonthReport r = new MonthReport(month, b.days, b.refuels), o = new MonthReport(before, b.days, b.refuels);
            String then = before.getMonth().getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH) + ": ";
            String[][] t = {{"Distance", Screens.whole(r.km, " km"), Screens.whole(o.km, " km")}, {"Driving time", Screens.time(r.minutes), Screens.time(o.minutes)},
                {"Petrol used", Screens.one(r.litres, " L"), Screens.one(o.litres, " L")}, {"Petrol cost", Screens.rupees(r.cost), Screens.rupees(o.cost)},
                {"Average", Screens.one(r.kmPerLitre, " km/L"), Screens.one(o.kmPerLitre, " km/L")}, {"Petrol per km", per(r), per(o)}};
            boolean had = o.km > 0;
            float w = (Screens.WIDE - 28) / 3f, h = 130;
            for (int i = 0; i < 6; i++) {
                float x = 24 + i % 3 * (w + 14), y = 204 + i / 3 * (h + 14), y0 = y + (h - 114) / 2;
                u.tile(x, y, w, h);
                u.line(t[i][0], x + 20, y0, 25, 30, false, Pen.LEFT, c.soft, w - 30);
                u.line(t[i][1], x + 20, y0 + 30, 42, 52, true, Pen.LEFT, c.ink, w - 30);
                u.line(had ? then + t[i][2] : "Nothing yet for " + then.replace(": ", ""), x + 20, y0 + 82, 24, 32, false, Pen.LEFT, c.soft, w - 24);
            }
            float x = 24, cw = Screens.WIDE;
            u.tile(x, 492, cw, Ui.H - 24 - 492);
            u.line("Km in each week", x + 20, 500, 28, 36, true, Pen.LEFT, c.ink, cw - 40);
            double most = 1;
            for (double v : r.weekKm) most = Math.max(most, v);
            int days = month.lengthOfMonth(), weeks = days > 28 ? 5 : 4;
            float base = 682, tall = 106, bw = 84, step = (cw - 40) / weeks;
            u.p.box(x + 20, base, cw - 40, 2, 0, c.rim);
            for (int i = 0; i < weeks; i++) {
                float bx = x + 20 + i * step + (step - bw) / 2, bh = (float) (r.weekKm[i] / most * tall);
                if (bh > 0) { u.p.box(bx, base - bh, bw, bh, Math.min(6, bh / 2), Theme.ACCENT); if (bh > 8) u.p.box(bx, base - 8, bw, 8, 0, Theme.ACCENT); }
                boolean coming = month.equals(now) && today.getDayOfMonth() < i * 7 + 1;
                u.line(coming ? "" : Screens.group(r.weekKm[i]), bx + bw / 2, base - bh - 36, 27, 34, true, Pen.CENTRE, c.ink, step);
                int end = Math.min(days, i * 7 + 7);
                u.line(i * 7 + 1 == end ? String.valueOf(end) : (i * 7 + 1) + "-" + end, bx + bw / 2, base + 6, 24, 32, false, Pen.CENTRE, c.soft, step);
            }
        }
        private String per(MonthReport r) { double v = r.costPerKm(); return Double.isNaN(v) || Double.isInfinite(v) ? "–" : String.format(java.util.Locale.ROOT, "₹%.2f", v); }
    }

    // ---- Papers and service ----
    static final String[][] PAPERS = {{"paper", "PUC certificate", "puc"}, {"shield", "Insurance", "insurance"}, {"wrench", "Service", "service"}, {"tyre", "Tyre air", "tyre"}};
    static final int EVERY_KM = 10000, EVERY_DAYS = 15;

    /** Something ends within two weeks, or already has. */
    boolean due() {
        for (int i = 0; i < 4; i++) { double[] p = paper(i); if (p != null && p[1] != 0) return true; }
        return false;
    }
    /** The one that needs doing first, in a few words, or null. */
    String next() {
        String t = null;
        double least = 9;
        for (int i = 0; i < 4; i++) { double[] p = paper(i); if (p != null && p[1] != 0 && p[0] < least) { least = p[0]; t = PAPERS[i][1].replace(" certificate", "") + ", " + paperLeft(i, p).toLowerCase(java.util.Locale.ROOT); } }
        return t;
    }
    private double[] paper(int i) { return paper(s.book(), Home.today(s.m), i); }

    /** Share of the time or distance left, 1 if it is due soon, and what is left. Null if not filled in. */
    static double[] paper(Book b, LocalDate today, int i) {
        if (i == 2) {
            double at = b.number("service", 0), left = at - b.odometer;
            return at == 0 || Double.isNaN(left) ? null : new double[] {left / EVERY_KM, left < 500 ? 1 : 0, left};
        }
        LocalDate d = b.date(PAPERS[i][2]);
        if (d == null) return null;
        long left = ChronoUnit.DAYS.between(today, i == 3 ? d.plusDays(EVERY_DAYS) : d);
        return new double[] {left / (i == 3 ? (double) EVERY_DAYS : 365.0), left <= (i == 3 ? 0 : 14) ? 1 : 0, left};
    }
    static String paperLeft(int i, double[] p) {
        long left = Math.round(p[2]);
        return i == 2 ? (left >= 0 ? Screens.group(left) + " km left" : Screens.group(-left) + " km late") : left > 1 ? left + " days left" : left == 1 ? "1 day left" : left == 0 ? "Today" : left == -1 ? "1 day late" : -left + " days late";
    }
    static String paperText(Book b, LocalDate today, int i) {
        LocalDate d = i == 2 ? null : b.date(PAPERS[i][2]);
        return i == 3 ? "Every " + EVERY_DAYS + " days" : i == 2 ? (b.number("service", 0) == 0 ? "Type when the next one is due" : "Due at " + Screens.whole(b.number("service", 0), " km")) : d == null ? "Not filled in" : (d.isBefore(today) ? "Ended " : "Ends ") + d.format(Screens.LONG_DAY);
    }

    final class Papers extends Screens.Page {
        @Override void draw() {
            Ui u = s.ui;
            Theme c = u.c;
            Book b = s.book();
            tabs(3);
            float h = (Ui.H - 24 - 114 - 42) / 4;
            for (int i = 0; i < 4; i++) {
                float y = 114 + i * (h + 14), m = y + h / 2;
                double[] p = paper(i);
                boolean hot = p != null && p[1] != 0;
                u.tile(24, y, Screens.WIDE, h);
                u.icon(PAPERS[i][0], 48, m - 30, 60, 1.8f, c.ink);
                u.line(PAPERS[i][1], 118, m - 36, 33, 40, true, Pen.LEFT, c.ink, 340);
                String sub = paperText(b, Home.today(s.m), i);
                u.line(sub, 118, m + 4, 26, 32, false, Pen.LEFT, c.soft, p == null ? 500 : 306);
                if (p != null) {
                    String v = paperLeft(i, p);
                    u.line(v, 432, m - 33, 30, 38, true, Pen.LEFT, hot ? c.alert : c.ink, 206);
                    u.p.box(432, m + 17, 190, 14, 4, c.track);
                    float w = (float) (190 * Math.max(0, Math.min(1, p[0])));
                    if (w > 0) u.p.box(432, m + 17, w, 14, 4, hot ? Theme.ACCENT : c.ink);
                }
                int k = i;
                String act = p == null ? "Fill in" : i == 2 ? "Done" : i == 3 ? "Checked" : "Renewed";
                u.button(PAPERS[i][1] + " " + act, act, Screens.END - 186, m - 44, 170, 88, 28, hot ? Theme.ACCENT : c.bg, hot ? Theme.ON_ACCENT : c.ink, () -> fill(k));
            }
        }
    }

    private void fill(int i) {
        Book b = s.book();
        LocalDate today = Home.today(s.m);
        String key = PAPERS[i][2];
        if (i == 3) { b.paper(key, today.toString()); s.saved(); s.m.say("Tyre air checked today"); return; }
        if (i == 2) {
            if (Double.isNaN(b.odometer)) { s.setup.odometer(() -> fill(2)); return; }
            s.open(new Inputs.Number(s, "Next service", "km", "At which km on the meter is the next service due? It is on the sticker or in the service book.", String.valueOf(Math.round((b.odometer + EVERY_KM) / 100) * 100), 7, false, false, n -> { b.paper(key, n > 0 ? String.valueOf(Math.round(n)) : null); s.saved(); }));
            return;
        }
        LocalDate now = b.date(key);
        s.open(new Inputs.Day(s, i == 0 ? "PUC ends on" : "Insurance ends on", i == 0 ? "The date is on the certificate" : "The date is on your policy", now == null || now.isBefore(today.plusDays(60)) ? today.plusYears(1) : now, d -> { b.paper(key, d.toString()); s.saved(); }));
    }
}
