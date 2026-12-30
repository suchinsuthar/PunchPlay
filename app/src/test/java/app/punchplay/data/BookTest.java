package app.punchplay.data;

import static org.junit.Assert.*;
import app.punchplay.fuel.Refuel;
import java.time.*;
import org.junit.Test;

public class BookTest {
    private static Refuel r(String day, double odo, double litres, boolean full) { return new Refuel(LocalDateTime.parse(day + "T10:00"), odo, litres, litres * 100, full, false, false); }

    @Test public void readsBackWhatItSaved() {
        Book b = new Book();
        b.set("driver", "Sachin\tS"); b.refuel(r("2026-12-01", 20000, 30, true)); b.drove(LocalDate.of(2026, 12, 2), 41.25, 60, Double.NaN); b.add(new Book.Trip(LocalDateTime.parse("2026-12-02T09:00"), 41.25, 60, Double.NaN)); b.checkups.put(LocalDateTime.parse("2026-12-02T10:00:05"), "All good");
        Book c = Book.load(b.save());
        assertEquals(b.save(), c.save());
        assertEquals("Sachin S", c.get("driver", ""));
        assertEquals(20041.25, c.odometer, .001);
        assertTrue(Double.isNaN(c.trips.get(0).litres));
    }

    @Test public void oneBadLineCostsNothingElse() {
        String s = new Book().save() + "refuel\tyesterday\tmuch\nset\tdriver\tSachin\nfuture\t1\t2\n";
        Book b = Book.load(s);
        assertEquals("Sachin", b.get("driver", ""));
        assertTrue("kept for a newer version", b.save().contains("future\t1\t2") && b.save().contains("yesterday"));
        assertNull(Book.load("something else"));
        assertNull(Book.load(null));
    }

    @Test public void petrolLeftWithoutAPlug() {
        Book b = new Book();
        assertTrue(Double.isNaN(b.left()));
        b.refuel(r("2026-12-01", 20000, 30, true));
        assertEquals("full", 37, b.left(), .01);
        b.drove(LocalDate.of(2026, 12, 1), 150, 200, Double.NaN);
        assertEquals("15 km a litre until it is known", 27, b.left(), .01);
    }

    @Test public void petrolLeftWithAPlugAndWhatThePumpTeaches() {
        Book b = new Book();
        b.refuel(r("2026-12-01", 20000, 30, true));
        for (int i = 0; i < 100; i++) b.drove(LocalDate.of(2026, 12, 2), 4, 6, .2); // 400 km, 20 litres measured
        assertEquals(17, b.left(), .01);
        b.refuel(r("2026-12-10", 20400, 22, true)); // 22 were really used
        assertEquals(1, b.pairs.size());
        for (int i = 0; i < 50; i++) b.drove(LocalDate.of(2026, 12, 11), 4, 6, .2);
        assertEquals("the plug reads a tenth too little", 37 - 10 * 1.1, b.left(), .01);
    }

    @Test public void changingAndDeletingARefuel() {
        Book b = new Book();
        Refuel x = r("2026-12-01", 20000, 30, true), y = r("2026-12-10", 24000, 25, true);
        b.refuel(x); b.refuel(y);
        Refuel z = r("2026-12-10", 20400, 25, true);
        b.correct(y, z);
        assertEquals(2, b.refuels.size());
        assertEquals(16, app.punchplay.fuel.Mileage.average(b.refuels), .01);
        b.correct(z, null);
        assertEquals(1, b.refuels.size());
    }

    @Test public void updateListOnlyFromTheSameAccount() throws Exception {
        String sum = new String(new char[64]).replace('\0', 'a'), line = "app.punchplay.stereo\tPunchPlay\t2\t1.1.0\t26\t%s\t500000\t" + sum + "\n";
        String good = "https://github.com/suchinsuthar/PunchPlay/releases/download/v1.1.0/PunchPlay-1.1.0.apk";
        String all = "PUNCHPLAY-APPS 1\n" + String.format(line, good) + String.format(line, "https://github.com/someone/PunchPlay/x.apk") + String.format(line, "http://github.com/suchinsuthar/x.apk") + "broken\tline\n" + String.format(line, good).replace("\t26\t", "\t34\t");
        assertEquals(1, Updates.read(all, "suchinsuthar", 28).size());
        assertEquals("1.1.0", Updates.read(all, "SuchinSuthar", 28).get(0).version);
        try { Updates.read("<html>", "suchinsuthar", 28); fail(); } catch (java.io.IOException e) { /* As it should. */ }
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        try { Updates.copyExactly(new java.io.ByteArrayInputStream(new byte[10]), out, 10, sum, n -> {}); fail("a changed file"); } catch (java.io.IOException e) { /* As it should. */ }
        Updates.copyExactly(new java.io.ByteArrayInputStream(new byte[0]), out, 0, "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855", n -> {});
    }
}
