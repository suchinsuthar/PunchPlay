package app.punchplay.ui;

import app.punchplay.data.Book;
import app.punchplay.ui.Model.Do;
import java.time.LocalDate;
import java.util.List;

/** Settings, what Android has to allow first, backups and updates. */
final class Setup {
    private static final float X = 616, W = 640;
    private final Screens s;
    Setup(Screens s) { this.s = s; }

    // ---- Rows with a button at the end ----
    private float at;
    private void row(String title, String text, String act, int look, Runnable go) {
        Ui u = s.ui;
        Theme c = u.c;
        float h = 88;
        if (u.shows(at, h)) {
            u.tile(X, at, W, h);
            u.line(title, X + 22, at + 10, 30, 36, true, Pen.LEFT, c.ink, 410);
            u.outside(text, X + 22, at + 46, 26, 30, false, Pen.LEFT, c.soft, 420);
            u.button(title, act, X + W - 190, at + 10, 176, 68, 28, look == 2 ? Theme.ACCENT : look == 1 ? c.ink : c.bg, look == 2 ? Theme.ON_ACCENT : look == 1 ? c.bg : c.ink, go);
        }
        at += h + 12;
    }
    private void flip(String title, String text, String key, boolean otherwise) {
        boolean on = s.book().is(key, otherwise);
        row(title, text, on ? "On" : "Off", on ? 1 : 0, () -> { s.book().set(key, !on); s.saved(); });
    }

    void odometer(Runnable then) {
        Book b = s.book();
        s.open(new Inputs.Number(s, "Odometer", "km", "The total km on your car's own meter. PunchPlay keeps it up to date from here on.", Double.isNaN(b.odometer) ? "" : String.valueOf(Math.round(b.odometer)), 7, false, false, n -> { if (n > 0) { b.odometer = n; s.saved(); if (then != null) then.run(); } }));
    }

    // ---- Settings ----
    final class Settings extends Screens.Page {
        @Override void draw() {
            Ui u = s.ui;
            Theme c = u.c;
            Model m = s.m;
            Book b = s.book();
            // How the welcome looks
            float x = 304, y = 375, k = 1;
            s.dial(x, y, 560, .62, Screens.PLAIN, 3, Theme.ACCENT, 0);
            if (!u.p.car(144, 215, 320, 191)) u.icon("car", 224, 220, 160, 1.4f, c.ink);
            u.outside("Hi " + s.m.driver(), x, 425, 64, 78, true, Pen.CENTRE, c.ink, 400);
            u.line("PunchPlay " + m.version, x, 507, 28, 34, false, Pen.CENTRE, c.soft, 300);
            u.button("Try it", x - 90, 557, 180, 58, 27, c.ink, c.face, () -> { s.home(); s.welcome(); m.go(Do.SPEAK); });
            s.head("Settings", X, 400);
            at = u.list(X, 114, W, 612, 18 * 100 - 12);
            row("Your name", "Shown when the car starts", m.driver(), 0, () -> s.open(new Inputs.Word(s, "Your name", m.driver(), 14, true, n -> { b.set("driver", n.isEmpty() ? null : n); s.saved(); })));
            boolean ready = m.location && m.storage && m.music && m.home && !Double.isNaN(b.odometer);
            row("Get ready", ready ? "Everything is allowed" : "Some things need your OK", "Open", ready ? 0 : 2, () -> s.open(new First()));
            row("Odometer", "What your car's meter shows", Screens.whole(b.odometer, " km"), 0, () -> odometer(null));
            int l = m.limit();
            row("Speed warning", "Turns red and beeps", l == 0 ? "Off" : l + " km/h", 0, () -> { int[] all = {0, 60, 70, 80, 90, 100, 120}; int n = 0; for (int i = 0; i < all.length; i++) if (all[i] == l) n = (i + 1) % all.length; b.set("limit", String.valueOf(all[n])); s.saved(); });
            flip("Break reminder", "One popup after 2 hours", "break", true);
            flip("Take your phone", "When you switch the car off", "take phone", true);
            flip("Welcome voice", "Says hello when the car starts", "voice", false);
            flip("Start with the car", "Opens PunchPlay by itself", "boot", true);
            row("OBD plug", m.plug == Model.NO_PLUG ? "Not chosen yet" : m.plug == Model.READY ? "Connected" : m.plugName, "Open", 0, () -> { s.open(s.engine.new Plug()); });
            boolean pin = !b.get("pin", "").isEmpty();
            row("Lock My Punch", "Trips and costs need a PIN", pin ? "On" : "Off", pin ? 1 : 0, () -> {
                if (pin) { b.set("pin", (String) null); s.unlocked = false; s.saved(); return; }
                s.open(new Inputs.Number(s, "Choose a PIN", "", "Four digits. If you forget it, you can switch the lock off here in Settings.", "", 4, false, true, n -> { if (n < 1000) { m.say("A PIN has four digits and can't start with 0"); return; } b.set("pin", String.valueOf((int) n)); s.unlocked = true; s.saved(); }));
            });
            for (int i = 0; i < Model.SLOTS.length; i++) { int slot = i; row(Model.SLOTS[i] + " button", appName(b.get("app " + i, "")), "Change", 0, () -> s.open(s.home.new Apps(slot))); }
            row("Car photo", "Finds car.png on a USB stick", "Load", 0, () -> m.go(Do.CAR_PHOTO));
            boolean news = false;
            for (Model.Update v : m.updates) news |= v.newer;
            row("Backup", m.backedUp == null ? "Not made yet" : Screens.moment(m.backedUp, m.now()), "Open", 0, () -> s.open(new Backup()));
            row("Apps and updates", news ? "Something new is ready" : "PunchPlay " + m.version, "Open", news ? 2 : 0, () -> s.open(new Updates()));
            u.endList();
        }
        private String appName(String id) { if (id.isEmpty()) return "Found by itself"; for (Model.AppItem a : s.m.apps) if (a.id.equals(id)) return a.name; return "Found by itself"; }
    }

    // ---- Once, after installing ----
    final class First extends Screens.Page {
        @Override void draw() {
            Ui u = s.ui;
            Theme c = u.c;
            Model m = s.m;
            Book b = s.book();
            boolean[] ok = {m.location, m.storage, m.music, m.home, !Double.isNaN(b.odometer), m.plug != Model.NO_PLUG};
            int n = 0;
            for (boolean o : ok) if (o) n++;
            s.dial(304, 375, 560, n / 6.0, Screens.PLAIN, 3, Theme.ACCENT, 0);
            if (!u.p.car(144, 215, 320, 191)) u.icon("car", 224, 220, 160, 1.4f, c.ink);
            u.line(n + " of 6", 304, 425, 64, 78, true, Pen.CENTRE, c.ink, 300);
            u.line(n == 6 ? "All set" : "done", 304, 507, 28, 34, false, Pen.CENTRE, c.soft, 300);
            u.button("Start", 214, 557, 180, 58, 27, c.ink, c.face, () -> { b.set("ready", true); s.saved(); s.home(); });
            s.head("Get ready", X, 400);
            at = u.list(X, 114, W, 612, 588);
            String[][] t = {{"Location", "For speed, trips and weather"}, {"Storage", "For the backups"}, {"Music", "Shows the song. Reads no messages"}, {"Home screen", "PunchPlay opens with the stereo"}, {"Odometer", "The km on your car's meter"}, {"OBD plug", "If you have one, for engine data"}};
            Runnable[] go = {() -> m.go(Do.ALLOW_LOCATION), () -> m.go(Do.ALLOW_STORAGE), () -> m.go(Do.ALLOW_MUSIC), () -> m.go(Do.SET_HOME), () -> odometer(null), () -> s.open(s.engine.new Plug())};
            for (int i = 0; i < 6; i++) row(t[i][0], t[i][1], ok[i] ? "Done" : i < 3 ? "Allow" : i == 4 ? "Type" : "Choose", ok[i] ? 1 : i == 5 ? 0 : 2, go[i]);
            u.endList();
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
            s.dial(304, 375, 560, safe ? 1 : 0, Screens.PLAIN, 3, Theme.ACCENT, 0);
            u.icon(safe ? "tick" : "warn", 254, 211, 100, 2.6f, c.ink);
            u.line(safe ? "All safe" : "No backup yet", 304, 321, 44, 50, true, Pen.CENTRE, c.ink, 380);
            u.line(safe ? "Last backup: " + Screens.moment(m.backedUp, m.now()).replace("Today", "today").replace("Yesterday", "yesterday") : "Allow storage under Get ready", 304, 377, 28, 34, false, Pen.CENTRE, c.soft, 400);
            u.line("7 days and 12 months are kept", 304, 413, 28, 34, false, Pen.CENTRE, c.soft, 400);
            u.button("Back up now", 184, 515, 240, 84, 32, c.ink, c.face, () -> m.go(Do.BACKUP));
            s.head("Backup", X, 400);
            at = u.list(X, 114, W, 612, (3 + d.size()) * 100 - 12);
            row("Every day", "At the first start, by itself", "On", 1, () -> m.say("The daily backup is always on"));
            row("After each refuel", "So nothing new is lost", "On", 1, () -> m.say("This backup is always on"));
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
            s.head("Apps and updates", 24, 500);
            u.button("Look for updates", 956, 24, 300, 76, 30, c.ink, c.bg, () -> m.go(Do.FIND_UPDATES));
            u.tile(24, 114, 1232, 100);
            u.line("By itself, once a day", 48, 124, 32, 40, true, Pen.LEFT, c.ink, 700);
            u.line("From github.com/" + owner(m) + ". You only tap Update", 48, 164, 26, 34, false, Pen.LEFT, c.soft, 900);
            u.button("Change account", "Change", 1062, 130, 176, 68, 28, c.bg, c.ink, () -> s.open(new Inputs.Word(s, "GitHub account", owner(m), 39, false, n -> { s.book().set("github", n.isEmpty() ? null : n); m.updates = new java.util.ArrayList<>(); s.saved(); })));
            List<Model.Update> l = m.updates;
            float y0 = u.list(24, 228, 1232, 498, l.size() * 134);
            for (int i = 0; i < l.size(); i++) {
                Model.Update v = l.get(i);
                float y = y0 + i * 134;
                if (!u.shows(y, 120)) continue;
                u.tile(24, y, 1232, 120);
                u.line(v.name, 48, y + 18, 36, 44, true, Pen.LEFT, c.ink, 700);
                u.line(v.now == null ? "New app, version " + v.version : v.newer ? "You have " + v.now + ". Version " + v.version + " is ready" : "Version " + v.now + " is the newest", 48, y + 64, 27, 36, false, Pen.LEFT, c.soft, 900);
                boolean act = v.now == null || v.newer, busy = v.percent >= 0;
                u.button((v.now == null ? "Install " : "Update ") + v.name, busy ? v.percent + "%" : v.now == null ? "Install" : v.newer ? "Update" : "Newest", 1020, y + 18, 218, 84, 32, act ? Theme.ACCENT : c.bg, act ? Theme.ON_ACCENT : c.soft, () -> { if (act && !busy) m.go(Do.UPDATE, v.app.id); });
            }
            u.endList();
            if (l.isEmpty()) u.words(m.updateNote.isEmpty() ? "Tap Look for updates" : m.updateNote, 640, 420, 34, 46, false, Pen.CENTRE, c.soft, 1000, 3);
        }
    }

    static String owner(Model m) { return m.book.get("github", "suchinsuthar"); }
}
