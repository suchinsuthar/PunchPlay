package app.punchplay.ui;

import app.punchplay.data.Book;
import app.punchplay.ui.Model.Do;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** The home screen, parked and driving, and what is shown above it. */
final class Home extends Screens.Page {
    /** Three columns on one grid of rows: gauge, map and more, and the panel that every page has. */
    private static final float L = 24, LW = 440, X = L + LW + 14, W = 356, HALF = (W - 14) / 2, PX = 848, PW = 408, PHALF = (PW - 14) / 2;
    private static final float R1 = 114, R2 = 244, R3 = 347, R4 = 478, R5 = 609, ROW = 117;
    private static final float DX = L + LW / 2, DY = 352, SIZE = 424;
    private static final String[] SPEEDS = {"0", "20", "40", "60", "80", "100", "120", "140", "160"}, TANK = {"E", "", "½", "", "F"};
    private final Screens s;
    /** Follows the real speed smoothly. */
    private double shown;

    Home(Screens s) { this.s = s; }

    @Override boolean parkedOnly() { return false; }
    @Override boolean side() { return false; }
    @Override int every() { return s.m.driving ? (Math.abs(target() - shown) > .4 ? 33 : 400) : 1000; }
    private double target() { return Double.isNaN(s.m.kmh) ? 0 : s.m.kmh; }

    @Override void draw() {
        if (s.m.driving) driving(); else parked();
        right();
    }

    private void mid(String t, float top, float size, float height, boolean bold, int colour) { s.ui.line(t, DX, top, size, height, bold, Pen.CENTRE, colour, 400); }

    // ---- Left: the time, the gauge, and petrol under it ----
    private void clock() {
        Ui u = s.ui;
        LocalDateTime now = s.m.now();
        boolean d = s.m.driving;
        float w = u.line(Screens.clock(now), L + 4, 24, 74, 76, true, Pen.LEFT, u.c.ink, 220);
        u.line(now.getDayOfWeek().getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH), L + w + 22, 28, 27, 36, true, Pen.LEFT, u.c.ink, LW - w - 104);
        u.line(now.format(Screens.SHORT), L + w + 22, 62, 26, 34, false, Pen.LEFT, u.c.soft, LW - w - 104);
        u.tile(L + LW - 76, 24, 76, 76);
        u.icon(d ? "lock" : "gear", L + LW - 58, 42, 40, 2.2f, d ? u.c.soft : u.c.ink);
        u.hit(L + LW - 80, 20, 84, 84, "Settings", () -> { if (d) s.m.say("Settings open when you stop"); else s.open(s.setup.new Settings()); });
        u.tile(L, R1, LW, R5 - 14 - R1);
    }

    private void parked() {
        clock();
        Ui u = s.ui;
        Theme c = u.c;
        Book b = s.book();
        double left = b.left(), share = left / Book.TANK;
        boolean low = left < Book.RESERVE;
        u.gauge(DX, DY, SIZE, Double.isNaN(left) ? 0 : share, TANK, 3, c.fuel(share), 0);
        if (!u.p.car(DX - 128, 232, 256, 152)) u.icon("car", DX - 70, 234, 140, 1.4f, c.ink);
        if (Double.isNaN(left)) {
            mid("Hi " + s.m.driver(), 444, 56, 66, true, c.ink);
            mid("Add your first petrol", 512, 28, 38, false, c.soft);
        } else {
            mid(Screens.whole(left * b.average(), ""), 400, 120, 108, true, low ? c.alert : c.ink);
            mid(low ? "km left, fill up soon" : "km of petrol left", 514, 30, 40, false, low ? c.alert : c.soft);
        }
        app.punchplay.fuel.Refuel r = b.lastRefuel();
        long ago = r == null ? 0 : java.time.temporal.ChronoUnit.DAYS.between(r.when.toLocalDate(), today(s.m));
        String when = r == null ? "Type your first refuel" : ago <= 0 ? "Last filled today" : ago == 1 ? "Last filled yesterday" : "Last filled " + ago + " days ago";
        // A pump is only worth a button when petrol runs low.
        float w = low ? LW - 154 : LW;
        u.p.box(L, R5, w, ROW, 12, c.ink);
        u.icon("pump", L + 26, R5 + 32, 54, 2, c.face);
        u.line("Add petrol", L + 100, R5 + (low ? 0 : 19), 36, low ? ROW : 44, true, Pen.LEFT, c.face, w - 106);
        if (!low) u.line(when, L + 100, R5 + 63, 27, 34, false, Pen.LEFT, c.night ? 0xFF4A4239 : 0xFFCDD3D8, w - 108);
        u.hit(L, R5, w, ROW, "Add petrol", s.mine::addPetrol);
        if (low) square(L + LW - 140, R5, 140, "nav", "Pump", Theme.ACCENT, Theme.ON_ACCENT, "Pump", () -> s.m.go(Do.SEARCH, "petrol pump"));
    }

    private boolean danger;
    private void driving() {
        clock();
        Ui u = s.ui;
        Theme c = u.c;
        shown += (target() - shown) * .3;
        if (Math.abs(target() - shown) < .4) shown = target();
        int limit = s.m.limit();
        boolean over = limit > 0 && s.m.kmh > limit;
        danger = s.m.tooFast(danger);
        if (danger) { // The whole gauge goes red.
            u.c = Theme.DANGER;
            u.tile(L, R1, LW, R5 - 14 - R1);
        }
        Theme g = u.c;
        u.gauge(DX, DY + 26, SIZE, shown / 160, SPEEDS, 4, danger ? g.ink : c.speed(shown, limit), limit / 160.0);
        mid(Double.isNaN(s.m.kmh) ? "–" : String.valueOf(Math.round(shown)), 296, shown < 99.5 ? 176 : 138, 160, true, over ? g.alert : g.ink);
        mid(Double.isNaN(s.m.kmh) ? "Looking for GPS" : danger ? "Slow down" : over ? "Over " + limit + " km/h" : "km/h", 466, 36, 46, over || danger, over ? g.alert : g.soft);
        u.c = c;
        // Petrol takes the place of the button, which stays shut on the road.
        double left = s.book().left();
        boolean low = left < Book.RESERVE;
        u.tile(L, R5, LW, ROW);
        u.icon("pump", L + 26, R5 + 32, 54, 2, low ? c.alert : c.ink);
        u.line(Double.isNaN(left) ? "Petrol" : Screens.whole(left * s.book().average(), " km left"), L + 100, R5 + 18, 38, 44, true, Pen.LEFT, low ? c.alert : c.ink, LW - 116);
        if (Double.isNaN(left)) { u.line("Add petrol when you stop", L + 100, R5 + 63, 27, 34, false, Pen.LEFT, c.soft, LW - 108); return; }
        if (low) { u.line("Tap to find a petrol pump", L + 100, R5 + 63, 27, 34, false, Pen.LEFT, c.ink, LW - 108); u.hit(L, R5, LW, ROW, "Pump", () -> s.m.go(Do.SEARCH, "petrol pump")); return; }
        u.p.box(L + 100, R5 + 76, LW - 128, 16, 4, c.track);
        u.p.box(L + 100, R5 + 76, (float) ((LW - 128) * Math.min(1, left / Book.TANK)), 16, 4, c.fuel(left / Book.TANK));
    }

    // ---- Middle: weather, map, My Punch, radio ----
    private void right() {
        Ui u = s.ui;
        Theme c = u.c;
        Model m = s.m;
        boolean sky = !m.temp.isEmpty();
        float h = R2 - 14 - 24;
        u.tile(X, 24, W, h);
        u.line(sky ? m.temp : "Weather", X + 26, sky ? 38 : 50, sky ? 84 : 42, sky ? 80 : 52, true, Pen.LEFT, c.ink, W - 120);
        u.icon(m.skyIcon, X + W - 98, 44, 72, 1.8f, c.ink);
        u.line(sky ? m.sky : m.location ? "Needs internet" : "Needs location", X + 28, sky ? 126 : 118, 32, 40, true, Pen.LEFT, sky ? c.ink : c.soft, W - 50);
        if (sky && !m.air.isEmpty()) u.line(m.air, X + 28, 168, 28, 36, false, Pen.LEFT, c.soft, W - 50);
        u.hit(X, 24, W, h, "Weather", () -> { if (m.hours.isEmpty()) m.go(Do.WEATHER); else s.open(new Weather()); });
        // Map, and Android Auto beside it once there is an app for it
        h = R5 - 14 - R2;
        float mw = m.autoButton() ? HALF : W;
        tall(X, h, mw, "nav", "Map", "", c.panel, c.ink, c.soft, "Map", () -> m.go(Do.MAP));
        if (m.autoButton()) tall(X + HALF + 14, h, HALF, "cast", "Auto", m.autoLive ? "Connected" : "", m.autoLive ? c.ink : c.panel, m.autoLive ? c.bg : c.ink, m.autoLive ? c.bg : c.soft, "Android Auto", () -> m.go(Do.OPEN, "5"));
        boolean d = m.driving;
        square(X, R5, HALF, d ? "lock" : "car", "My Punch", c.panel, d ? c.soft : c.ink, "My Punch", () -> { if (d) m.say("My Punch opens when you stop"); else s.mine.enter(); });
        square(X + HALF + 14, R5, HALF, "radio", "Radio", c.panel, c.ink, "Radio", () -> m.go(Do.OPEN, "1"));
        panel();
    }

    private void tall(float x, float h, float w, String icon, String t, String note, int back, int ink, int soft, String name, Runnable go) {
        Ui u = s.ui;
        float size = w > HALF ? 150 : 96, all = size + 74 + (note.isEmpty() ? 0 : 34), y = R2 + (h - all) / 2;
        u.p.box(x, R2, w, h, 12, back);
        u.icon(icon, x + (w - size) / 2, y, size, icon.equals("nav") ? 0 : 1.7f, ink);
        u.line(t, x + w / 2, y + size + 18, w > HALF ? 52 : 40, 56, true, Pen.CENTRE, ink, w - 12);
        if (!note.isEmpty()) u.line(note, x + w / 2, y + size + 74, 26, 34, false, Pen.CENTRE, soft, w - 12);
        u.hit(x, R2, w, h, name, go);
    }

    /** An icon with its name under it. */
    private void square(float x, float y, float w, String icon, String t, int back, int ink, String name, Runnable go) {
        Ui u = s.ui;
        u.p.box(x, y, w, ROW, 12, back);
        u.icon(icon, x + w / 2 - 24, y + 15, 48, icon.equals("nav") || icon.equals("apps") ? 0 : 2, ink);
        u.line(t, x + w / 2, y + 69, 29, 36, false, Pen.CENTRE, ink, w - 10);
        u.hit(x, y, w, ROW, name, go);
    }

    // ---- Right: music and shortcuts, the same beside every page. Only the row under the music differs ----
    void panel() {
        Ui u = s.ui;
        Theme c = u.c;
        Model m = s.m;
        float x = PX, w = PW, x2 = x + PHALF + 14;
        boolean song = !m.song.isEmpty(), d = m.driving, here = s.page() == this;
        float bottom = R3 - 14, y = 138, h = bottom - 18 - y, room = w - 24 - 108;
        u.tile(x, 24, w, bottom - 24);
        u.outside(song ? m.song : m.music || !m.canSongs ? "Music" : "Music buttons", x + 24, 40, 40, 46, true, Pen.LEFT, c.ink, room);
        u.outside(song ? (m.player.isEmpty() ? "Playing" : (m.playing ? "Playing from " : "Paused in ") + m.player) : !m.canSongs && m.playing ? "Playing" : m.music || !m.canSongs ? "Paused" : "Tap to show the song", x + 24, 86, 27, 34, false, Pen.LEFT, c.soft, room);
        u.hit(x, 24, w - 100, y - 30, "Song", () -> { if (m.music || !m.canSongs) m.go(Do.OPEN, "3"); else m.go(Do.ALLOW_MUSIC); });
        // Mute. It turns dark while the sound is off, so that nobody wonders.
        u.p.box(x + w - 96, 40, 80, 80, 10, m.muted ? c.ink : c.bg);
        u.icon("speaker", x + w - 79, 57, 46, 0, m.muted ? c.bg : c.ink);
        u.icon(m.muted ? "cross" : "waves", x + w - 79, 57, 46, 2, m.muted ? c.bg : c.ink);
        u.hit(x + w - 100, 28, 96, 98, m.muted ? "Sound on" : "Mute", () -> m.go(Do.MUTE));
        float side = 124;
        u.icon("prev", x + side / 2 - 34, y + (h - 68) / 2, 68, 0, c.ink);
        u.hit(x + 4, y, side - 4, h, "Previous song", () -> m.go(Do.PREVIOUS));
        u.p.box(x + side, y, w - 2 * side, h, 12, c.bg);
        u.icon(m.playing ? "pause" : "play", x + w / 2 - 44, y + (h - 88) / 2, 88, 0, c.ink);
        u.hit(x + side, y, w - 2 * side, h, "Play or pause", () -> m.go(Do.PLAY));
        u.icon("next", x + w - side / 2 - 34, y + (h - 68) / 2, 68, 0, c.ink);
        u.hit(x + w - side, y, side - 4, h, "Next song", () -> m.go(Do.NEXT));
        if (here) {
            square(x, R3, PHALF, d ? "lock" : "chart", "Report", c.panel, d ? c.soft : c.ink, "Report", () -> { if (d) m.say("The report opens when you stop"); else s.mine.enter(2); });
            square(x2, R3, PHALF, d ? "lock" : "engine", "Engine", c.panel, d ? c.soft : c.ink, "Engine", () -> { if (d) m.say("Engine opens when you stop"); else s.mine.enter(4); });
        } else {
            square(x, R3, PHALF, "nav", "Map", c.panel, c.ink, "Map", () -> m.go(Do.MAP));
            square(x2, R3, PHALF, "home", "Home", c.panel, c.ink, "Home", s::home);
        }
        square(x, R4, PHALF, "phone", "Phone", c.panel, c.ink, "Phone", () -> m.go(Do.OPEN, "0"));
        boolean on = m.phone != null;
        square(x2, R4, PHALF, "bt", "Bluetooth", c.panel, c.ink, "Bluetooth", () -> m.go(Do.BLUETOOTH));
        if (on) { u.p.circle(x2 + PHALF / 2, R4 + 39, 30, c.ink); u.icon("bt", x2 + PHALF / 2 - 20, R4 + 19, 40, 2.2f, c.panel); }
        square(x, R5, PHALF, d ? "lock" : "video", "Videos", c.panel, d ? c.soft : c.ink, "Videos", () -> { if (d) m.say("Videos open when you stop"); else m.go(Do.OPEN, "2"); });
        square(x2, R5, PHALF, "apps", "Apps", c.panel, c.ink, "Apps", () -> { if (!(s.page() instanceof Apps)) s.open(new Apps(-1)); });
    }

    // ---- The next hours ----
    private final class Weather extends Screens.Page {
        @Override boolean parkedOnly() { return false; }
        @Override void draw() {
            Ui u = s.ui;
            Theme c = u.c;
            s.head("Weather", 24, 500);
            u.tile(24, 114, Screens.WIDE, 220);
            u.icon(s.m.skyIcon, 64, 154, 140, 1.8f, s.ui.c.ink);
            u.line(s.m.temp, 240, 140, 120, 120, true, Pen.LEFT, c.ink, 400);
            u.line(s.m.air.isEmpty() ? s.m.sky : s.m.sky + ". " + s.m.air, 244, 262, 36, 44, false, Pen.LEFT, c.soft, 600);
            int n = Math.min(6, s.m.hours.size());
            float w = (Screens.WIDE - 14 * (n - 1f)) / Math.max(1, n);
            for (int i = 0; i < n; i++) {
                Model.Hour h = s.m.hours.get(i);
                float x = 24 + i * (w + 14);
                u.tile(x, 348, w, 378);
                u.line(h.time, x + w / 2, 372, 32, 40, true, Pen.CENTRE, c.ink, w - 10);
                u.icon(h.icon, x + w / 2 - 45, 434, 90, 1.8f, u.c.ink);
                u.line(h.temp, x + w / 2, 550, 60, 70, true, Pen.CENTRE, c.ink, w - 10);
                u.line(h.note, x + w / 2, 636, 24, 40, false, Pen.CENTRE, c.soft, w - 4);
            }
        }
    }

    // ---- All apps. Also used to choose which app a button opens ----
    final class Apps extends Screens.Page {
        final int slot;
        Apps(int slot) { this.slot = slot; }
        @Override boolean parkedOnly() { return slot >= 0; }
        @Override void draw() {
            Ui u = s.ui;
            s.head(slot < 0 ? "Apps" : "App for " + Model.SLOTS[slot], 24, 540);
            if (!s.m.driving) u.button("Get apps", Screens.END - 180, 24, 180, 76, 29, Theme.ACCENT, Theme.ON_ACCENT, () -> s.open(s.setup.new Apps()));
            java.util.List<Model.AppItem> l = s.m.apps;
            int cols = 5, rows = (l.size() + cols - 1) / cols;
            float w = (Screens.WIDE - 14f * (cols - 1)) / cols, h = 190, y0 = u.list(24, 114, Screens.WIDE, 612, rows * (h + 14) - 14);
            for (int i = 0; i < l.size(); i++) {
                Model.AppItem a = l.get(i);
                float x = 24 + i % cols * (w + 14), y = y0 + i / cols * (h + 14);
                if (!u.shows(y, h)) continue;
                u.tile(x, y, w, h);
                u.p.app(a.id, x + w / 2 - 44, y + 24, 88);
                u.outside(a.name, x + w / 2, y + 128, u.p.width(a.name, 26, false) > w - 14 ? 24 : 26, 40, false, Pen.CENTRE, u.c.ink, w - 8);
                u.hit(x, y, w, h, "app " + a.name, () -> {
                    if (slot < 0) { s.m.go(Do.LAUNCH, a.id); return; }
                    s.book().set("app " + slot, a.id);
                    s.saved();
                    s.back();
                    s.m.say(Model.SLOTS[slot] + " now opens " + a.name);
                });
            }
            u.endList();
            if (l.isEmpty()) u.line("Looking for your apps", Screens.MIDDLE, 360, 34, 40, false, Pen.CENTRE, u.c.soft, 800);
        }
    }

    // ---- Above the home screen ----
    private void band() {
        Theme c = Theme.NIGHT;
        Pen p = s.ui.p;
        p.fill(c.bg);
        p.arc(640, 870, 815, 205, 130, 26, c.track);
        for (int i = 0; i <= 60; i++) {
            double a = Math.toRadians(205 + i * 130 / 60.0);
            boolean big = i % 5 == 0;
            float r = big ? 745 : 765;
            p.line((float) (640 + 790 * Math.cos(a)), (float) (870 + 790 * Math.sin(a)), (float) (640 + r * Math.cos(a)), (float) (870 + r * Math.sin(a)), big ? 8 : 4, false, big ? c.ink : c.minor);
        }
    }
    private long since;
    /** For the pictures in the tests: where the hand of the welcome stands. */
    static double still = Double.NaN;

    /** Like switching on a car: the hand goes from 0 to the end and back to 0. */
    final class Welcome extends Screens.Page {
        /** The dial: its middle lies below the car, and both its ends are on the screen. */
        private static final int CX = 640, CY = 668, R = 611, FROM = 201, WIDE = 138;
        private final String line;
        private long from;
        Welcome(String line) { this.line = line; }
        @Override boolean parkedOnly() { return false; }
        /** Seconds since the first picture. A stereo that is still waking up misses nothing. */
        private double time() { return from == 0 ? 0 : (System.nanoTime() - from) / 1e9; }
        @Override int every() { return time() < SWEEP ? 20 : 300; }
        private void hand(double share, float r1, float r2, float thick, int colour) {
            double a = Math.toRadians(FROM + WIDE * share), cos = Math.cos(a), sin = Math.sin(a);
            s.ui.p.line((float) (CX + r1 * cos), (float) (CY + r1 * sin), (float) (CX + r2 * cos), (float) (CY + r2 * sin), thick, thick < 60, colour);
        }
        @Override void draw() {
            if (from == 0) from = System.nanoTime();
            if (time() > 5.5 || s.m.driving) { s.over = null; return; }
            Theme c = Theme.NIGHT;
            Ui u = s.ui;
            double at = Double.isNaN(still) ? sweep(time()) : still;
            u.p.fill(c.bg);
            u.p.arc(CX, CY, R, FROM, WIDE, 24, c.track);
            // Green where it is slow, red where it is fast, as far as the hand has come.
            int parts = 46;
            for (int i = 0; i < parts && (double) i / parts < at; i++) {
                double w = Math.min(1.0 / parts, at - (double) i / parts);
                u.p.arc(CX, CY, R, (float) (FROM + WIDE * (double) i / parts), (float) (WIDE * w + (i < parts - 1 && w * parts > .999 ? .15 : 0)), 24, c.level(1 - (double) i / (parts - 1)));
            }
            for (int i = 0; i <= 32; i++) {
                boolean big = i % 4 == 0;
                double a = Math.toRadians(FROM + WIDE * i / 32.0), cos = Math.cos(a), sin = Math.sin(a);
                float r = big ? 552 : 570;
                u.p.line((float) (CX + 590 * cos), (float) (CY + 590 * sin), (float) (CX + r * cos), (float) (CY + r * sin), big ? 7 : 4, false, big ? c.ink : c.minor);
                if (!big) continue;
                a += Math.toRadians(i == 0 ? 4.6 : i == 32 ? -4.6 : 0); // The hand rests at 0 and must not cover it.
                u.p.text(String.valueOf(i * 5), (float) (CX + 519 * Math.cos(a)), (float) (CY + 519 * Math.sin(a)) + 11, 32, true, Pen.CENTRE, c.soft);
            }
            hand(at, 380, 588, 26, 0x33F06A1D);
            for (int i = 0; i < 8; i++) hand(at, 380 + i * 26, 406 + i * 26, 15 - i * 1.3f, Theme.ACCENT);
            if (!u.p.car(395, 186, 490, 300)) u.icon("car", 510, 206, 260, 1.2f, c.ink);
            u.outside("Hi " + s.m.driver(), 640, 506, 108, 116, true, Pen.CENTRE, c.ink, 1200);
            u.line(line, 640, 630, 42, 52, false, Pen.CENTRE, c.soft, 860);
            u.button("Skip", 1096, 654, 160, 72, 30, c.panel, c.ink, () -> s.over = null);
        }
    }
    private static final double SWEEP = 2.8;
    /** Where the hand is after so many seconds: a moment of rest, up to the end, and back to rest. */
    static double sweep(double seconds) {
        double t = (seconds - .3) / (SWEEP - .3);
        return t <= 0 || t >= 1 ? 0 : (1 - Math.cos(2 * Math.PI * t)) / 2;
    }

    final class Phone extends Screens.Page {
        Phone() { since = System.nanoTime(); }
        @Override boolean parkedOnly() { return false; }
        @Override void draw() {
            if (System.nanoTime() - since > 20_000_000_000L || s.m.driving) { s.over = null; return; }
            Theme c = Theme.NIGHT;
            Ui u = s.ui;
            band();
            u.p.box(540, 176, 200, 300, 34, c.panel);
            u.p.frame(545, 181, 190, 290, 29, 10, c.ink);
            u.icon("bt", 585, 271, 110, 2, Theme.ACCENT);
            u.outside("Take your phone, " + s.m.driver(), 640, 506, 92, 100, true, Pen.CENTRE, c.ink, 1220);
            u.outside((s.m.phone == null ? "Your phone" : s.m.phone) + " is still connected to the car", 640, 616, 38, 46, false, Pen.CENTRE, c.soft, 1200);
            u.hit(0, 0, Ui.W, Ui.H, "Close", () -> s.over = null);
        }
    }

    final class Break extends Screens.Page {
        private final long hours;
        Break(long hours) { this.hours = hours; since = System.nanoTime(); }
        @Override boolean parkedOnly() { return false; }
        @Override void draw() {
            if (System.nanoTime() - since > 60_000_000_000L) { s.over = null; return; }
            Theme c = s.ui.c;
            Ui u = s.ui;
            u.p.fill(0x9E14110F);
            u.p.box(240, 165, 800, 420, 12, c.panel);
            u.p.circle(355, 280, 75, Theme.ACCENT);
            u.icon("cup", 309, 234, 92, 1.8f, Theme.ON_ACCENT);
            u.line("Time for a break", 462, 221, 60, 68, true, Pen.LEFT, c.ink, 560);
            u.line("You have been driving for " + hours + " hours", 462, 297, 34, 42, false, Pen.LEFT, c.soft, 560);
            u.button("Find a tea stop", 280, 437, 464, 116, 38, Theme.ACCENT, Theme.ON_ACCENT, () -> { s.over = null; s.m.go(Do.SEARCH, "tea and coffee"); });
            u.button("OK", 760, 437, 240, 116, 38, c.ink, c.face, () -> s.over = null);
        }
    }

    static LocalDate today(Model m) { return m.now().toLocalDate(); }
}
