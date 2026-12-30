package app.punchplay.ui;

import app.punchplay.data.Book;
import app.punchplay.ui.Model.Do;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** The home screen, parked and driving, and what is shown above it. */
final class Home extends Screens.Page {
    private static final float DX = 334, DY = 375, SIZE = 620, K = SIZE / 560;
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

    private void mid(String t, float y, float size, float height, boolean bold, int colour) { s.ui.line(t, DX, DY - 310 + y * K, size * K, height * K, bold, Pen.CENTRE, colour, 400 * K); }

    private void parked() {
        Ui u = s.ui;
        Theme c = u.c;
        Book b = s.book();
        double left = b.left(), share = left / Book.TANK;
        boolean low = left < Book.RESERVE;
        s.dial(DX, DY, SIZE, Double.isNaN(left) ? 0 : share, TANK, 3, low ? c.alert : Theme.ACCENT, 0);
        if (!u.p.car(DX - 310 + 133 * K, DY - 310 + 106 * K, 294 * K, 175 * K)) u.icon("car", DX - 75, DY - 175, 150, 1.4f, c.ink);
        if (Double.isNaN(left)) {
            mid("Hi " + s.m.driver(), 296, 60, 64, true, c.ink);
            mid("Add your first petrol", 372, 26, 34, false, c.soft);
        } else {
            mid(Screens.whole(left * b.average(), ""), 290, 112, 96, true, low ? c.alert : c.ink);
            mid(low ? "km left, fill up soon" : "km of petrol left", 390, 28, 34, false, low ? c.alert : c.soft);
        }
        u.button("Add petrol", DX - 105 * K, DY - 310 + 442 * K, 210 * K, 62 * K, 27 * K, c.ink, c.face, s.mine::addPetrol);
    }

    private void driving() {
        Theme c = s.ui.c;
        shown += (target() - shown) * .3;
        if (Math.abs(target() - shown) < .4) shown = target();
        int limit = s.m.limit();
        boolean over = limit > 0 && s.m.kmh > limit;
        int ink = over ? c.alert : c.ink;
        s.dial(DX, DY, SIZE, shown / 160, SPEEDS, 4, over ? c.alert : Theme.ACCENT, limit / 160.0);
        mid(Double.isNaN(s.m.kmh) ? "–" : String.valueOf(Math.round(shown)), 166, 190, 160, true, ink);
        mid(Double.isNaN(s.m.kmh) ? "Looking for GPS" : over ? "Over " + limit + " km/h" : "km/h", 334, 32, 38, over, over ? c.alert : c.soft);
        double left = s.book().left();
        if (Double.isNaN(left)) return;
        boolean low = left < Book.RESERVE;
        mid(Screens.whole(left * s.book().average(), " km"), 414, 40, 44, true, low ? c.alert : c.ink);
        float x = DX - 100 * K, y = DY - 310 + 468 * K;
        s.ui.p.box(x, y, 200 * K, 16 * K, 4, c.track);
        s.ui.p.box(x, y, (float) (200 * K * Math.min(1, left / Book.TANK)), 16 * K, 4, low ? c.alert : Theme.ACCENT);
        mid("petrol", 490, 26, 30, false, c.soft);
    }

    // ---- The buttons on the right ----
    private static final float X = 668, W = 588;

    private void right() {
        Ui u = s.ui;
        Theme c = u.c;
        Model m = s.m;
        LocalDateTime now = m.now();
        // Clock, day or night, settings
        float w = u.line(Screens.clock(now), X, 24, 62, 64, true, Pen.LEFT, c.ink, 200);
        u.line(now.format(Screens.DAY), X + w + 20, 24, 27, 64, false, Pen.LEFT, c.ink, 190);
        String theme = s.book().get("theme", "auto");
        String word = theme.equals("auto") ? "Auto" : theme.equals("day") ? "Day" : "Night";
        float bw = 134;
        u.tile(X + W - 80 - bw, 26, bw, 60);
        u.icon(c.night ? "moon" : "sun", X + W - 80 - bw + 16, 40, 32, 2.2f, c.ink);
        u.line(word, X + W - 80 - bw + 58, 26, 27, 60, false, Pen.LEFT, c.ink, 74);
        u.hit(X + W - 80 - bw, 20, bw, 72, "Day or night", () -> { s.book().set("theme", theme.equals("auto") ? "day" : theme.equals("day") ? "night" : "auto"); s.saved(); });
        u.tile(X + W - 68, 26, 68, 60);
        u.icon("gear", X + W - 52, 38, 36, 2.2f, c.ink);
        u.hit(X + W - 74, 20, 80, 72, "Settings", () -> { if (m.driving) m.say("Settings open when you stop"); else s.open(s.setup.new Settings()); });
        // Weather and phone
        float hw = (W - 14) / 2;
        u.tile(X, 102, hw, 124);
        u.icon(m.skyIcon, X + 18, 134, 60, 2, Theme.ACCENT);
        boolean sky = !m.temp.isEmpty();
        u.line(sky ? m.temp : "Weather", X + 92, sky ? 125 : 128, sky ? 44 : 32, sky ? 48 : 38, true, Pen.LEFT, c.ink, hw - 100);
        u.line(sky ? m.sky : m.location ? "Needs internet" : "Needs location", X + 92, sky ? 173 : 166, 26, 30, false, Pen.LEFT, c.soft, hw - 98);
        u.hit(X, 102, hw, 124, "Weather", () -> { if (m.hours.isEmpty()) m.go(Do.WEATHER); else s.open(new Weather()); });
        float x2 = X + hw + 14;
        u.tile(x2, 102, hw, 124);
        u.p.circle(x2 + 50, 164, 32, m.phone != null ? c.ink : c.bg);
        u.icon("bt", x2 + 30, 144, 40, 2.2f, m.phone != null ? c.face : c.ink);
        u.outside(m.phone != null ? m.phone : "Bluetooth", x2 + 96, 130, 32, 38, true, Pen.LEFT, c.ink, hw - 104);
        u.line(m.phone != null ? "Connected" : "Open", x2 + 96, 168, 26, 30, false, Pen.LEFT, c.soft, hw - 104);
        u.hit(x2, 102, hw, 124, "Bluetooth", () -> m.go(Do.BLUETOOTH));
        // Map and music
        if (m.autoButton()) {
            u.p.box(X, 240, 184, 98, 12, Theme.ACCENT);
            u.icon("nav", X + 16, 262, 54, 0, Theme.ON_ACCENT);
            u.line("Map", X + 82, 240, 42, 98, true, Pen.LEFT, Theme.ON_ACCENT, 96);
            u.hit(X, 240, 184, 98, "Map", () -> m.go(Do.MAP));
            u.p.box(X, 352, 184, 98, 12, m.autoLive ? c.ink : c.panel);
            u.icon("cast", X + 16, 375, 52, 2, m.autoLive ? c.bg : c.ink);
            u.line("Auto", X + 82, 352, 36, 98, true, Pen.LEFT, m.autoLive ? c.bg : c.ink, 96);
            u.hit(X, 352, 184, 98, "Android Auto", () -> m.go(Do.OPEN, "5"));
        } else {
            u.p.box(X, 240, 184, 210, 12, Theme.ACCENT);
            u.icon("nav", X + 20, 258, 90, 0, Theme.ON_ACCENT);
            u.line("Map", X + 20, 380, 54, 54, true, Pen.LEFT, Theme.ON_ACCENT, 150);
            u.hit(X, 240, 184, 210, "Map", () -> m.go(Do.MAP));
        }
        float mx = X + 198, mw = W - 198;
        u.tile(mx, 240, mw, 210);
        boolean song = !m.song.isEmpty();
        u.outside(song ? m.song : m.music ? "Music" : "Music buttons", mx + 22, 256, 34, 40, true, Pen.LEFT, c.ink, mw - 40);
        u.outside(song ? (m.player.isEmpty() ? "Playing" : (m.playing ? "Playing from " : "Paused in ") + m.player) : m.music ? "Tap play to start" : "Tap here to show song names", mx + 22, 296, 26, 28, false, Pen.LEFT, c.soft, mw - 36);
        u.hit(mx, 240, mw, 90, "Song", () -> { if (m.music) m.go(Do.OPEN, "3"); else m.go(Do.ALLOW_MUSIC); });
        float by = 334;
        u.icon("prev", mx + 40, by + 26, 52, 0, c.ink);
        u.hit(mx + 12, by, 112, 104, "Previous song", () -> m.go(Do.PREVIOUS));
        u.p.box(mx + mw / 2 - 65, by, 130, 104, 12, c.bg);
        u.icon(m.playing ? "pause" : "play", mx + mw / 2 - 31, by + 21, 62, 0, c.ink);
        u.hit(mx + mw / 2 - 65, by, 130, 104, "Play or pause", () -> m.go(Do.PLAY));
        u.icon("next", mx + mw - 92, by + 26, 52, 0, c.ink);
        u.hit(mx + mw - 124, by, 112, 104, "Next song", () -> m.go(Do.NEXT));
        // Eight buttons
        boolean d = m.driving;
        small(0, 0, "phone", "Phone", false, () -> m.go(Do.OPEN, "0"));
        small(1, 0, "radio", "Radio", false, () -> m.go(Do.OPEN, "1"));
        small(2, 0, d ? "lock" : "video", "Videos", d, () -> { if (d) m.say("Videos open when you stop"); else m.go(Do.OPEN, "2"); });
        small(3, 0, "speaker", m.muted ? "Sound on" : "Mute", false, () -> m.go(Do.MUTE));
        small(0, 1, "pump", "Pump", false, () -> m.go(Do.SEARCH, "petrol pump"));
        small(1, 1, "park", "Parking", false, () -> m.go(Do.SEARCH, "parking"));
        small(2, 1, d ? "lock" : "car", "My Punch", d, () -> { if (d) m.say("My Punch opens when you stop"); else s.mine.enter(); });
        small(3, 1, "apps", "Apps", false, () -> s.open(new Apps(-1)));
        if (!d && s.mine.due()) u.p.circle(X + 2 * 150.5f + 136.5f - 22, 602 + 22, 8, Theme.ACCENT);
    }

    // ---- The same music and shortcuts beside every other page ----
    void panel() {
        Ui u = s.ui;
        Theme c = u.c;
        Model m = s.m;
        float x = 884, w = 372;
        boolean song = !m.song.isEmpty(), d = m.driving;
        u.tile(x, 24, w, 244);
        u.outside(song ? m.song : m.music ? "Music" : "Music buttons", x + 22, 38, 36, 44, true, Pen.LEFT, c.ink, w - 40);
        u.outside(song ? (m.player.isEmpty() ? "Playing" : (m.playing ? "Playing from " : "Paused in ") + m.player) : m.music ? "Tap play to start" : "Tap to show the song", x + 22, 82, 26, 32, false, Pen.LEFT, c.soft, w - 40);
        u.hit(x, 24, w, 94, "Song", () -> { if (m.music) m.go(Do.OPEN, "3"); else m.go(Do.ALLOW_MUSIC); });
        u.icon("prev", x + 40, 163, 54, 0, c.ink);
        u.hit(x + 6, 126, 116, 130, "Previous song", () -> m.go(Do.PREVIOUS));
        u.p.box(x + 124, 130, 124, 122, 12, c.bg);
        u.icon(m.playing ? "pause" : "play", x + 154, 159, 64, 0, c.ink);
        u.hit(x + 124, 130, 124, 122, "Play or pause", () -> m.go(Do.PLAY));
        u.icon("next", x + w - 94, 163, 54, 0, c.ink);
        u.hit(x + w - 122, 126, 116, 130, "Next song", () -> m.go(Do.NEXT));
        u.tile(x, 282, w, 92);
        u.icon("speaker", x + 98, 306, 44, 0, c.ink);
        u.icon(m.muted ? "waves" : "cross", x + 98, 306, 44, 2, c.ink);
        u.line(m.muted ? "Sound on" : "Mute", x + 158, 282, 36, 92, true, Pen.LEFT, c.ink, 200);
        u.hit(x, 282, w, 92, m.muted ? "Sound on" : "Mute", () -> m.go(Do.MUTE));
        String[][] t = {{"nav", "Map"}, {"home", "Home"}, {"phone", "Phone"}, {"bt", "Bluetooth"}, {d ? "lock" : "video", "Videos"}, m.autoButton() ? new String[] {"cast", "Auto"} : new String[] {"apps", "Apps"}};
        Runnable[] go = {() -> m.go(Do.MAP), s::home, () -> m.go(Do.OPEN, "0"), () -> m.go(Do.BLUETOOTH), () -> { if (d) m.say("Videos open when you stop"); else m.go(Do.OPEN, "2"); },
            m.autoButton() ? () -> m.go(Do.OPEN, "5") : () -> { if (!(s.page() instanceof Apps)) s.open(new Apps(-1)); }};
        float bw = (w - 14) / 2, bh = (Ui.H - 24 - 388 - 28) / 3;
        for (int i = 0; i < 6; i++) {
            float bx = x + i % 2 * (bw + 14), by = 388 + i / 2 * (bh + 14);
            int k = i == 0 ? Theme.ON_ACCENT : i == 4 && d ? c.soft : c.ink;
            u.p.box(bx, by, bw, bh, 12, i == 0 ? Theme.ACCENT : c.panel);
            u.icon(t[i][0], bx + bw / 2 - 22, by + 12, 44, i == 0 || t[i][0].equals("apps") ? 0 : 2, k);
            u.line(t[i][1], bx + bw / 2, by + bh - 44, 27, 34, false, Pen.CENTRE, k, bw - 8);
            u.hit(bx, by, bw, bh, t[i][1], go[i]);
        }
    }

    private void small(int col, int row, String icon, String name, boolean off, Runnable go) {
        Ui u = s.ui;
        float w = (W - 42) / 4, x = X + col * (w + 14), y = 464 + row * 138;
        int k = off ? u.c.soft : u.c.ink;
        u.tile(x, y, w, 124);
        u.icon(icon, x + w / 2 - 22, y + 21, 44, icon.equals("speaker") || icon.equals("apps") ? 0 : 2, k);
        if (icon.equals("speaker")) u.icon(s.m.muted ? "waves" : "cross", x + w / 2 - 22, y + 21, 44, 2, k);
        u.line(name, x + w / 2, y + 73, 27, 30, false, Pen.CENTRE, k, w - 6);
        u.hit(x, y, w, 124, name, go);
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
                u.line(h.note, x + w / 2, 636, 26, 40, false, Pen.CENTRE, c.soft, w - 4);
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
