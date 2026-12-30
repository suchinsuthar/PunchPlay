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
    private static final float DX = 268, DY = 358, SIZE = 488, K = SIZE / 560;
    private static final String[] RPM = {"0", "1", "2", "3", "4", "5", "6", "7"};
    private final Screens s;
    Engine(Screens s) { this.s = s; }

    private void mid(String t, float y, float size, float height, boolean bold, int colour) { s.ui.line(t, DX, DY - 244 + y * K, size * K, height * K, bold, Pen.CENTRE, colour, 400 * K); }

    /** The three views under the dial. */
    private void views(int on) {
        s.mine.tabs(4);
        String[] n = {"Live", "Check-up", "Plug"};
        for (int i = 0; i < 3; i++) {
            int k = i;
            float w = (488 - 24) / 3f;
            s.ui.button(n[i], 24 + i * (w + 12), 618, w, 108, 30, i == on ? s.ui.c.ink : s.ui.c.panel, i == on ? s.ui.c.bg : s.ui.c.ink, () -> { if (k != on) s.swap(k == 0 ? new Live() : k == 1 ? new Check() : new Plug()); });
        }
    }
    private void dialButton(String t, Runnable go) { s.ui.button(t, DX - 120 * K, DY - 244 + 420 * K, 240 * K, 84 * K, 32 * K, s.ui.c.ink, s.ui.c.face, go); }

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
            float w = (724 - 28) / 3f;
            for (int i = 0; i < 6; i++) {
                Tile t = TILES[i];
                int k = i;
                boolean on = i == chosen;
                float x = 532 + i % 3 * (w + 14), y = 114 + i / 3 * 157;
                double v = car == null ? Double.NaN : t.now.applyAsDouble(car);
                u.p.box(x, y, w, 143, 12, on ? c.ink : c.panel);
                u.line(t.name, x + 20, y + 24, 26, 32, false, Pen.LEFT, on ? (c.night ? 0xFF4A4239 : 0xFFCDD3D8) : c.soft, w - 26);
                float vw = u.line(Double.isNaN(v) ? "–" : String.format(Locale.ROOT, "%." + t.digits + "f", v), x + 20, y + 56, 54, 62, true, Pen.LEFT, on ? c.bg : c.ink, w - 70);
                u.line(t.unit, x + 26 + vw, y + 62, 28, 62, false, Pen.LEFT, on ? c.bg : c.ink, 60);
                u.hit(x, y, w, 143, t.name, () -> chosen = k);
            }
            graph(car, TILES[chosen]);
        }

        private void graph(Car car, Tile t) {
            Ui u = s.ui;
            Theme c = u.c;
            float top = 428;
            u.tile(532, top, 724, Ui.H - 24 - top);
            if (car == null) {
                boolean none = s.m.plug == Model.NO_PLUG;
                u.line(none ? "No OBD plug yet" : "Waiting for the car", 556, top + 30, 40, 50, true, Pen.LEFT, c.ink, 660);
                u.words(none ? "Put an ELM327 plug in the socket under the steering wheel, then choose it here" : s.m.plugNote, 556, top + 88, 28, 38, false, Pen.LEFT, c.soft, 660, 2);
                if (none) u.button("Choose the plug", 556, top + 196, 300, 78, 29, Theme.ACCENT, Theme.ON_ACCENT, () -> s.swap(new Plug()));
                return;
            }
            u.button("All values", 1060, top + 16, 176, 66, 27, c.bg, c.ink, () -> s.open(new All()));
            u.line(t.name + ", last minute", 556, top + 16, 30, 36, true, Pen.LEFT, c.ink, 480);
            u.line(t.help, 556, top + 52, 26, 32, false, Pen.LEFT, c.soft, 500);
            List<double[]> pts = t.graph != null ? car.lastMinute(t.graph) : used(car);
            double lo = t.lo, hi = t.hi;
            for (double[] p : pts) { hi = Math.max(hi, Math.ceil(p[1] / 5) * 5); lo = Math.min(lo, Math.floor(p[1] / 5) * 5); }
            float x0 = 636, x1 = 1228, y0 = top + 112, y1 = top + 258;
            for (int i = 0; i < 3; i++) {
                float y = y0 + (y1 - y0) * i / 2;
                u.p.box(x0, y - 1, x1 - x0, 2, 0, c.bg);
                double v = hi - (hi - lo) * i / 2;
                u.line(v == Math.rint(v) ? String.valueOf((long) v) : String.format(Locale.ROOT, "%.1f", v), x0 - 14, y - 16, 26, 32, false, Pen.RIGHT, c.soft, 80);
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
            u.line("Only what your car really reports", 1256, 24, 27, 76, false, Pen.RIGHT, c.soft, 600);
            Car car = s.m.car;
            u.tile(24, 114, 1232, 612);
            float[] at = {48, 24 + 1232 * .6f - 24, 24 + 1232 * .8f - 24, 1232};
            String[] h = {"Value", "Now", "Lowest since start", "Highest since start"};
            for (int i = 0; i < 4; i++) u.line(h[i], at[i], 114, 26, 56, false, i == 0 ? Pen.LEFT : Pen.RIGHT, c.soft, 420);
            if (car == null) { u.line("The car isn't answering", 640, 380, 34, 44, false, Pen.CENTRE, c.soft, 900); return; }
            List<Pid> l = new ArrayList<>(car.gives());
            float y0 = u.list(24, 170, 1232, 556, l.size() * 68);
            for (int i = 0; i < l.size(); i++) {
                Pid p = l.get(i);
                float y = y0 + i * 68;
                if (!u.shows(y, 68)) continue;
                u.p.box(24, y, 1232, 2, 0, c.bg);
                u.line(p.label, at[0], y, 30, 68, true, Pen.LEFT, c.ink, 500);
                u.line(value(p, car.now(p)), at[1], y, 30, 68, false, Pen.RIGHT, c.ink, 240);
                u.line(value(p, car.low(p)), at[2], y, 30, 68, false, Pen.RIGHT, c.ink, 230);
                u.line(value(p, car.high(p)), at[3], y, 30, 68, false, Pen.RIGHT, c.ink, 230);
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
            // What to do is never cut short: a long one gets a second or third line.
            float[] tall = new float[l.size()];
            float all = 0;
            for (int i = 0; i < l.size(); i++) all += (tall[i] = 80 + 32 * u.count(l.get(i).text, 26, false, 606)) + 14;
            float y = u.list(532, 114, 724, 502, Math.max(0, all - 14));
            for (int i = 0; i < l.size(); i++) {
                Health.Line x = l.get(i);
                boolean good = x.level == Health.GOOD;
                float th = tall[i];
                u.tile(532, y, 724, th);
                u.p.circle(584, y + th / 2, 30, good ? c.ink : x.level == Health.STOP ? c.alert : Theme.ACCENT);
                u.icon(good ? "tick" : "warn", 566, y + th / 2 - 18, 36, 2.6f, good ? c.bg : Theme.ON_ACCENT);
                u.line(x.title, 634, y + 20, 32, 38, true, Pen.LEFT, c.ink, 610);
                u.words(x.text, 634, y + 60, 26, 32, false, Pen.LEFT, c.soft, 606, 9);
                y += th + 14;
            }
            u.endList();
            if (h == null) { u.tile(532, 114, 724, 502); u.words("The check-up reads fault codes, the battery, the engine temperature and the pollution self-tests. It never changes or clears anything in the car.", 894, 270, 32, 44, false, Pen.CENTRE, c.soft, 620, 5); }
            u.button("Older check-ups", 532, 630, 355, 96, 29, c.panel, c.ink, () -> s.open(new Older()));
            u.button("Copy to USB", 901, 630, 355, 96, 29, c.panel, c.ink, () -> s.m.go(Do.USB));
        }
    }

    final class Older extends Screens.Page {
        @Override void draw() {
            Ui u = s.ui;
            Theme c = u.c;
            s.head("Older check-ups", 24, 700);
            List<java.time.LocalDateTime> l = new ArrayList<>(s.book().checkups.descendingKeySet());
            float y0 = u.list(24, 114, 1232, 612, l.size() * 100);
            for (int i = 0; i < l.size(); i++) {
                float y = y0 + i * 100;
                if (!u.shows(y, 90)) continue;
                u.tile(24, y, 1232, 88);
                u.line(Screens.moment(l.get(i), s.m.now()), 48, y, 30, 88, true, Pen.LEFT, c.ink, 420);
                u.outside(s.book().checkups.get(l.get(i)), 480, y, 28, 88, false, Pen.LEFT, c.soft, 750);
            }
            u.endList();
            if (l.isEmpty()) u.line("Nothing yet. Each check-up is kept here", 640, 360, 34, 44, false, Pen.CENTRE, c.soft, 900);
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
            float h = (612 - 3 * 14) / 4f;
            Ui u = s.ui;
            for (int i = 0; i < 4; i++) {
                float y = 114 + i * (h + 14), c = y + h / 2;
                boolean ok = t[i][2].equals("1");
                u.tile(532, y, 724, h);
                u.p.circle(580, c, 26, ok ? u.c.ink : u.c.track);
                if (ok) u.icon("tick", 564, c - 16, 32, 2.8f, u.c.bg);
                u.line(t[i][0], 626, c - 35, 32, 38, true, Pen.LEFT, u.c.ink, 420);
                u.outside(t[i][1], 626, c + 3, 26, 32, false, Pen.LEFT, u.c.soft, i == 0 ? 420 : 610);
                if (i == 0) u.button("Change plug", "Change", 1070, c - 40, 170, 80, 29, u.c.bg, u.c.ink, () -> { choose = true; s.m.go(Do.LIST_PAIRED); });
            }
        }

        private void choose() {
            Ui u = s.ui;
            Theme c = u.c;
            List<String[]> l = new ArrayList<>(s.m.paired);
            l.add(new String[] {"wifi", "Wi-Fi plug", "First join the plug's Wi-Fi in Android's settings"});
            if (s.m.plug != Model.NO_PLUG) l.add(new String[] {"", "No plug", "Speed and trips then come from GPS"});
            u.line("Choose your OBD plug", 536, 114, 34, 60, true, Pen.LEFT, c.ink, 420);
            u.button("Pair a new one", 1000, 114, 256, 66, 29, c.panel, c.ink, () -> s.m.go(Do.BT_SETTINGS));
            float y0 = u.list(532, 194, 724, 532, l.size() * 112);
            for (int i = 0; i < l.size(); i++) {
                String[] p = l.get(i);
                float y = y0 + i * 112;
                if (!u.shows(y, 98)) continue;
                u.tile(532, y, 724, 98);
                u.outside(p[1], 556, y + 13, 32, 38, true, Pen.LEFT, c.ink, 480);
                u.outside(p.length > 2 ? p[2] : "Bluetooth, " + p[0], 556, y + 51, 26, 32, false, Pen.LEFT, c.soft, 520);
                u.button("Use " + p[1], "Use", 1096, y + 14, 144, 70, 29, c.bg, c.ink, () -> { choose = false; if (p[0].isEmpty()) s.m.go(Do.UNPLUG); else s.m.go(Do.PLUG, p[0] + "\t" + p[1]); if (p[0].isEmpty()) choose = true; });
            }
            u.endList();
        }
    }
}
