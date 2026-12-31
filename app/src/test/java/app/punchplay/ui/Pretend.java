package app.punchplay.ui;

import app.punchplay.data.Book;
import app.punchplay.fuel.Refuel;
import app.punchplay.obd.Car;
import app.punchplay.obd.PretendPlug;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** A stereo that isn't there: made-up trips and petrol, and a list of what the buttons asked for. */
final class Pretend extends Model {
    LocalDateTime time = LocalDateTime.of(2026, 12, 30, 16, 42);
    final List<String> asked = new ArrayList<>();

    Pretend() {
        version = "1.4.1"; temp = "24°"; sky = "Some cloud"; air = "AQI 342, very poor"; skyIcon = "partly"; playing = true; phone = "My phone"; kmh = 0;
        canSongs = false; location = storage = home = true; auto = "Open Headunit"; have.add("com.andrerinas.headunitrevived"); have.add("org.schabi.newpipe");
        String[][] h = {{"5 pm", "sun", "23°", "Clear"}, {"6 pm", "moon", "21°", "Clear"}, {"7 pm", "partly night", "19°", "Some cloud"}, {"8 pm", "fog", "17°", "Foggy"}, {"9 pm", "rain", "16°", "Rain 60%"}, {"10 pm", "storm", "16°", "Storm 80%"}};
        for (String[] x : h) hours.add(new Hour(x[0], x[1], x[2], x[3]));
        for (String n : "Bluetooth,Bluetooth music,Calculator,Camera,Chrome,Equaliser,File manager,Google Maps,Music player,Phone,Play Store,Radio,Settings,T-Link,Video player,YouTube,Zoom".split(",")) apps.add(new AppItem(n, n));
        book = book();
        book.set("ready", true);
        for (int i = 0; i < 9; i++) backups.add(time.toLocalDate().minusDays(i));
        backedUp = time.withHour(9).withMinute(2);
    }

    static Book book() {
        Book b = new Book();
        Object[][] f = {{"2026-10-23T18:10", 22545, 29.8, true}, {"2026-11-14T10:00", 23050, 29.5, true}, {"2026-12-04T19:20", 23561, 30.2, true}, {"2026-12-12T09:15", 23800, 10.0, false}, {"2026-12-22T20:05", 24094, 21.0, true}};
        for (Object[] o : f) b.refuel(new Refuel(LocalDateTime.parse((String) o[0]), (Integer) o[1], (Double) o[2], (Double) o[2] * 100, (Boolean) o[3], false, false));
        Object[][] t = {{"2026-12-27T11:30", 24.1, 41}, {"2026-12-28T19:15", 6.4, 19}, {"2026-12-29T08:50", 41.7, 64}, {"2026-12-29T18:20", 42.1, 58}, {"2026-12-30T09:05", 18.6, 34}};
        for (int d = 1; d <= 26; d++) b.drove(LocalDate.of(2026, 12, d), 14 + d * 7 % 23, 40, Double.NaN);
        for (int d = 1; d <= 30; d++) b.drove(LocalDate.of(2026, 11, d), 24, 38, Double.NaN);
        for (Object[] o : t) { Book.Trip x = new Book.Trip(LocalDateTime.parse((String) o[0]), (Double) o[1], (Integer) o[2], Double.NaN); b.add(x); b.drove(x.start.toLocalDate(), x.km, x.minutes, Double.NaN); }
        b.odometer = 24318; b.blind = b.blindFull = 224; b.measured = b.measuredFull = 0;
        b.set("puc", "2027-01-11"); b.set("insurance", "2027-08-14"); b.set("service", "26718"); b.set("tyre", "2026-12-19");
        return b;
    }

    /** Lets our own reader talk to the pretend plug from its tests. */
    void plugIn(boolean fault) throws Exception {
        long[] clock = {1000};
        PretendPlug p = new PretendPlug();
        if (!fault) { p.fixed.put("0101", "410100076500"); p.fixed.put("03", "4300"); p.car.put(0x07, "82"); }
        Car c = new Car(new app.punchplay.obd.Plug(p.in, p.out), 1.199, () -> clock[0]);
        c.greet();
        c.discover();
        for (int i = 0; i < 700; i++) { clock[0] += 100; p.car.put(0x05, String.format("%02X", 128 + (int) Math.round(1.5 * Math.sin(i / 90.0)))); p.car.put(0x04, String.format("%02X", 56 + Math.max(0, (int) (90 * Math.sin(i / 60.0))))); c.step(); }
        car = c;
        health = c.check();
        healthAt = time;
        plug = READY; plugName = "OBDII";
    }

    @Override public LocalDateTime now() { return time; }
    @Override public void go(Do what, String with) { asked.add(what + (with.isEmpty() ? "" : " " + with)); }
}
