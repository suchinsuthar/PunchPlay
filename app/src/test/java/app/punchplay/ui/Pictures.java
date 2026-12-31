package app.punchplay.ui;

import java.io.File;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Draws every screen as it will look on the stereo: Pictures folder [width height]. Fails when a word doesn't fit. */
public final class Pictures {
    static File out;
    static int w = 1024, h = 600;
    static final List<String> bad = new ArrayList<>();

    static void shot(String name, Pretend m, Screens s, String... taps) throws Exception {
        ComputerPen p = new ComputerPen(w, h);
        s.draw(p);
        for (String t : taps) {
            if (t.startsWith("scroll")) { s.ui.down(400, 600); for (int i = 1; i <= 10; i++) s.ui.move(400, 600 - i * Integer.parseInt(t.substring(7)) / 10f); s.ui.up(400, 0); }
            else { for (int i = 0; i < 12 && !s.ui.buttons().contains(t); i++) { s.ui.down(400, 600); s.ui.move(400, 300); s.ui.up(400, 300); s.draw(new ComputerPen(w, h)); } s.ui.tap(t); }
            p = new ComputerPen(w, h);
            s.draw(p);
        }
        for (int i = 0; i < 30; i++) { p = new ComputerPen(w, h); s.ui.cut.clear(); s.draw(p); if (s.every() > 100) break; }
        if (!s.ui.cut.isEmpty()) bad.add(name + ": " + s.ui.cut);
        javax.imageio.ImageIO.write(p.picture, "png", new File(out, name + ".png"));
    }

    static void both(String name, java.util.function.Consumer<Pretend> set, String... taps) throws Exception {
        for (String theme : new String[] {"day", "night"}) { Pretend m = new Pretend(); m.book.set("theme", theme); set.accept(m); Screens s = new Screens(m); shot(name + "-" + theme, m, s, taps); }
    }

    /** A year and a half of refuels, with a price that moves. */
    static void longYear(app.punchplay.data.Book b) {
        b.refuels.clear();
        double odo = 9000;
        for (int i = 0; i < 40; i++) {
            LocalDateTime t = LocalDateTime.of(2025, 7, 3, 18, 0).plusDays(i * 13L + i % 4);
            double km = 410 + 60 * Math.sin(i * 1.7), avg = 16.8 + 1.4 * Math.sin(i / 3.0) + .5 * Math.cos(i * 2.1);
            odo += km;
            b.refuels.add(new app.punchplay.fuel.Refuel(t, Math.round(odo), km / avg, km / avg * (94.8 + Math.floor(i / 7.0) * 1.35 - (i > 30 ? 2.1 : 0)), true, false, false));
        }
        b.odometer = odo + 120;
    }

    static void plug(Pretend m, boolean fault) { try { m.plugIn(fault); } catch (Exception e) { throw new IllegalStateException(e); } }

    public static void main(String[] a) throws Exception {
        out = new File(a[0]);
        out.mkdirs();
        if (a.length > 2) { w = Integer.parseInt(a[1]); h = Integer.parseInt(a[2]); }
        Home.still = .62;
        both("home", m -> {});
        both("home-empty", m -> { m.book = new app.punchplay.data.Book(); m.temp = ""; m.song = ""; m.phone = null; m.music = m.location = false; m.hours.clear(); });
        both("home-low", m -> m.book.odometer = 24650);
        both("home-nothing-due", m -> { m.book.set("puc", "2027-10-11"); m.phone = null; });
        both("home-late", m -> { m.time = LocalDateTime.of(2026, 12, 30, 12, 48); m.book.odometer = 24640; m.book.set("insurance", "2026-12-28"); });
        both("driving", m -> { m.driving = true; m.kmh = 64; m.muted = true; });
        both("driving-fast", m -> { m.driving = true; m.kmh = 86; });
        for (int k : new int[] {28, 45, 58, 70, 80, 99, 104}) both("speed-" + k, m -> { m.driving = true; m.kmh = k; m.book.odometer -= k * 4 - 200; });
        for (int k = 0; k < 6; k++) { int n = k; both("fuel-" + k, m -> m.book.odometer = 24110 + n * 100); }
        both("driving-no-gps", m -> { m.driving = true; m.kmh = Double.NaN; });
        both("weather", m -> {}, "Weather");
        for (int k = 0; k < 3; k++) {
            int n = k * 5;
            both("weather-" + (k + 1), m -> {
                int[] codes = {0, 2, 3, 45, 53, 63, 65, 80, 73, 66, 95, 96, 1, 1, 2};
                double[] wind = {0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 55, 0};
                m.hours.clear();
                for (int i = 0; i < 6; i++) { int c = codes[(n + i) % 15]; String[] l = app.punchplay.data.Sky.look(c, i < 4, 9999, wind[(n + i) % 15], c > 48 ? 60 + i : 0); m.hours.add(new Model.Hour((i + 2) + " pm", l[0], (29 - i) + "°", l[1])); if (i == 0) { m.skyIcon = l[0]; m.sky = app.punchplay.data.Sky.word(c); } }
            }, "Weather");
        }
        both("home-heavy-rain", m -> { m.skyIcon = "heavy rain"; m.sky = "Heavy rain"; });
        both("home-partly", m -> { m.skyIcon = "partly"; m.sky = "Some cloud"; });
        both("apps", m -> {}, "Apps");
        both("trips", m -> {}, "My Punch");
        both("trips-empty", m -> m.book = new app.punchplay.data.Book(), "My Punch");
        both("petrol", m -> {}, "My Punch", "Petrol");
        both("add", m -> {}, "Add petrol");
        both("add-full", m -> {}, "Add petrol", "₹1,000", "Total paid", "1", "3", "0", "0", "Tank is full");
        both("add-change", m -> {}, "My Punch", "Petrol", "row 0");
        both("add-delete", m -> {}, "My Punch", "Petrol", "row 0", "Delete refuel");
        both("report", m -> {}, "My Punch", "Report");
        both("report-before", m -> {}, "My Punch", "Report", "Month before");
        both("charts", m -> {}, "My Punch", "Report", "Charts");
        both("charts-year", m -> longYear(m.book), "My Punch", "Report", "Charts");
        both("charts-all", m -> longYear(m.book), "My Punch", "Report", "Charts", "All", "km 12");
        both("charts-empty", m -> m.book = new app.punchplay.data.Book(), "My Punch", "Report", "Charts");
        both("papers", m -> {}, "My Punch", "Papers");
        both("papers-empty", m -> m.book = new app.punchplay.data.Book(), "My Punch", "Papers");
        both("puc-date", m -> {}, "My Punch", "Papers", "PUC certificate Renewed");
        both("service-km", m -> {}, "My Punch", "Papers", "Service Done");
        both("engine-none", m -> {}, "My Punch", "Engine");
        both("engine", m -> plug(m, true), "My Punch", "Engine");
        both("engine-load", m -> plug(m, true), "My Punch", "Engine", "Load");
        both("engine-all", m -> plug(m, true), "My Punch", "Engine", "All values");
        both("check-fault", m -> plug(m, true), "My Punch", "Engine", "Check-up");
        both("check-good", m -> plug(m, false), "My Punch", "Engine", "Check-up");
        both("check-never", m -> {}, "My Punch", "Engine", "Check-up");
        both("plug", m -> plug(m, true), "My Punch", "Engine", "Plug");
        both("plug-waiting", m -> { m.plug = Model.CONNECTING; m.plugName = "OBDII"; m.plugNote = "Is it in its socket? Trying again"; }, "My Punch", "Engine", "Plug");
        both("plug-choose", m -> { m.paired.add(new String[] {"00:1D:A5:68:98:8B", "OBDII"}); m.paired.add(new String[] {"5C:02:72:11:22:33", "My phone"}); }, "My Punch", "Engine", "Plug");
        both("settings", m -> {}, "Settings");
        for (int i = 1; i <= 4; i++) both("settings-" + (i + 1), m -> {}, "Settings", "scroll " + i * 540);
        both("settings-dots", m -> { m.home = false; m.old.add("InfinityLoop1309.NewPipeEnhanced"); m.have.add("InfinityLoop1309.NewPipeEnhanced"); Model.Update u = new Model.Update(); u.name = "PunchPlay"; u.newer = true; m.updates.add(u); }, "Settings");
        both("good-apps-new", m -> { m.old.add("InfinityLoop1309.NewPipeEnhanced"); m.have.add("InfinityLoop1309.NewPipeEnhanced"); }, "Settings", "Good apps");
        both("good-apps-end", m -> {}, "Settings", "Good apps", "scroll 500");
        both("phone-none", m -> {}, "Settings", "PunchPlay Phone");
        both("phone-waiting", m -> m.pairing = true, "Settings", "PunchPlay Phone");
        both("phone-digits", m -> { m.pairing = true; m.digits = "408215"; m.pairName = "Pixel 8"; }, "Settings", "PunchPlay Phone");
        both("phone-paired", m -> m.phones.add(new String[] {"ab", "Pixel 8", "Synced today, 9:05 am"}), "Settings", "PunchPlay Phone");
        both("ready", m -> { m.home = m.music = false; m.book.odometer = Double.NaN; }, "Settings", "Get ready");
        both("good-apps", m -> m.getting.put("com.metrolist.music", 46), "Settings", "Good apps");
        both("auto", m -> {}, "Settings", "Android Auto");
        both("auto-none", m -> { m.auto = null; m.have.clear(); }, "Settings", "Android Auto");
        both("home-no-auto", m -> m.auto = null);
        both("home-songs", m -> { m.canSongs = m.music = true; m.song = "Evening Drive"; m.player = "My phone"; });
        both("ready-songs", m -> { m.canSongs = true; m.home = false; }, "Settings", "Get ready");
        both("home-paused", m -> m.playing = false);
        both("driving-low", m -> { m.driving = true; m.kmh = 48; m.book.odometer = 24662; });
        both("home-auto-live", m -> m.autoLive = true);
        both("name", m -> {}, "Settings", "Your name");
        both("pin", m -> {}, "Settings", "Lock My Punch", "2", "5", "8");
        both("odometer", m -> {}, "Settings", "Odometer");
        both("backup", m -> {}, "Settings", "Backup");
        both("backup-none", m -> { m.backups = new ArrayList<>(); m.backedUp = null; }, "Settings", "Backup");
        both("updates-none", m -> m.updateNote = "No internet. Turn on the hotspot of your phone and try again", "Settings", "PunchPlay updates");
        both("updates", m -> { for (int i = 0; i < 3; i++) { Model.Update u = new Model.Update(); u.name = new String[] {"PunchPlay", "Punch Notes", "Punch Radio"}[i]; u.version = "1.2.0"; u.now = i == 2 ? null : i == 0 ? "1.1.0" : "1.2.0"; u.newer = i == 0; u.percent = i == 2 ? 46 : -1; m.updates.add(u); } }, "Settings", "PunchPlay updates");
        both("app-for-radio", m -> {}, "Settings", "Radio button");
        both("apps-driving", m -> { m.driving = true; m.kmh = 40; }, "Apps");
        for (int i = 0; i < 3; i++) { Pretend m = new Pretend(); m.time = LocalDateTime.of(2026, 12, 30, 18, 48); m.driving = i == 1; m.kmh = i == 1 ? 64 : 0; Screens s = new Screens(m); if (i == 0) s.welcome(); else if (i == 1) s.takeBreak(2); else s.takePhone(); shot(new String[] {"welcome", "break", "take-phone"}[i], m, s); }
        for (int i = 0; i < 1; i++) { Pretend m = new Pretend(); Screens s = new Screens(m); s.ask("Get AMARadio for this button?", "Free internet radio with over 700 Indian stations and no ads, 19 MB. The stereo's own FM radio needs no internet.", "Install", () -> {}, "Use own radio", () -> {}); shot("radio-question", m, s); }
        // A screen wider than the stereo's, such as a phone on its side: nothing may stop at our own edge.
        for (int i = 0; i < 2; i++) {
            Pretend m = new Pretend();
            Screens w = new Screens(m);
            if (i == 0) w.welcome(); else w.ask("Get AMARadio for this button?", "Free internet radio with over 700 Indian stations and no ads, 19 MB. The stereo's own FM radio needs no internet.", "Install", () -> {}, "Use own radio", () -> {});
            ComputerPen p = new ComputerPen(1600, 720);
            p.fill(Theme.DAY.bg);
            w.draw(p);
            javax.imageio.ImageIO.write(p.picture, "png", new File(out, i == 0 ? "wide-welcome.png" : "wide-question.png"));
        }
        // The hand from 0 to the end and back, and every line under the name.
        for (int i = 0; i <= 4; i++) { Home.still = new double[] {0, .25, .5, .85, 1}[i]; Pretend m = new Pretend(); Screens s = new Screens(m); s.over = s.home.new Welcome(Hello.ALWAYS[i]); shot("welcome-" + i, m, s); }
        Home.still = 0;
        java.util.Set<String> lines = new java.util.TreeSet<>(java.util.Arrays.asList(Hello.ALWAYS));
        for (String sky : new String[] {"fog", "rain", "storm", "snow", "wind"}) for (int hour : new int[] {7, 23}) { Pretend m = new Pretend(); m.skyIcon = sky; m.book.odometer = 24662; m.time = LocalDateTime.of(2026, 12, 30, hour, 5); lines.addAll(Hello.now(m)); }
        for (String t : lines) { Pretend m = new Pretend(); Screens s = new Screens(m); s.over = s.home.new Welcome(t); s.draw(new ComputerPen(w, h)); if (!s.ui.cut.isEmpty()) bad.add("hello: " + t); }
        both("said", m -> m.say("Saved: 16.3 km per litre"));
        if (!bad.isEmpty()) { for (String b : bad) System.out.println("Does not fit, " + b); System.exit(1); }
        System.out.println("Every word fits");
    }
}
