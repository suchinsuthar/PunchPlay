package app.punchplay.ui;

import app.punchplay.data.Book;
import app.punchplay.fuel.Mileage;
import app.punchplay.fuel.Refuel;
import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Two lines over time, one above the other: km per litre and the price of petrol. For the stereo and for the phone. Tap a dot to read it. */
final class Charts {
    static final class Point { final LocalDate day; final double v; Point(LocalDate day, double v) { this.day = day; this.v = v; } }
    private static final String[] SPANS = {"6 months", "1 year", "All"};
    private static final int[] MONTHS = {6, 12, 0};
    private int span = 1, chosenKm = -1, chosenPrice = -1;

    static List<Point> mileage(Book b) { List<Point> l = new ArrayList<>(); for (Mileage.Stretch x : Mileage.exact(b.refuels)) l.add(new Point(x.end.when.toLocalDate(), x.kmPerLitre())); return l; }
    static List<Point> prices(Book b) {
        List<Point> l = new ArrayList<>();
        for (Refuel r : b.refuels) { double v = r.price(); if (v > 0 && !Double.isInfinite(v)) l.add(new Point(r.when.toLocalDate(), v)); }
        l.sort(java.util.Comparator.comparing(p -> p.day));
        return l;
    }
    static List<Point> since(List<Point> all, LocalDate from) { List<Point> l = new ArrayList<>(); for (Point p : all) if (from == null || !p.day.isBefore(from)) l.add(p); return l; }

    /** Round steps for the lines behind: the lowest, the step, and how many steps. Between 2 and 4 of them. */
    static double[] steps(double low, double high) {
        double room = Math.max(high - low, 1) * 1.15, mid = (low + high) / 2;
        for (double s : new double[] {.5, 1, 2, 5, 10, 20, 50, 100, 200, 500, 1000}) {
            double a = Math.floor(Math.min(low, mid - room / 2) / s) * s;
            int n = (int) Math.ceil((Math.max(high, mid + room / 2) - a) / s - 1e-9);
            if (n <= 4) return new double[] {Math.max(0, a), s, Math.max(2, n)};
        }
        return new double[] {0, high / 2, 2};
    }

    void spans(Ui u, float x, float y, float w, float h, float size) {
        float bw = (w - 20) / 3;
        for (int i = 0; i < 3; i++) { int k = i; u.button(SPANS[i], x + i * (bw + 10), y, bw, h, size, i == span ? u.c.ink : u.c.panel, i == span ? u.c.bg : u.c.ink, () -> { span = k; chosenKm = chosenPrice = -1; }); }
    }

    void draw(Ui u, Book b, LocalDate today, float x, float y, float w, float h, float gap) {
        LocalDate from = MONTHS[span] == 0 ? null : today.minusMonths(MONTHS[span]);
        List<Point> km = since(mileage(b), from), rs = since(prices(b), from);
        // One time scale for both, so that the two can be compared straight down.
        LocalDate first = from;
        LocalDate oldest = today.minusMonths(2); // Little to show yet: then not a year with nothing in it.
        for (Point p : rs) if (p.day.isBefore(oldest)) oldest = p.day;
        for (Point p : km) if (p.day.isBefore(oldest)) oldest = p.day;
        if (first == null || oldest.isAfter(first)) first = oldest;
        float each = (h - gap) / 2;
        double sum = 0;
        for (Point p : km) sum += p.v;
        one(u, x, y, w, each, "Mileage", km, km.isEmpty() ? "" : String.format(Locale.ROOT, "average %.1f", sum / km.size()), "%.1f km/L", first, today, chosenKm, "Shows after two full tanks", "km", k -> chosenKm = k);
        one(u, x, y + each + gap, w, each, "Petrol price", rs, "for 1 litre", "₹%.2f", first, today, chosenPrice, "Shows after your first refuel", "price", k -> chosenPrice = k);
    }

    private static void one(Ui u, float x, float y, float w, float h, String title, List<Point> l, String about, String form, LocalDate first, LocalDate last, int chosen, String none, String name, java.util.function.IntConsumer pick) {
        Theme c = u.c;
        Pen p = u.p;
        u.tile(x, y, w, h);
        float tw = u.line(title, x + 22, y + 12, 32, 44, true, Pen.LEFT, c.ink, w * .4f);
        if (l.isEmpty()) { u.line(none, x + w / 2, y + h / 2 - 10, 29, 40, false, Pen.CENTRE, c.soft, w - 40); return; }
        int at = chosen >= 0 && chosen < l.size() ? chosen : l.size() - 1;
        Point now = l.get(at);
        String v = String.format(Locale.ROOT, form, now.v), day = now.day.format(Screens.SHORT) + (now.day.getYear() == last.getYear() ? "" : " " + now.day.getYear());
        float vw = u.line(v, x + w - 22, y + 12, 32, 44, true, Pen.RIGHT, c.ink, w * .4f), dw = u.line(day, x + w - 22 - vw - 14, y + 14, 26, 44, false, Pen.RIGHT, c.soft, 200);
        float room = w - 44 - tw - 14 - vw - 14 - dw - 20;
        if (p.width(about, 26, false) <= room) u.line(about, x + 22 + tw + 14, y + 14, 26, 44, false, Pen.LEFT, c.soft, room + 1);
        // The lines behind, with their figures
        double low = 1e9, high = 0;
        for (Point q : l) { low = Math.min(low, q.v); high = Math.max(high, q.v); }
        double[] s = steps(low, high);
        float x0 = x + 84, x1 = x + w - 34, top = y + 82, base = y + h - 48;
        for (int i = 0; i <= s[2]; i++) {
            float ly = (float) (base - (base - top) * i / s[2]);
            double t = s[0] + s[1] * i;
            p.box(x0, ly - 1, x1 - x0, 2, 0, i == 0 ? c.rim : c.track);
            u.line(t == Math.rint(t) ? Screens.group(t) : String.valueOf(t), x0 - 14, ly - 17, 25, 34, false, Pen.RIGHT, c.soft, 70);
        }
        // Months under it, as many as have room
        double days = Math.max(1, first.until(last, java.time.temporal.ChronoUnit.DAYS));
        LocalDate m = first.withDayOfMonth(1).plusMonths(1);
        int months = (int) Math.max(1, m.until(last.plusDays(1), java.time.temporal.ChronoUnit.MONTHS) + 1), each = 1;
        for (int k : new int[] {1, 2, 3, 6, 12, 24, 60}) { each = k; if (months * 88f / k <= x1 - x0) break; }
        for (; !m.isAfter(last); m = m.plusMonths(1)) {
            if ((m.getYear() * 12 + m.getMonthValue() - 1) % each != 0) continue; // So that January, which shows the year, is among them.
            float mx = (float) (x0 + (x1 - x0) * first.until(m, java.time.temporal.ChronoUnit.DAYS) / days);
            p.box(mx - 1, base, 2, 8, 0, c.rim);
            if (mx > x1 + 4) continue;
            u.line(m.getMonthValue() == 1 ? String.valueOf(m.getYear()) : m.getMonth().getDisplayName(TextStyle.SHORT, Locale.ENGLISH), mx, base + 9, 25, 34, false, Pen.CENTRE, c.soft, 90);
        }
        float[] f = new float[2 * l.size()];
        for (int i = 0; i < l.size(); i++) { f[2 * i] = (float) (x0 + (x1 - x0) * first.until(l.get(i).day, java.time.temporal.ChronoUnit.DAYS) / days); f[2 * i + 1] = (float) (base - (base - top) * (l.get(i).v - s[0]) / (s[1] * s[2])); }
        if (l.size() > 1) p.track(f, 4, Theme.ACCENT);
        boolean dots = l.size() < 2 || (x1 - x0) / l.size() > 20;
        for (int i = 0; i < l.size(); i++) if (dots && i != at) p.circle(f[2 * i], f[2 * i + 1], 7, Theme.ACCENT);
        p.circle(f[2 * at], f[2 * at + 1], 14, c.panel);
        p.circle(f[2 * at], f[2 * at + 1], 11, Theme.ACCENT);
        // A finger picks the nearest one
        for (int i = 0; i < l.size(); i++) {
            float a = i == 0 ? x0 - 30 : (f[2 * i - 2] + f[2 * i]) / 2, z = i == l.size() - 1 ? x + w : (f[2 * i] + f[2 * i + 2]) / 2;
            int k = i;
            if (z - a > .5f) u.hit(a, y + 58, z - a, h - 58, name + " " + i, () -> pick.accept(k), false);
        }
    }
}
