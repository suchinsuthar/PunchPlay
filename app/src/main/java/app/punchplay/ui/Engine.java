package app.punchplay.ui;

import app.punchplay.obd.Car;
import app.punchplay.obd.Health;
import app.punchplay.obd.Pid;
import app.punchplay.ui.Model.Do;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.ToDoubleFunction;

/** What the OBD plug tells: live values, a check-up, and the plug itself. */
final class Engine {
    private static final float DX = 219, DY = 329, SIZE = 390, K = SIZE / 560;
    private static final String[] RPM = {"0", "1", "2", "3", "4", "5", "6", "7"};
    private final Screens s;
    Engine(Screens s) { this.s = s; }

    private void mid(String t, float y, float size, float height, boolean bold, int colour) { s.ui.line(t, DX, DY - SIZE / 2 + y * K, size * K, height * K, bold, Pen.CENTRE, colour, 400 * K); }

    /** The part right of the dial. */
    private static final float RX = 430, RW = Screens.END - RX, HALF = (RW - 14) / 2;

    /** The views under the dial. */
    private void views(int on) {
        s.mine.tabs(4);
        String[] n = {"Live", "Check-up", "Plug", "All values"};
        for (int i = 0; i < 4; i++) {
            int k = i;
            s.ui.button(n[i], 24 + i % 2 * 202, 558 + i / 2 * 91, 188, 77, 27, i == on ? s.ui.c.ink : s.ui.c.panel, i == on ? s.ui.c.bg : s.ui.c.ink, () -> { if (k == 3) s.open(new All()); else if (k != on) s.swap(k == 0 ? new Live() : k == 1 ? new Check() : new Plug()); });
        }
    }
    private void dialButton(String t, Runnable go) { s.ui.button(t, DX - 120 * K, DY - SIZE / 2 + 420 * K, 240 * K, 84 * K, 32 * K, s.ui.c.ink, s.ui.c.face, go); }

    static String value(Pid p, double v) {
        if (Double.isNaN(v)) return "–";
        if (p == Pid.RUN_TIME) return Math.round(v / 60) + " min";
        String n = p == Pid.VOLTS || p == Pid.FUEL_RATE ? String.format(Locale.ROOT, "%.1f", v) : p == Pid.LAMBDA ? String.format(Locale.ROOT, "%.2f", v) : p == Pid.TRIM_SHORT || p == Pid.TRIM_LONG ? String.format(Locale.ROOT, "%+.0f", v) : Screens.group(v);
        return n + (p.unit.isEmpty() || p.unit.equals("%") || p.unit.equals("°") ? p.unit : " " + p.unit);
    }

    // ---- Live ----
    private static final class Tile {
        final String name, unit, help; final int digits; final double lo, hi; final Pid graph; final ToDoubleFunction<Car> now;
        Tile(String name, String unit, int digits, double lo, double hi, String help, Pid graph, ToDoubleFunction<Car> now) { this.name = name; this.unit = unit; this.digits = digits; this.lo = lo; this.hi = hi; this.help = help; this.graph = graph; this.now = now; }
    }
    private static final Tile[] TILES = {
        new Tile("Temperature", "°C", 0, 40, 120, "Usual when warm: 80 to 105 °C", Pid.COOLANT, c -> c.now(Pid.COOLANT)),
        new Tile("Battery", "V", 1, 11, 16, "Usual with the engine on: 13.5 to 14.8 V", Pid.VOLTS, Car::battery),
        new Tile("Petrol use", "L/h", 1, 0, 6, "Usual at idle: under 1 L/h", null, Car::litresPerHour),
        new Tile("Load", "%", 0, 0, 100, "How hard the engine works", Pid.LOAD, c -> c.now(Pid.LOAD)),
        new Tile("Throttle", "%", 0, 0, 100, "How far the air valve is open", Pid.THROTTLE, c -> c.now(Pid.THROTTLE)),
        new Tile("Intake air", "°C", 0, 0, 80, "Warmth of the air going in", Pid.INTAKE_TEMP, c -> c.now(Pid.INTAKE_TEMP)),
    };
    private int chosen;
    /** Petrol use is worked out here, so its last minute is kept here as well: time and value. */
    private final java.util.ArrayDeque<double[]> use = new java.util.ArrayDeque<>();
    private double needle;

    final class Live extends Screens.Page {
        @Override int every() { return s.m.car != null ? 300 : 1000; }
        @Override void draw() {
            Ui u = s.ui;
            Theme c = u.c;
            views(0);
            Car car = s.m.car;
            double rpm = car == null ? Double.NaN : car.now(Pid.RPM);
            needle = Double.isNaN(rpm) ? 0 : needle + (rpm - needle) * .6;
            s.dial(DX, DY, SIZE, needle / 7000, RPM, 4, needle > 6000 ? c.alert : Theme.ACCENT, 6000 / 7000.0);
            mid(Double.isNaN(rpm) ? "–" : Screens.group(Math.round(rpm / 10) * 10), 196, 130, 150, true, c.ink);
            mid("rpm", 334, 34, 40, false, c.soft);
            mid("× 1000", 450, 28, 32, false, c.soft);
            for (int i = 0; i < 6; i++) {
                Tile t = TILES[i];
                int k = i;
                boolean on = i == chosen;
                float x = RX + i % 2 * (HALF + 14), y = 114 + i / 2 * 126;
                double v = car == null ? Double.NaN : t.now.applyAsDouble(car);
                u.p.box(x, y, HALF, 112, 12, on ? c.ink : c.panel);
                u.line(t.name, x + 18, y + 12, 25, 32, false, Pen.LEFT, on ? (c.night ? 0xFF4A4239 : 0xFFCDD3D8) : c.soft, HALF - 26);
                float vw = u.line(Double.isNaN(v) ? "–" : String.format(Locale.ROOT, "%." + t.digits + "f", v), x + 18, y + 44, 48, 56, true, Pen.LEFT, on ? c.bg : c.ink, HALF - 70);
                u.line(t.unit, x + 24 + vw, y + 48, 27, 56, false, Pen.LEFT, on ? c.bg : c.ink, 60);
                u.hit(x, y, HALF, 112, t.name, () -> chosen = k);
            }
            graph(car, TILES[chosen]);
        }

        private void graph(Car car, Tile t) {
            Ui u = s.ui;
            Theme c = u.c;
            float top = 492;
            u.tile(RX, top, RW, Ui.H - 24 - top);
            if (car == null) {
                boolean none = s.m.plug == Model.NO_PLUG;
                u.line(none ? "No OBD plug yet" : "Waiting for the car", RX + 22, top + 14, 34, 42, true, Pen.LEFT, c.ink, RW - 40);
                u.words(none ? "Put an ELM327 plug in the car's OBD socket, then choose it here" : s.m.plugNote, RX + 22, top + 60, 26, 34, false, Pen.LEFT, c.soft, RW - 40, 2);
                if (none) u.button("Choose the plug", RX + 22, top + 144, 280, 72, 28, Theme.ACCENT, Theme.ON_ACCENT, () -> s.swap(new Plug()));
                return;
            }
            u.line(t.name + ", last minute", RX + 22, top + 12, 28, 34, true, Pen.LEFT, c.ink, RW - 40);
            u.line(t.help, RX + 22, top + 46, 24, 30, false, Pen.LEFT, c.soft, RW - 36);
            List<double[]> pts = t.graph != null ? car.lastMinute(t.graph) : used(car);
            double lo = t.lo, hi = t.hi;
            for (double[] p : pts) { hi = Math.max(hi, Math.ceil(p[1] / 5) * 5); lo = Math.min(lo, Math.floor(p[1] / 5) * 5); }
            float x0 = RX + 84, x1 = RX + RW - 26, y0 = top + 98, y1 = top + 212;
            for (int i = 0; i < 3; i++) {
                float y = y0 + (y1 - y0) * i / 2;
                u.p.box(x0, y - 1, x1 - x0, 2, 0, c.bg);
                double v = hi - (hi - lo) * i / 2;
                u.line(v == Math.rint(v) ? String.valueOf((long) v) : String.format(Locale.ROOT, "%.1f", v), x0 - 12, y - 16, 24, 32, false, Pen.RIGHT, c.soft, 66);
            }
            if (pts.size() < 2) return;
            float[] f = new float[pts.size() * 2];
            for (int i = 0; i < pts.size(); i++) { f[2 * i] = (float) (x1 - pts.get(i)[0] / 60000 * (x1 - x0)); f[2 * i + 1] = (float) (y1 - (pts.get(i)[1] - lo) / (hi - lo) * (y1 - y0)); }
            u.p.track(f, 4, Theme.ACCENT);
            u.p.circle(f[f.length - 2], f[f.length - 1], 9, c.panel);
            u.p.circle(f[f.length - 2], f[f.length - 1], 7, Theme.ACCENT);
        }
    }

    /** Called about once a second while the car answers. */
    void note(double litresPerHour) {
        long now = System.nanoTime() / 1_000_000;
        synchronized (use) { if (!Double.isNaN(litresPerHour)) use.addLast(new double[] {now, litresPerHour}); while (!use.isEmpty() && now - use.peekFirst()[0] > 60000) use.removeFirst(); }
    }
    private List<double[]> used(Car car) {
        List<double[]> out = new ArrayList<>();
        long now = System.nanoTime() / 1_000_000;
        synchronized (use) { for (double[] d : use) if (now - d[0] <= 60000) out.add(new double[] {now - d[0], d[1]}); }
        return out;
    }

    // ---- Everything the car tells ----
    final class All extends Screens.Page {
        @Override void draw() {
            Ui u = s.ui;
            Theme c = u.c;
            s.head("All values", 24, 400);
            u.line("Only what your car reports", Screens.END - 6, 24, 27, 76, false, Pen.RIGHT, c.soft, 420);
            Car car = s.m.car;
            u.tile(24, 114, Screens.WIDE, 612);
            float[] at = {48, 570, 710, Screens.END - 24};
            String[] h = {"Value", "Now", "Lowest", "Highest"};
            for (int i = 0; i < 4; i++) u.line(h[i], at[i], 114, 26, 56, false, i == 0 ? Pen.LEFT : Pen.RIGHT, c.soft, 420);
            if (car == null) { u.line("The car isn't answering", Screens.MIDDLE, 380, 34, 44, false, Pen.CENTRE, c.soft, 900); return; }
            List<Pid> l = new ArrayList<>(car.gives());
            float y0 = u.list(24, 170, Screens.WIDE, 556, l.size() * 68);
            for (int i = 0; i < l.size(); i++) {
                Pid p = l.get(i);
                float y = y0 + i * 68;
                if (!u.shows(y, 68)) continue;
                u.p.box(24, y, Screens.WIDE, 2, 0, c.bg);
                u.line(p.label, at[0], y, 29, 68, true, Pen.LEFT, c.ink, 390);
                u.line(value(p, car.now(p)), at[1], y, 28, 68, false, Pen.RIGHT, c.ink, 150);
                u.line(value(p, car.low(p)), at[2], y, 28, 68, false, Pen.RIGHT, c.ink, 130);
                u.line(value(p, car.high(p)), at[3], y, 28, 68, false, Pen.RIGHT, c.ink, 130);
            }
            u.endList();
        }
    }

    // ---- Check-up ----
    final class Check extends Screens.Page {
        @Override void draw() {
            Ui u = s.ui;
            Theme c = u.c;
            views(1);
            Health h = s.m.health;
            int n = h == null ? 0 : h.toLookAt();
            boolean stop = h != null && h.worst() == Health.STOP;
            s.dial(DX, DY, SIZE, h == null ? 0 : 1, Screens.PLAIN, 3, stop ? c.alert : Theme.ACCENT, 0);
            if (h == null) {
                mid(s.m.checking ? "Checking" : "Check-up", 196, 64, 80, true, c.ink);
                mid(s.m.checking ? "This takes a few seconds" : s.m.car == null ? "Needs the OBD plug" : "Looks for fault codes", 290, 28, 36, false, c.soft);
            } else {
                if (n == 0) u.icon("tick", DX - 60, DY - 244 + 130 * K, 120, 2.6f, c.ink); else mid(String.valueOf(n), 130, 170, 150, true, stop ? c.alert : c.ink);
                mid(n == 0 ? "All good" : n == 1 ? "thing to look at" : "things to look at", 296, 36, 42, true, c.ink);
                mid(stop ? "Stop safely" : s.m.healthAt == null ? "You can drive" : Screens.moment(s.m.healthAt, s.m.now()), 346, 28, 34, false, stop ? c.alert : c.soft);
            }
            dialButton(s.m.checking ? "Checking" : h == null ? "Check now" : "Check again", () -> { if (s.m.car == null) s.m.say("Switch the ignition on and wait for the plug"); else if (!s.m.checking) s.m.go(Do.CHECK); });
            List<Health.Line> l = h == null ? new ArrayList<>() : h.lines;
            // What to do is never cut short: a long one gets more lines.
            float[] tall = new float[l.size()];
            float all = 0, room = RW - 118;
            for (int i = 0; i < l.size(); i++) all += (tall[i] = 32 + 36 * u.count(l.get(i).title, 30, true, room) + 32 * u.count(l.get(i).text, 26, false, room)) + 14;
            float y = u.list(RX, 114, RW, 512, Math.max(0, all - 14));
            for (int i = 0; i < l.size(); i++) {
                Health.Line x = l.get(i);
                boolean good = x.level == Health.GOOD;
                float th = tall[i];
                u.tile(RX, y, RW, th);
                u.p.circle(RX + 50, y + th / 2, 28, good ? c.ink : x.level == Health.STOP ? c.alert : Theme.ACCENT);
                u.icon(good ? "tick" : "warn", RX + 33, y + th / 2 - 17, 34, 2.6f, good ? c.bg : Theme.ON_ACCENT);
                int k = u.words(x.title, RX + 98, y + 14, 30, 36, true, Pen.LEFT, c.ink, room, 9);
                u.words(x.text, RX + 98, y + 14 + 36 * k + 3, 26, 32, false, Pen.LEFT, c.soft, room, 9);
                y += th + 14;
            }
            u.endList();
            if (h == null) { u.tile(RX, 114, RW, 512); u.words("The check-up reads fault codes, the battery, the engine temperature and the pollution self-tests. It never changes or clears anything in the car.", RX + RW / 2, 240, 30, 42, false, Pen.CENTRE, c.soft, RW - 60, 7); }
            u.button("Older check-ups", RX, 640, HALF, 86, 27, c.panel, c.ink, () -> s.open(new Older()));
            u.button("Copy to USB", RX + HALF + 14, 640, HALF, 86, 27, c.panel, c.ink, () -> s.m.go(Do.USB));
        }
    }

    final class Older extends Screens.Page {
        @Override void draw() {
            Ui u = s.ui;
            Theme c = u.c;
            s.head("Older check-ups", 24, 700);
            List<java.time.LocalDateTime> l = new ArrayList<>(s.book().checkups.descendingKeySet());
            float y0 = u.list(24, 114, Screens.WIDE, 612, l.size() * 100);
            for (int i = 0; i < l.size(); i++) {
                float y = y0 + i * 100;
                if (!u.shows(y, 90)) continue;
                u.tile(24, y, Screens.WIDE, 88);
                u.line(Screens.moment(l.get(i), s.m.now()), 48, y, 29, 88, true, Pen.LEFT, c.ink, 300);
                u.outside(s.book().checkups.get(l.get(i)), 360, y, 27, 88, false, Pen.LEFT, c.soft, 490);
            }
            u.endList();
            if (l.isEmpty()) u.line("Nothing yet. Each check-up is kept here", Screens.MIDDLE, 360, 34, 44, false, Pen.CENTRE, c.soft, 900);
        }
    }

    // ---- The plug ----
    final class Plug extends Screens.Page {
        private boolean choose = s.m.plug == Model.NO_PLUG;
        Plug() { s.m.go(Do.LIST_PAIRED); }
        @Override void draw() {
            Ui u = s.ui;
            Theme c = u.c;
            Model m = s.m;
            views(2);
            int n = m.car == null ? 0 : m.car.gives().size();
            s.dial(DX, DY, SIZE, m.plug / 3.0, Screens.PLAIN, 3, Theme.ACCENT, 0);
            if (m.plug == Model.READY) { mid(String.valueOf(n), 150, 130, 150, true, c.ink); mid("values from your car", 296, 34, 40, true, c.ink); mid("Read again and again", 344, 28, 34, false, c.soft); }
            else { mid(m.plug == Model.NO_PLUG ? "No plug" : m.plug == Model.CONNECTING ? "Connecting" : "Plug is OK", 200, 62, 80, true, c.ink); mid(m.plug == Model.PLUG_ONLY ? "Switch the ignition on" : m.plug == Model.NO_PLUG ? "Choose it on the right" : "This can take a minute", 290, 28, 36, false, c.soft); }
            if (m.plug != Model.NO_PLUG) dialButton("Test again", () -> m.go(Do.PLUG_AGAIN));
            if (choose) choose(); else steps();
        }

        private void steps() {
            Model m = s.m;
            String[][] t = {{"Connection", m.plugName, m.plug >= Model.PLUG_ONLY ? "1" : "0"}, {"Plug", m.plug >= Model.PLUG_ONLY ? "It answers as an ELM327" : m.plugNote, m.plug >= Model.PLUG_ONLY ? "1" : "0"},
                {"Car", m.plug == Model.READY ? "The ignition is on and the engine answers" : "Switch the ignition on", m.plug == Model.READY ? "1" : "0"}, {"Connect by itself", "At every start, and again if it drops", "1"}};
            float h = (612 - 3 * 14) / 4f, room = RW - 100;
            Ui u = s.ui;
            for (int i = 0; i < 4; i++) {
                float y = 114 + i * (h + 14), c = y + h / 2;
                boolean ok = t[i][2].equals("1");
                u.tile(RX, y, RW, h);
                u.p.circle(RX + 42, c, 26, ok ? u.c.ink : u.c.track);
                if (ok) u.icon("tick", RX + 26, c - 16, 32, 2.8f, u.c.bg);
                int lines = u.count(t[i][1], 26, false, room);
                float y0 = c - (40 + 32 * lines) / 2f;
                u.line(t[i][0], RX + 84, y0, 31, 38, true, Pen.LEFT, u.c.ink, i == 0 ? 180 : room);
                if (i == 0) u.outside(t[i][1], RX + 84, y0 + 40, 26, 32, false, Pen.LEFT, u.c.soft, 180); else u.words(t[i][1], RX + 84, y0 + 40, 26, 32, false, Pen.LEFT, u.c.soft, room, 3);
                if (i == 0) u.button("Change plug", "Change", RX + RW - 154, c - 38, 138, 76, 27, u.c.bg, u.c.ink, () -> { choose = true; s.m.go(Do.LIST_PAIRED); });
            }
        }

        private void choose() {
            Ui u = s.ui;
            Theme c = u.c;
            List<String[]> l = new ArrayList<>(s.m.paired);
            l.add(new String[] {"wifi", "Wi-Fi plug", "First join the plug's Wi-Fi in Android's settings"});
            if (s.m.plug != Model.NO_PLUG) l.add(new String[] {"", "No plug", "Speed and trips then come from GPS"});
            u.line("Choose the plug", RX + 4, 114, 32, 66, true, Pen.LEFT, c.ink, 240);
            u.button("Pair a new one", RX + RW - 186, 114, 186, 66, 25, c.panel, c.ink, () -> s.m.go(Do.BT_SETTINGS));
            float y0 = u.list(RX, 194, RW, 532, l.size() * 122);
            for (int i = 0; i < l.size(); i++) {
                String[] p = l.get(i);
                float y = y0 + i * 122;
                if (!u.shows(y, 108)) continue;
                u.tile(RX, y, RW, 108);
                boolean two = p.length > 2;
                u.outside(p[1], RX + 20, y + (two ? 6 : 16), 30, 36, true, Pen.LEFT, c.ink, 296);
                if (two) u.words(p[2], RX + 20, y + 42, 24, 29, false, Pen.LEFT, c.soft, 296, 3); else u.outside(p[0], RX + 20, y + 54, 25, 32, false, Pen.LEFT, c.soft, 296);
                u.button("Use " + p[1], "Use", RX + RW - 116, y + 18, 102, 72, 28, c.bg, c.ink, () -> { choose = false; if (p[0].isEmpty()) s.m.go(Do.UNPLUG); else s.m.go(Do.PLUG, p[0] + "\t" + p[1]); if (p[0].isEmpty()) choose = true; });
            }
            u.endList();
        }
    }
}
