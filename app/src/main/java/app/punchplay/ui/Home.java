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
        float w = u.line(Screens.clock(now), L + 4, 24, 80, 76, true, Pen.LEFT, u.c.ink, 240);
        String day = now.getDayOfWeek().getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH);
        u.line(day, L + w + 24, 28, 28, 36, true, Pen.LEFT, u.c.ink, LW - w - 26);
        u.line(now.format(DATE), L + w + 24, 62, 26, 34, false, Pen.LEFT, u.c.soft, LW - w - 26);
        u.tile(L, R1, LW, R5 - 14 - R1);
    }
    private static final java.time.format.DateTimeFormatter DATE = java.time.format.DateTimeFormatter.ofPattern("d MMMM", java.util.Locale.ENGLISH);

    private void parked() {
        clock();
        Ui u = s.ui;
        Theme c = u.c;
        Book b = s.book();
        double left = b.left(), share = left / Book.TANK;
        boolean low = left < Book.RESERVE;
        u.gauge(DX, DY, SIZE, Double.isNaN(left) ? 0 : share, TANK, 3, low ? c.alert : Theme.ACCENT, 0);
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
        u.p.box(L, R5, LW, ROW, 12, c.ink);
        u.icon("pump", L + 28, R5 + 32, 54, 2, c.face);
        u.line("Add petrol", L + 108, R5 + 19, 38, 44, true, Pen.LEFT, c.face, LW - 120);
        u.line(r == null ? "Type your first refuel" : ago <= 0 ? "Last filled today" : ago == 1 ? "Last filled yesterday" : "Last filled " + ago + " days ago", L + 108, R5 + 63, 27, 34, false, Pen.LEFT, c.night ? 0xFF4A4239 : 0xFFCDD3D8, LW - 116);
        u.hit(L, R5, LW, ROW, "Add petrol", s.mine::addPetrol);
    }

    private void driving() {
        clock();
        Ui u = s.ui;
        Theme c = u.c;
        shown += (target() - shown) * .3;
        if (Math.abs(target() - shown) < .4) shown = target();
        int limit = s.m.limit();
        boolean over = limit > 0 && s.m.kmh > limit;
        u.gauge(DX, DY + 26, SIZE, shown / 160, SPEEDS, 4, over ? c.alert : Theme.ACCENT, limit / 160.0);
        mid(Double.isNaN(s.m.kmh) ? "–" : String.valueOf(Math.round(shown)), 296, 176, 160, true, over ? c.alert : c.ink);
        mid(Double.isNaN(s.m.kmh) ? "Looking for GPS" : over ? "Over " + limit + " km/h" : "km/h", 466, 36, 46, over, over ? c.alert : c.soft);
        // Petrol takes the place of the button, which stays shut on the road.
        double left = s.book().left();
        boolean low = left < Book.RESERVE;
        u.tile(L, R5, LW, ROW);
        u.icon("pump", L + 28, R5 + 32, 54, 2, low ? c.alert : c.ink);
        u.line(Double.isNaN(left) ? "Petrol" : Screens.whole(left * s.book().average(), " km left"), L + 108, R5 + 18, 38, 44, true, Pen.LEFT, low ? c.alert : c.ink, LW - 124);
        if (Double.isNaN(left)) { u.line("Add petrol when you stop", L + 108, R5 + 63, 27, 34, false, Pen.LEFT, c.soft, LW - 116); return; }
        u.p.box(L + 108, R5 + 76, LW - 136, 16, 4, c.track);
        u.p.box(L + 108, R5 + 76, (float) ((LW - 136) * Math.min(1, left / Book.TANK)), 16, 4, low ? c.alert : Theme.ACCENT);
    }

    // ---- Middle: look, settings, weather, map, papers ----
    private void right() {
        Ui u = s.ui;
        Theme c = u.c;
        Model m = s.m;
        boolean d = m.driving;
        String theme = s.book().get("theme", "auto");
        String word = theme.equals("auto") ? "Auto" : theme.equals("day") ? "Day" : "Night";
        u.tile(X, 24, HALF, 76);
        u.icon(c.night ? "moon" : "sun", X + 26, 44, 36, 2.2f, c.ink);
        u.line(word, X + 76, 24, 29, 76, true, Pen.LEFT, c.ink, HALF - 80);
        u.hit(X, 24, HALF, 76, "Day or night", () -> { s.book().set("theme", theme.equals("auto") ? "day" : theme.equals("day") ? "night" : "auto"); s.saved(); });
        float x2 = X + HALF + 14;
        u.tile(x2, 24, HALF, 76);
        u.icon(d ? "lock" : "gear", x2 + 14, 44, 36, 2.2f, d ? c.soft : c.ink);
        u.line("Settings", x2 + 58, 24, 27, 76, true, Pen.LEFT, d ? c.soft : c.ink, HALF - 62);
        u.hit(x2, 24, HALF, 76, "Settings", () -> { if (d) m.say("Settings open when you stop"); else s.open(s.setup.new Settings()); });
        // Weather
        boolean sky = !m.temp.isEmpty();
        u.tile(X, R1, W, 116);
        u.icon(m.skyIcon, X + 24, R1 + 26, 64, 2, Theme.ACCENT);
        u.line(sky ? m.temp : "Weather", X + 112, R1 + 14, sky ? 50 : 36, 52, true, Pen.LEFT, c.ink, W - 120);
        u.line(sky ? m.sky : m.location ? "Needs internet" : "Needs location", X + 112, R1 + 66, 27, 34, false, Pen.LEFT, c.soft, W - 118);
        u.hit(X, R1, W, 116, "Weather", () -> { if (m.hours.isEmpty()) m.go(Do.WEATHER); else s.open(new Weather()); });
        // Map, and Android Auto beside it once there is an app for it
        float h = R4 - 14 - R2;
        if (m.autoButton()) {
            u.p.box(X, R2, HALF, h, 12, Theme.ACCENT);
            u.icon("nav", X + HALF / 2 - 40, R2 + 28, 80, 0, Theme.ON_ACCENT);
            u.line("Map", X + HALF / 2, R2 + 126, 40, 46, true, Pen.CENTRE, Theme.ON_ACCENT, HALF - 12);
            u.line("Directions", X + HALF / 2, R2 + 172, 26, 32, false, Pen.CENTRE, Theme.ON_ACCENT, HALF - 12);
            u.hit(X, R2, HALF, h, "Map", () -> m.go(Do.MAP));
            int k = m.autoLive ? c.bg : c.ink;
            u.p.box(x2, R2, HALF, h, 12, m.autoLive ? c.ink : c.panel);
            u.icon("cast", x2 + HALF / 2 - 40, R2 + 28, 80, 1.7f, k);
            u.line("Auto", x2 + HALF / 2, R2 + 126, 40, 46, true, Pen.CENTRE, k, HALF - 12);
            u.line(m.autoLive ? "Connected" : "Android Auto", x2 + HALF / 2, R2 + 172, 26, 32, false, Pen.CENTRE, m.autoLive ? c.bg : c.soft, HALF - 12);
            u.hit(x2, R2, HALF, h, "Android Auto", () -> m.go(Do.OPEN, "5"));
        } else {
            u.p.box(X, R2, W, h, 12, Theme.ACCENT);
            u.icon("nav", X + 30, R2 + 52, 116, 0, Theme.ON_ACCENT);
            u.line("Map", X + 172, R2 + 62, 64, 62, true, Pen.LEFT, Theme.ON_ACCENT, 180);
            u.line("Directions", X + 174, R2 + 126, 30, 38, false, Pen.LEFT, Theme.ON_ACCENT, 176);
            u.hit(X, R2, W, h, "Map", () -> m.go(Do.MAP));
        }
        // My Punch, with the paper that ends next
        String due = s.mine.next();
        u.tile(X, R4, W, ROW);
        u.icon(d ? "lock" : "car", X + 24, R4 + 30, 56, 2, d ? c.soft : c.ink);
        u.line("My Punch", X + 104, R4 + 19, 36, 44, true, Pen.LEFT, d ? c.soft : c.ink, W - 112);
        u.line(d ? "Opens when you stop" : due != null ? due : "Trips, costs, papers", X + 104, R4 + 63, 27, 34, false, Pen.LEFT, !d && due != null ? c.alert : c.soft, W - 110);
        u.hit(X, R4, W, ROW, "My Punch", () -> { if (d) m.say("My Punch opens when you stop"); else s.mine.enter(); });
        boolean low = s.book().left() < Book.RESERVE;
        square(X, R5, HALF, "pump", "Pump", low ? Theme.ACCENT : c.panel, low ? Theme.ON_ACCENT : c.ink, "Pump", () -> m.go(Do.SEARCH, "petrol pump"));
        square(x2, R5, HALF, "park", "Parking", c.panel, c.ink, "Parking", () -> m.go(Do.SEARCH, "parking"));
        panel();
    }

    /** An icon with its name under it. */
    private void square(float x, float y, float w, String icon, String t, int back, int ink, String name, Runnable go) {
        Ui u = s.ui;
        u.p.box(x, y, w, ROW, 12, back);
        u.icon(icon, x + w / 2 - 24, y + 15, 48, icon.equals("nav") || icon.equals("apps") ? 0 : 2, ink);
        u.line(t, x + w / 2, y + 69, 29, 36, false, Pen.CENTRE, ink, w - 10);
        u.hit(x, y, w, ROW, name, go);
    }

    // ---- Right: music and shortcuts, the same beside every page. Only the first row differs ----
    void panel() {
        Ui u = s.ui;
        Theme c = u.c;
        Model m = s.m;
        float x = PX, w = PW;
        boolean song = !m.song.isEmpty(), d = m.driving, here = s.page() == this;
        u.tile(x, 24, w, R2 - 14 - 24);
        u.outside(song ? m.song : m.music ? "Music" : "Music buttons", x + 24, 34, 38, 44, true, Pen.LEFT, c.ink, w - 44);
        u.outside(song ? (m.player.isEmpty() ? "Playing" : (m.playing ? "Playing from " : "Paused in ") + m.player) : m.music ? "Tap play to start" : "Tap to show the song", x + 24, 78, 27, 32, false, Pen.LEFT, c.soft, w - 44);
        u.hit(x, 24, w, 90, "Song", () -> { if (m.music) m.go(Do.OPEN, "3"); else m.go(Do.ALLOW_MUSIC); });
        float side = 124, y = 120, h = 98;
        u.icon("prev", x + side / 2 - 28, y + 21, 56, 0, c.ink);
        u.hit(x + 4, y, side - 4, h, "Previous song", () -> m.go(Do.PREVIOUS));
        u.p.box(x + side, y, w - 2 * side, h, 12, c.bg);
        u.icon(m.playing ? "pause" : "play", x + w / 2 - 33, y + 16, 66, 0, c.ink);
        u.hit(x + side, y, w - 2 * side, h, "Play or pause", () -> m.go(Do.PLAY));
        u.icon("next", x + w - side / 2 - 28, y + 21, 56, 0, c.ink);
        u.hit(x + w - side, y, side - 4, h, "Next song", () -> m.go(Do.NEXT));
        u.tile(x, R2, w, R3 - 14 - R2);
        String mute = m.muted ? "Sound on" : "Mute";
        float mw = 62 + u.p.width(mute, 36, true), mx = x + (w - mw) / 2;
        u.icon("speaker", mx, R2 + 22, 46, 0, c.ink);
        u.icon(m.muted ? "waves" : "cross", mx, R2 + 22, 46, 2, c.ink);
        u.line(mute, mx + 62, R2, 36, R3 - 14 - R2, true, Pen.LEFT, c.ink, 260);
        u.hit(x, R2, w, R3 - 14 - R2, mute, () -> m.go(Do.MUTE));
        float x2 = x + PHALF + 14;
        Runnable apps = () -> { if (!(s.page() instanceof Apps)) s.open(new Apps(-1)); };
        if (here) {
            square(x, R3, PHALF, "radio", "Radio", c.panel, c.ink, "Radio", () -> m.go(Do.OPEN, "1"));
            square(x2, R3, PHALF, "apps", "Apps", c.panel, c.ink, "Apps", apps);
        } else {
            square(x, R3, PHALF, "nav", "Map", Theme.ACCENT, Theme.ON_ACCENT, "Map", () -> m.go(Do.MAP));
            square(x2, R3, PHALF, "home", "Home", c.panel, c.ink, "Home", s::home);
        }
        square(x, R4, PHALF, "phone", "Phone", c.panel, c.ink, "Phone", () -> m.go(Do.OPEN, "0"));
        boolean on = m.phone != null;
        square(x2, R4, PHALF, "bt", "Bluetooth", c.panel, c.ink, "Bluetooth", () -> m.go(Do.BLUETOOTH));
        if (on) { u.p.circle(x2 + PHALF / 2, R4 + 39, 30, c.ink); u.icon("bt", x2 + PHALF / 2 - 20, R4 + 19, 40, 2.2f, c.panel); }
        square(x, R5, PHALF, d ? "lock" : "video", "Videos", c.panel, d ? c.soft : c.ink, "Videos", () -> { if (d) m.say("Videos open when you stop"); else m.go(Do.OPEN, "2"); });
        if (here) square(x2, R5, PHALF, "note", "Music", c.panel, c.ink, "Music", () -> m.go(Do.OPEN, "3"));
        else if (m.autoButton()) square(x2, R5, PHALF, "cast", "Auto", m.autoLive ? c.ink : c.panel, m.autoLive ? c.bg : c.ink, "Auto", () -> m.go(Do.OPEN, "5"));
        else square(x2, R5, PHALF, "apps", "Apps", c.panel, c.ink, "Apps", apps);
    }

    // ---- The next hours ----
    private final class Weather extends Screens.Page {
        @Override boolean parkedOnly() { return false; }
        @Override void draw() {
            Ui u = s.ui;
            Theme c = u.c;
            s.head("Weather", 24, 500);
            u.tile(24, 114, Screens.WIDE, 220);
            u.icon(s.m.skyIcon, 64, 154, 140, 1.8f, Theme.ACCENT);
            u.line(s.m.temp, 240, 140, 120, 120, true, Pen.LEFT, c.ink, 400);
            u.line(s.m.sky, 244, 262, 36, 44, false, Pen.LEFT, c.soft, 600);
            int n = Math.min(6, s.m.hours.size());
            float w = (Screens.WIDE - 14 * (n - 1f)) / Math.max(1, n);
            for (int i = 0; i < n; i++) {
                Model.Hour h = s.m.hours.get(i);
                float x = 24 + i * (w + 14);
                u.tile(x, 348, w, 378);
                u.line(h.time, x + w / 2, 372, 32, 40, true, Pen.CENTRE, c.ink, w - 10);
                u.icon(h.icon, x + w / 2 - 45, 434, 90, 1.8f, Theme.ACCENT);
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
            if (!s.m.driving) u.button("Get apps", Screens.END - 190, 24, 190, 76, 30, Theme.ACCENT, Theme.ON_ACCENT, () -> s.open(s.setup.new Apps()));
            java.util.List<Model.AppItem> l = s.m.apps;
            int cols = 5, rows = (l.size() + cols - 1) / cols;
            float w = (Screens.WIDE - 14f * (cols - 1)) / cols, h = 190, y0 = u.list(24, 114, Screens.WIDE, 612, rows * (h + 14) - 14);
            for (int i = 0; i < l.size(); i++) {
                Model.AppItem a = l.get(i);
                float x = 24 + i % cols * (w + 14), y = y0 + i / cols * (h + 14);
                if (!u.shows(y, h)) continue;
                u.tile(x, y, w, h);
                u.p.app(a.id, x + w / 2 - 44, y + 24, 88);
                u.outside(a.name, x + w / 2, y + 128, 26, 40, false, Pen.CENTRE, u.c.ink, w - 14);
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
    private void band(boolean lit) {
        Theme c = Theme.NIGHT;
        Pen p = s.ui.p;
        p.box(0, 0, Ui.W, Ui.H, 0, c.bg);
        p.arc(640, 870, 815, 205, 130, 26, c.track);
        if (lit) p.arc(640, 870, 815, 205, (float) (84 * grow()), 26, Theme.ACCENT);
        for (int i = 0; i <= 60; i++) {
            double a = Math.toRadians(205 + i * 130 / 60.0);
            boolean big = i % 5 == 0;
            float r = big ? 745 : 765;
            p.line((float) (640 + 790 * Math.cos(a)), (float) (870 + 790 * Math.sin(a)), (float) (640 + r * Math.cos(a)), (float) (870 + r * Math.sin(a)), big ? 8 : 4, false, big ? c.ink : c.minor);
        }
    }
    private long since;
    /** From 0 to 1 in the first second and a half. */
    private double grow() { double t = Math.min(1, (System.nanoTime() - since) / 1.5e9); return still ? 1 : 1 - Math.pow(1 - t, 3); }
    /** For the pictures in the tests. */
    static boolean still;

    final class Welcome extends Screens.Page {
        Welcome() { since = System.nanoTime(); }
        @Override boolean parkedOnly() { return false; }
        @Override int every() { return grow() < 1 ? 33 : 300; }
        @Override void draw() {
            if (System.nanoTime() - since > 5_000_000_000L || s.m.driving) { s.over = null; return; }
            Theme c = Theme.NIGHT;
            Ui u = s.ui;
            band(true);
            if (!u.p.car(350, 156, 580, 346)) u.icon("car", 500, 190, 280, 1.2f, c.ink);
            u.outside("Hi " + s.m.driver(), 640, 514, 108, 116, true, Pen.CENTRE, c.ink, 1200);
            int h = s.m.now().getHour();
            u.line(h < 4 ? "Drive safely" : h < 12 ? "Good morning" : h < 17 ? "Good afternoon" : "Good evening", 640, 634, 38, 46, false, Pen.CENTRE, c.soft, 900);
            u.button("Skip", 1096, 654, 160, 72, 30, c.panel, c.ink, () -> s.over = null);
        }
    }

    final class Phone extends Screens.Page {
        Phone() { since = System.nanoTime(); }
        @Override boolean parkedOnly() { return false; }
        @Override void draw() {
            if (System.nanoTime() - since > 20_000_000_000L || s.m.driving) { s.over = null; return; }
            Theme c = Theme.NIGHT;
            Ui u = s.ui;
            band(false);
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
            u.p.box(0, 0, Ui.W, Ui.H, 0, 0x9E14110F);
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
