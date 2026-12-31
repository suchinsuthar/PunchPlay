package app.punchplay.ui;

import app.punchplay.data.Book;
import java.io.File;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Draws every page of the phone app, on a tall and on a short phone: PhonePictures folder. Fails when a word doesn't fit. */
public final class PhonePictures {
    static final class PretendPhone extends PhoneModel {
        final List<Do> asked = new ArrayList<>();
        PretendPhone() { version = "1.2.0"; car = "Tata Punch"; synced = LocalDateTime.of(2026, 12, 30, 16, 40); book = Pretend.book(); reminders = true; }
        @Override public LocalDateTime now() { return LocalDateTime.of(2026, 12, 30, 16, 42); }
        @Override public void go(Do what) { asked.add(what); }
    }
    private static File out;
    private static final List<String> bad = new ArrayList<>();

    private static void both(String name, java.util.function.Consumer<PretendPhone> set, String... taps) throws Exception {
        for (int i = 0; i < 3; i++) {
            int w = 540, h = i == 2 ? 960 : 1200; // The last is an old, short phone.
            float units = PhoneScreens.W * h / w;
            PretendPhone m = new PretendPhone();
            m.book.set("phone theme", i == 1 ? "night" : "day");
            set.accept(m);
            PhoneScreens s = new PhoneScreens(m);
            ComputerPen p = draw(s, w, h, units);
            for (String t : taps) {
                if (t.startsWith("scroll")) { s.ui.down(300, 800); for (int k = 1; k <= 10; k++) s.ui.move(300, 800 - k * Integer.parseInt(t.substring(7)) / 10f); s.ui.up(300, 0); }
                else s.ui.tap(t);
                p = draw(s, w, h, units);
            }
            s.ui.cut.clear();
            p = draw(s, w, h, units);
            if (!s.ui.cut.isEmpty()) bad.add(name + ": " + s.ui.cut);
            javax.imageio.ImageIO.write(p.picture, "png", new File(out, name + new String[] {"-day", "-night", "-short"}[i] + ".png"));
        }
    }
    private static ComputerPen draw(PhoneScreens s, int w, int h, float units) throws Exception { ComputerPen p = new ComputerPen(w, h, PhoneScreens.W, units); s.draw(p, units, 48, 32); return p; }

    public static void main(String[] a) throws Exception {
        out = new File(a[0]);
        out.mkdirs();
        both("p-home", m -> {});
        both("p-home-end", m -> {}, "scroll 700");
        both("p-home-new", m -> { m.car = null; m.synced = null; m.book = new Book(); });
        both("p-home-waiting", m -> { m.waiting = 2; m.book.odometer = 24650; });
        both("p-petrol", m -> {}, "Petrol");
        both("p-petrol-new", m -> m.book = new Book(), "Petrol");
        both("p-charts", m -> {}, "Petrol", "Charts");
        both("p-charts-year", m -> Pictures.longYear(m.book), "Petrol", "Charts", "price 9");
        both("p-charts-new", m -> m.book = new Book(), "Petrol", "Charts");
        both("p-trips", m -> {}, "Trips");
        both("p-trips-before", m -> {}, "Trips", "Month before");
        both("p-trips-new", m -> { m.book = new Book(); m.car = null; }, "Trips");
        both("p-papers", m -> {}, "Papers");
        both("p-papers-new", m -> m.book = new Book(), "Papers");
        both("p-puc", m -> {}, "Papers", "PUC certificate change");
        both("p-service", m -> {}, "Papers", "Service change");
        both("p-add", m -> {}, "Add petrol");
        both("p-add-full", m -> {}, "Add petrol", "₹1,000", "Total paid", "1", "3", "0", "0", "Tank is full");
        both("p-change", m -> {}, "Petrol", "refuel 0");
        both("p-delete", m -> {}, "Petrol", "refuel 0", "Delete refuel");
        both("p-settings", m -> {}, "Settings");
        both("p-settings-update", m -> { m.newer = "1.3.0"; m.car = null; m.reminders = false; }, "Settings", "scroll 300");
        both("p-pair", m -> m.car = null, "Settings", "The car");
        both("p-pair-looking", m -> { m.car = null; m.looking = true; m.note = "On the stereo open Settings, Connections, PunchPlay Phone and tap Pair a phone"; }, "Settings", "The car");
        both("p-pair-digits", m -> { m.car = null; m.digits = "408215"; }, "Settings", "The car");
        both("p-pair-wait", m -> { m.car = null; m.digits = "408215"; m.confirmed = true; }, "Settings", "The car");
        both("p-said", m -> m.say("Saved: 16.3 km per litre"));
        if (!bad.isEmpty()) { for (String b : bad) System.out.println("Does not fit, " + b); System.exit(1); }
        System.out.println("Phone: every word fits");
    }
}
