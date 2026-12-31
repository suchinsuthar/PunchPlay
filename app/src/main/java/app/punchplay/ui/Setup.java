package app.punchplay.ui;

import app.punchplay.data.Book;
import app.punchplay.data.Good;
import app.punchplay.ui.Model.Do;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Settings, what Android has to allow first, recommended apps, Android Auto, backups and updates. */
final class Setup {
    private static final float X = Screens.LEFT, W = Screens.WIDE;
    private final Screens s;
    Setup(Screens s) { this.s = s; }

    // ---- Rows with a button at the end ----
    private float at, gap = 12;
    private void row(String title, String text, String act, int look, Runnable go) { row(title, title, text, act, look, go); }
    private void row(String name, String title, String text, String act, int look, Runnable go) {
        Ui u = s.ui;
        Theme c = u.c;
        float h = 88;
        if (u.shows(at, h)) {
            u.tile(X, at, W, h);
            u.hit(X, at, W, h, name, go);
            u.line(title, X + 24, at + 9, 32, 38, true, Pen.LEFT, c.ink, W - 260);
            u.outside(text, X + 24, at + 46, 27, 32, false, Pen.LEFT, c.soft, W - 250);
            u.button(name, act, X + W - 210, at + 10, 196, 68, 29, look == 2 ? Theme.ACCENT : look == 1 ? c.ink : c.bg, look == 2 ? Theme.ON_ACCENT : look == 1 ? c.bg : c.ink, go);
        }
        at += h + gap;
    }
    private void flip(String title, String text, String key, boolean otherwise) {
        boolean on = s.book().is(key, otherwise);
        row(title, text, on ? "On" : "Off", on ? 1 : 0, () -> { s.book().set(key, !on); s.saved(); });
    }
    /** A button beside the title. */
    private void top(String t, float w, int look, Runnable go) { s.ui.button(t, X + W - w, 24, w, 76, 30, look == 2 ? Theme.ACCENT : look == 1 ? s.ui.c.ink : s.ui.c.panel, look == 2 ? Theme.ON_ACCENT : look == 1 ? s.ui.c.bg : s.ui.c.ink, go); }

    void odometer(Runnable then) {
        Book b = s.book();
        s.open(new Inputs.Number(s, "Odometer", "km", "The total km on your car's own meter. PunchPlay keeps it up to date from here on.", Double.isNaN(b.odometer) ? "" : String.valueOf(Math.round(b.odometer)), 7, false, false, n -> { if (n > 0) { b.odometer = n; s.saved(); if (then != null) then.run(); } }));
    }

    // ---- Settings: one list, with a heading above each group ----
    private void heading(String icon, String t) {
        Ui u = s.ui;
        at += 14;
        if (u.shows(at, 60)) {
            u.icon(icon, X + 10, at + 12, 34, 2, u.c.ink);
            u.line(t, X + 58, at, 32, 58, true, Pen.LEFT, u.c.ink, 600);
        }
        at += 62;
    }
    private boolean ready() { Model m = s.m; return m.location && m.storage && (m.music || !m.canSongs) && m.home && !Double.isNaN(s.book().odometer); }
    private boolean news() { for (Model.Update v : s.m.updates) if (v.newer) return true; return false; }

    final class Settings extends Screens.Page {
        private float length = 2700;
        @Override void draw() {
            Ui u = s.ui;
            Model m = s.m;
            Book b = s.book();
            s.head("Settings", X, 400);
            u.line("PunchPlay " + m.version, X + W - 8, 24, 28, 76, false, Pen.RIGHT, u.c.soft, 300);
            float first = at = u.list(X, 114, W, 612, length);
            gap = 4;
            at -= 14; // No room above the first heading.
            // What waits for the driver comes first.
            if (!ready() || news() || !m.old.isEmpty()) {
                heading("warn", "Needs you");
                if (!ready()) row("Finish setting up", "Get ready", "Some things need your OK", "Open", 2, () -> s.open(new First()));
                if (news()) row("New version", "PunchPlay updates", "Something new is ready", "Open", 2, () -> s.open(new Updates()));
                if (!m.old.isEmpty()) row("New app versions", "Good apps", "New versions are ready", "Open", 2, () -> s.open(new Apps()));
            }

            heading("car", "My car");
            row("Your name", "Shown when the car starts", m.driver(), 0, () -> s.open(new Inputs.Word(s, "Your name", m.driver(), 14, true, n -> { b.set("driver", n.isEmpty() ? null : n); s.saved(); })));
            row("Car photo", "Finds car.png on a USB stick", "Load", 0, () -> m.go(Do.CAR_PHOTO));
            row("Odometer", "What your car's meter shows", Screens.whole(b.odometer, " km"), 0, () -> odometer(null));
            boolean pin = !b.get("pin", "").isEmpty();
            row("Lock My Punch", "Trips and costs need a PIN", pin ? "On" : "Off", pin ? 1 : 0, () -> {
                if (pin) { b.set("pin", (String) null); s.unlocked = false; s.saved(); return; }
                s.open(new Inputs.Number(s, "Choose a PIN", "", "Four digits. If you forget it, you can switch the lock off here in Settings.", "", 4, false, true, n -> { if (n < 1000) { m.say("A PIN has four digits and can't start with 0"); return; } b.set("pin", String.valueOf((int) n)); s.unlocked = true; s.saved(); }));
            });

            heading("sun", "Start and look");
            row("Get ready", ready() ? "Everything is allowed" : "Some things need your OK", "Open", 0, () -> s.open(new First()));
            String look = b.get("theme", "auto");
            row("Look", look.equals("auto") ? "Light by day, dark at night" : "Always the same", look.equals("auto") ? "Auto" : look.equals("day") ? "Light" : "Dark", 0, () -> { b.set("theme", look.equals("auto") ? "day" : look.equals("day") ? "night" : "auto"); s.saved(); });
            row("Welcome screen", "Hi " + m.driver() + ", when the car starts", "Try it", 0, () -> { s.home(); s.welcome(); m.go(Do.SPEAK); });
            boolean voice = b.is("voice", true);
            row("Welcome voice", "Says hello when the car starts", voice ? "On" : "Off", voice ? 1 : 0, () -> { b.set("voice", !voice); s.saved(); m.go(Do.SPEAK); });
            flip("Start with the car", "Opens PunchPlay by itself", "boot", true);

            heading("gauge", "Driving");
            int l = m.limit();
            row("Speed warning", l == 0 ? "The gauge still changes colour" : "Red and a beep, an alarm from " + m.danger(), l == 0 ? "Off" : l + " km/h", 0, () -> { int[] all = {0, 60, 70, 80, 90, 100, 120}; int n = 0; for (int i = 0; i < all.length; i++) if (all[i] == l) n = (i + 1) % all.length; b.set("limit", String.valueOf(all[n])); s.saved(); });
            flip("Break reminder", "One popup after 2 hours", "break", true);
            flip("Take your phone", "When you switch the car off", "take phone", true);

            heading("apps", "Apps and buttons");
            row("Good apps", m.old.isEmpty() ? "Videos, music and Android Auto, with one tap" : "New versions are ready", "Open", 0, () -> s.open(new Apps()));
            for (int i = 0; i < Model.AUTO; i++) { int slot = i; row(Model.SLOTS[i] + " button", appName(i), "Change", 0, () -> s.chooseApp(slot)); }

            heading("cast", "Connections");
            row("PunchPlay Phone", m.phones.isEmpty() ? "Add petrol on your phone too" : m.phones.get(0)[2], m.phones.isEmpty() ? "Set up" : "Open", 0, () -> s.open(new Phone()));
            row("Android Auto", m.auto == null ? "Maps, music and calls from an Android phone" : m.autoLive ? "A phone is connected" : "Opens " + m.auto, m.auto == null ? "Set up" : "Open", 0, s::autoPage);
            row("OBD plug", m.plug == Model.NO_PLUG ? "Not chosen yet" : m.plug == Model.READY ? "Connected" : m.plugName, "Open", 0, () -> { s.open(s.engine.new Plug()); });

            heading("disk", "Backup and updates");
            row("Backup", m.backedUp == null ? "Not made yet" : "Last one: " + Screens.moment(m.backedUp, m.now()), "Open", 0, () -> s.open(new Backup()));
            row("PunchPlay updates", news() ? "Something new is ready" : "You have version " + m.version, "Open", 0, () -> s.open(new Updates()));

            gap = 12;
            length = at - first + 8;
            u.endList();
        }
    }

    private String appName(int slot) { String id = s.book().get("app " + slot, ""); if (!id.isEmpty()) for (Model.AppItem a : s.m.apps) if (a.id.equals(id)) return a.name; return "Found by itself"; }

    // ---- Once, after installing ----
    final class First extends Screens.Page {
        @Override void draw() {
            Model m = s.m;
            Book b = s.book();
            boolean[] ok = {m.location, m.storage, m.music, m.home, !Double.isNaN(b.odometer), m.plug != Model.NO_PLUG};
            int n = 0;
            ok[2] |= !m.canSongs;
            for (boolean o : ok) if (o) n++;
            int all = m.canSongs ? 6 : 5;
            if (!m.canSongs) n--;
            s.head("Get ready", X, 300);
            s.ui.line(n == all ? "All set" : n + " of " + all + " done", X + W - 220, 24, 30, 76, false, Pen.RIGHT, s.ui.c.soft, 240);
            top("Start", 196, 1, () -> { b.set("ready", true); s.saved(); s.home(); });
            at = s.ui.list(X, 114, W, 612, 588);
            String[][] t = {{"Location", "For speed, trips and weather"}, {"Storage", "For the backups"}, {"Music", "Shows the song and its buttons. Reads no messages"}, {"Home screen", "PunchPlay opens with the stereo"}, {"Odometer", "The km on your car's meter"}, {"OBD plug", "If you have one, for engine data"}};
            Runnable[] go = {() -> m.go(Do.ALLOW_LOCATION), () -> m.go(Do.ALLOW_STORAGE), () -> m.go(Do.ALLOW_MUSIC), () -> m.go(Do.SET_HOME), () -> odometer(null), () -> s.open(s.engine.new Plug())};
            for (int i = 0; i < 6; i++) if (i != 2 || m.canSongs) row(t[i][0], t[i][1], ok[i] ? "Done" : i < 3 ? "Allow" : i == 4 ? "Type" : "Choose", ok[i] ? 1 : i == 5 ? 0 : 2, go[i]);
            s.ui.endList();
        }
    }

    // ---- Recommended apps ----
    private void good(Good g) {
        Model m = s.m;
        Integer now = m.getting.get(g.id);
        boolean have = m.have.contains(g.id), old = have && m.old.contains(g.id);
        row(g.title, old ? "A new version is ready" : g.what + (have ? "" : ". " + g.mb + " MB"), now != null ? now + "%" : old ? "Update" : have ? "Open" : "Install", now != null || have && !old ? 0 : 2, () -> { if (now == null) m.go(have && !old ? Do.OPEN_APP : Do.GET, g.id); });
    }

    final class Apps extends Screens.Page {
        private boolean looked;
        @Override int every() { return s.m.getting.isEmpty() ? 1000 : 400; }
        @Override void draw() {
            Ui u = s.ui;
            s.head("Good apps", X, 500);
            if (!looked) { looked = true; s.m.go(Do.FIND_GOOD); }
            at = u.list(X, 114, W, 612, Good.values().length * 100 + 178 + 160);
            for (Good g : Good.values()) good(g);
            u.tile(X, at, W, 166);
            u.words("If a video in PipePipe stops after a minute: open its Settings, Advanced, YouTube extraction endpoint, and choose MWEB. That is needed only once.", X + 24, at + 16, 28, 39, false, Pen.LEFT, u.c.ink, W - 48, 4);
            at += 178;
            u.tile(X, at, W, 160);
            u.words("Free, open-source apps, straight from their makers on GitHub. PunchPlay checks the maker's signature, and Android asks once more. This needs internet.", X + 24, at + 16, 28, 39, false, Pen.LEFT, u.c.soft, W - 48, 4);
            u.endList();
        }
    }

    // ---- Android Auto ----
    final class Auto extends Screens.Page {
        @Override int every() { return s.m.getting.isEmpty() ? 1000 : 400; }
        @Override void draw() {
            Ui u = s.ui;
            Model m = s.m;
            Book b = s.book();
            s.head("Android Auto", X, 600);
            at = u.list(X, 114, W, 612, 612);
            good(Good.HEADUNIT);
            boolean other = !b.get("app " + Model.AUTO, "").isEmpty();
            row("Use another app", other ? "Now: " + appName(Model.AUTO) : "If your stereo has one, such as T-Link or ZLink", other ? "Change" : "Choose", 0, () -> s.chooseApp(Model.AUTO));
            boolean on = b.is("auto button", true);
            row("Button beside Map", m.auto == null ? "Shows once one of these apps is here" : "Opens " + m.auto, on ? "On" : "Off", on && m.auto != null ? 1 : 0, () -> { b.set("auto button", !on); s.saved(); });
            float h = Ui.H - 24 - at;
            u.tile(X, at, W, h);
            u.line("How to connect", X + 24, at + 14, 32, 40, true, Pen.LEFT, u.c.ink, 600);
            float y = at + 60;
            for (String t : new String[] {"1. Connect the Android phone with a USB cable that carries data.", "2. In Open Headunit tap USB, then allow your phone.", "3. Next time it connects by itself when you plug it in."}) { u.line(t, X + 24, y, 27, 36, false, Pen.LEFT, u.c.ink, W - 40); y += 38; }
            u.words("Without a cable, a small wireless Android Auto dongle is the surest way. An iPhone needs CarPlay instead, for example through T-Link.", X + 24, y + 12, 27, 36, false, Pen.LEFT, u.c.soft, W - 48, 3);
            u.endList();
        }
    }

    // ---- PunchPlay on the phone ----
    final class Phone extends Screens.Page {
        @Override int every() { return 500; }
        @Override void draw() {
            Ui u = s.ui;
            Theme c = u.c;
            Model m = s.m;
            s.head("Phone", X, 400);
            if (m.digits != null) {
                u.tile(X, 114, W, 612);
                u.words("Does " + m.pairName + " show the same number?", Screens.MIDDLE, 160, 36, 46, true, Pen.CENTRE, c.ink, W - 60, 2);
                u.line(m.digits.substring(0, 3) + " " + m.digits.substring(3), Screens.MIDDLE, 280, 150, 180, true, Pen.CENTRE, Theme.ACCENT, W - 40);
                u.button("Same", X + 40, 560, 440, 120, 40, Theme.ACCENT, Theme.ON_ACCENT, () -> m.go(Do.SAME));
                u.button("No", X + 496, 560, W - 536, 120, 36, c.bg, c.ink, () -> m.go(Do.NOT_SAME));
                return;
            }
            top(m.pairing ? "Stop" : "Pair a phone", 250, m.pairing ? 0 : 2, () -> m.go(m.pairing ? Do.STOP_PAIRING : Do.PAIR));
            float y = 114;
            if (!m.phones.isEmpty() && !m.pairing) {
                at = y;
                u.list(X, y, W, 612, 0);
                for (int i = 0; i < Math.min(2, m.phones.size()); i++) { String[] p = m.phones.get(i); row("Forget " + p[1], p[1], p[2], "Forget", 0, () -> s.ask("Forget this phone?", p[1] + " no longer syncs until you pair it again. Nothing is deleted.", "Forget", () -> m.go(Do.FORGET_PHONE, p[0]))); }
                u.endList();
                y = at;
            }
            float h = Ui.H - 24 - y;
            u.tile(X, y, W, h);
            float q = Math.min(h - 40, 340);
            Qr.draw(u.p, X + W - q - 20, y + 20, q);
            float room = W - q - 68, ty = y + 20;
            String[] t = m.pairing ? new String[] {"Waiting for the phone", "Open PunchPlay on the phone and tap Pair with the car.", "Both must be on one network: join your phone's hotspot here, or use the same Wi-Fi."}
                : new String[] {"PunchPlay on your phone", "1. Scan the code with the camera and install the app.", "2. Turn on the phone's hotspot and join it on this stereo.", "3. Tap Pair a phone here, then open the app."};
            u.line(t[0], X + 24, ty, 32, 42, true, Pen.LEFT, c.ink, room);
            ty += 54;
            for (int i = 1; i < t.length; i++) ty += u.words(t[i], X + 24, ty, 27, 36, false, Pen.LEFT, c.soft, room, 4) * 36 + 12;
            if (m.phones.isEmpty()) u.words("Petrol, trips and papers then stay the same on both. It works without internet, and only between your two devices.", X + 24, y + h - 132, 27, 36, false, Pen.LEFT, c.soft, W - 48, 3);
        }
    }

    // ---- Backup ----
    final class Backup extends Screens.Page {
        @Override void draw() {
            Ui u = s.ui;
            Theme c = u.c;
            Model m = s.m;
            List<LocalDate> d = m.backups;
            boolean safe = m.backedUp != null;
            s.head("Backup", X, 400);
            top("Back up now", 240, 1, () -> m.go(Do.BACKUP));
            u.tile(X, 114, W, 112);
            u.p.circle(X + 66, 170, 34, safe ? c.ink : Theme.ACCENT);
            u.icon(safe ? "tick" : "warn", X + 46, 150, 40, 2.6f, safe ? c.bg : Theme.ON_ACCENT);
            u.line(safe ? "All safe. Last backup: " + Screens.moment(m.backedUp, m.now()).replace("Today", "today").replace("Yesterday", "yesterday") : "No backup yet. Allow storage under Get ready", X + 124, 130, 32, 40, true, Pen.LEFT, c.ink, W - 140);
            u.line("The last 7 days and 12 months are kept", X + 124, 172, 27, 36, false, Pen.LEFT, c.soft, W - 140);
            at = u.list(X, 238, W, 488, (3 + d.size()) * 100 - 12);
            row("Every day", "At the first start, by itself", "On", 1, () -> m.say("The daily backup is always on"));
            row("After each trip and refuel", "So nothing new is lost", "On", 1, () -> m.say("This backup is always on"));
            row("Copy to USB", "Backup and tables for a computer", "Copy", 0, () -> m.go(Do.USB));
            for (LocalDate day : d) {
                boolean today = day.equals(m.now().toLocalDate());
                row(today ? "Today" : day.format(Screens.LONG_DAY), "In the folder PunchPlay on the stereo", "Restore", 0, () -> s.ask("Go back to this backup?", "Everything after " + day.format(Screens.LONG_DAY) + " is replaced. What you have now is saved first.", "Restore", () -> m.go(Do.RESTORE, day.toString())));
            }
            u.endList();
        }
    }

    // ---- Our own apps ----
    final class Updates extends Screens.Page {
        @Override void draw() {
            Ui u = s.ui;
            Theme c = u.c;
            Model m = s.m;
            s.head("Updates", X, 400);
            top("Look for updates", 290, 1, () -> m.go(Do.FIND_UPDATES));
            at = 114;
            u.list(X, 114, W, 612, 0);
            row("Change account", "By itself, once a day", "From github.com/" + owner(m) + ". You only tap Update", "Change", 0, () -> s.open(new Inputs.Word(s, "GitHub account", owner(m), 39, false, n -> { s.book().set("github", n.isEmpty() ? null : n); m.updates = new ArrayList<>(); s.saved(); })));
            u.endList();
            List<Model.Update> l = m.updates;
            float y0 = u.list(X, 214, W, 512, l.size() * 134);
            for (int i = 0; i < l.size(); i++) {
                Model.Update v = l.get(i);
                float y = y0 + i * 134;
                if (!u.shows(y, 120)) continue;
                u.tile(X, y, W, 120);
                u.line(v.name, X + 24, y + 18, 36, 44, true, Pen.LEFT, c.ink, 600);
                u.line(v.now == null ? "New app, version " + v.version : v.newer ? "You have " + v.now + ". Version " + v.version + " is ready" : "Version " + v.now + " is the newest", X + 24, y + 64, 27, 36, false, Pen.LEFT, c.soft, 640);
                boolean act = v.now == null || v.newer, busy = v.percent >= 0;
                u.button((v.now == null ? "Install " : "Update ") + v.name, busy ? v.percent + "%" : v.now == null ? "Install" : v.newer ? "Update" : "Newest", X + W - 232, y + 18, 218, 84, 32, act ? Theme.ACCENT : c.bg, act ? Theme.ON_ACCENT : c.soft, () -> { if (act && !busy) m.go(Do.UPDATE, v.app.id); });
            }
            u.endList();
            if (l.isEmpty()) u.words(m.updateNote.isEmpty() ? "Tap Look for updates" : m.updateNote, X + W / 2, 420, 34, 46, false, Pen.CENTRE, c.soft, 800, 3);
        }
    }

    static String owner(Model m) { return m.book.get("github", "suchinsuthar"); }
}
