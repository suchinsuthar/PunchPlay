package app.punchplay.sync;

import static org.junit.Assert.*;
import app.punchplay.data.Book;
import app.punchplay.fuel.Refuel;
import java.io.*;
import java.net.*;
import java.time.*;
import java.util.*;
import org.junit.Test;

public class SyncTest {
    private static Refuel r(String when, double odo, double litres, boolean full, String id, long changed) { return new Refuel(LocalDateTime.parse(when), odo, litres, litres * 100, full, false, false, id, changed); }

    /** A pretend stereo at a real socket. */
    private static final class Car implements Sync.Host, Closeable {
        Book book = new Book();
        final Map<String, byte[]> phones = new HashMap<>();
        boolean pairing, yes = true;
        volatile String shown;
        final ServerSocket s = new ServerSocket(0, 9, InetAddress.getLoopbackAddress());
        Car() throws IOException {
            Thread t = new Thread(() -> { while (!s.isClosed()) try (Socket c = s.accept()) { c.setSoTimeout(5000); Sync.serve(c.getInputStream(), c.getOutputStream(), this); } catch (IOException e) { /* The next one. */ } });
            t.setDaemon(true); t.start();
        }
        Socket call() throws IOException { Socket c = new Socket(s.getInetAddress(), s.getLocalPort()); c.setSoTimeout(5000); return c; }
        @Override public String id() { return "car1"; }
        @Override public String name() { return "Punch"; }
        @Override public byte[] secret(String p) { return phones.get(p); }
        @Override public String merge(String p, String t) { book.merge(Book.load(t), null); return book.share(); }
        @Override public boolean pairing() { return pairing; }
        @Override public boolean same(String p, String d) { shown = d; return yes; }
        @Override public void paired(String p, String n, byte[] k) { phones.put(p, k); }
        @Override public void close() throws IOException { s.close(); }
    }

    @Test public void pairAndSync() throws Exception {
        try (Car car = new Car()) {
            try (Socket c = car.call()) { Sync.pair(c.getInputStream(), c.getOutputStream(), "ph", "My phone", (n, d) -> true); fail(); } catch (Sync.Refused e) { assertTrue(e.getMessage().contains("Pair a phone")); }
            car.pairing = true;
            String[] seen = new String[2];
            Sync.Pairing p;
            try (Socket c = car.call()) { p = Sync.pair(c.getInputStream(), c.getOutputStream(), "ph", "My phone", (n, d) -> { seen[0] = n; seen[1] = d; return true; }); }
            assertEquals("Punch", seen[0]);
            assertTrue(seen[1].matches("\\d{6}"));
            assertEquals("the same digits on both", car.shown, seen[1]);
            assertArrayEquals(car.phones.get("ph"), p.secret);

            car.book.refuel(r("2026-12-01T10:00", 20000, 30, true, "a", 1));
            car.book.add(new Book.Trip(LocalDateTime.parse("2026-12-02T09:00"), 41, 60, Double.NaN));
            Book phone = new Book();
            phone.refuel(r("2026-12-05T18:00", 20300, 10, false, "b", 2));
            Book both;
            try (Socket c = car.call()) { both = Book.from(Book.load(Sync.sync(c.getInputStream(), c.getOutputStream(), "ph", "car1", p.secret, phone.save())), phone); }
            assertEquals(2, both.refuels.size());
            assertEquals(1, both.trips.size());
            assertEquals(2, car.book.refuels.size());

            try (Socket c = car.call()) { Sync.sync(c.getInputStream(), c.getOutputStream(), "stranger", "car1", p.secret, "x"); fail(); } catch (Sync.Refused e) { assertTrue(e.getMessage().contains("doesn't know this phone")); }
            try (Socket c = car.call()) { Sync.sync(c.getInputStream(), c.getOutputStream(), "ph", "car1", new byte[32], phone.save()); fail("a wrong secret"); } catch (IOException e) { /* As it should. */ }
            try (Socket c = car.call()) { Sync.sync(c.getInputStream(), c.getOutputStream(), "ph", "car2", p.secret, phone.save()); fail("another car"); } catch (Sync.Refused e) { /* As it should. */ }
        }
    }

    @Test public void eitherSideCanSayNo() throws Exception {
        try (Car car = new Car()) {
            car.pairing = true;
            try (Socket c = car.call()) { Sync.pair(c.getInputStream(), c.getOutputStream(), "ph", "x", (n, d) -> false); fail(); } catch (IOException e) { /* As it should. */ }
            Thread.sleep(100);
            car.yes = false;
            try (Socket c = car.call()) { Sync.pair(c.getInputStream(), c.getOutputStream(), "ph", "x", (n, d) -> true); fail(); } catch (IOException e) { /* As it should. */ }
            assertTrue(car.phones.isEmpty());
        }
    }

    @Test public void someoneInBetweenGivesOtherDigits() throws Exception {
        // Two talks with two keys, as a listener in the middle would need: the driver sees different digits.
        try (Car car = new Car()) {
            car.pairing = true;
            Set<String> d = new HashSet<>();
            for (int i = 0; i < 20; i++) try (Socket c = car.call()) { Sync.pair(c.getInputStream(), c.getOutputStream(), "ph" + i, "x", (n, s) -> { d.add(s); return true; }); }
            assertTrue(d.size() > 18);
        }
    }

    @Test public void theyFindEachOther() throws Exception {
        boolean[] stop = new boolean[1];
        Thread t = new Thread(() -> { try { Finder.announce("0123456789abcdef", "Tata Punch", () -> null, () -> stop[0], x -> {}); } catch (IOException e) { throw new RuntimeException(e); } });
        t.start();
        Finder.Car c = Finder.look(6000, x -> x.id.startsWith("0123"), InetAddress.getLoopbackAddress());
        assertNotNull(c);
        assertEquals("Tata Punch", c.name);
        assertNull("not another car", Finder.look(1000, x -> x.id.startsWith("9"), InetAddress.getLoopbackAddress()));
        stop[0] = true;
        t.join(3000);
        assertFalse(t.isAlive());
    }

    @Test public void nonsenseIsNoTrouble() throws Exception {
        try (Car car = new Car()) {
            Random x = new Random(3);
            for (int i = 0; i < 60; i++) try (Socket c = car.call()) { byte[] b = new byte[x.nextInt(300)]; x.nextBytes(b); if (b.length > 1 && i % 2 == 0) { b[0] = (byte) (1 + i % 4 / 2); b[1] = 1; } c.getOutputStream().write(b); c.shutdownOutput(); c.getInputStream().read(); } catch (IOException e) { /* Hung up on. */ }
            car.phones.put("ph", new byte[32]);
            try (Socket c = car.call()) { assertNotNull(Sync.sync(c.getInputStream(), c.getOutputStream(), "ph", "car1", new byte[32], new Book().save())); }
        }
    }

    // ---- What counts when both sides changed something ----
    @Test public void theNewerChangeCounts() {
        Book car = new Book(), phone = new Book();
        car.refuel(r("2026-12-01T10:00", 20000, 30, true, "a", 5));
        phone.refuel(r("2026-12-01T10:00", 20010, 31, true, "a", 9));
        car.merge(phone, null);
        assertEquals(1, car.refuels.size());
        assertEquals(20010, car.refuels.get(0).odometer, 0);
        car.merge(phone, null);
        phone.merge(car, null);
        assertEquals("twice changes nothing", car.refuels.get(0).litres, phone.refuels.get(0).litres, 0);
        assertEquals(1, phone.refuels.size());
    }

    @Test public void aDeletedRefuelStaysDeleted() {
        Book car = new Book(), phone = new Book();
        Refuel a = r("2026-12-01T10:00", 20000, 30, true, "a", 5);
        car.refuel(a); phone.refuel(a);
        phone.correct(a, null);
        Book p = Book.load(phone.save());
        assertEquals(1, car.merge(p, null));
        assertEquals(0, car.refuels.size());
        assertEquals("and doesn't come back", 0, p.merge(Book.load(car.share()), null));
        assertEquals(0, p.refuels.size());
    }

    @Test public void refuelTypedOnThePhoneHoursLater() {
        Book car = new Book();
        car.refuel(r("2026-12-01T10:00", 20000, 30, true, "a", 1));
        for (int i = 0; i < 10; i++) car.drove(LocalDate.of(2026, 12, 2), 30, 40, Double.NaN);
        // At 20300 the driver filled up and typed it on the phone. Then 45 km more, and only now do they meet.
        car.add(new Book.Trip(LocalDateTime.parse("2026-12-03T11:00"), 45, 60, Double.NaN));
        car.drove(LocalDate.of(2026, 12, 3), 45, 60, Double.NaN);
        Book phone = new Book();
        phone.refuel(r("2026-12-03T10:00", 20310, 20, true, "b", 2));
        car.merge(phone, null);
        assertEquals("the meter as typed, and the way since", 20355, car.odometer, .01);
        assertEquals("full then, less 45 km", 37 - 45 / (310 / 20.0), car.left(), .01);
        assertEquals(15.5, car.average(), .01);
        assertTrue(car.pairs.isEmpty());
    }

    @Test public void papersAndOldBooks() {
        Book car = new Book(), phone = new Book();
        car.set("puc", "2027-01-11");
        phone.merge(car, null);
        assertEquals("2027-01-11", phone.get("puc", ""));
        phone.paper("puc", "2028-01-11");
        car.merge(phone, null);
        assertEquals("2028-01-11", car.get("puc", ""));
        car.set("driver", "Sachin");
        phone.merge(car, null);
        assertEquals("only papers go across", "?", phone.get("driver", "?"));
        // Version 1.0 and 1.1 wrote refuels without an id: both sides must see the same one.
        String old = "PUNCHPLAY 1\nrefuel\t2026-12-01T10:00\t20000.0\t30.0\t3000.0\t1\t0\t0\n";
        Book x = Book.load(old), y = Book.load(old);
        x.merge(y, null);
        assertEquals(1, x.refuels.size());
        assertEquals(x.save(), Book.load(x.save()).save());
    }

    @Test public void settingsStayWhereTheyAre() {
        Book car = new Book(), phone = new Book();
        car.set("pin", "2580");
        car.paper("tyre", "2026-12-01");
        phone.set("phone theme", "night");
        assertFalse("the PIN never leaves the stereo", car.share().contains("2580"));
        Book p = Book.from(Book.load(car.share()), phone);
        assertEquals("night", p.get("phone theme", ""));
        assertEquals("2026-12-01", p.get("tyre", ""));
        assertFalse(phone.share().contains("night"));
    }

    @Test public void refuelTypedDuringTheTripAfterIt() {
        Book car = new Book();
        car.refuel(r("2026-12-01T10:00", 20000, 30, true, "a", 1));
        Book.Trip going = new Book.Trip(LocalDateTime.parse("2026-12-03T10:10"), 7, 12, Double.NaN);
        Book phone = new Book();
        phone.refuel(r("2026-12-03T10:00", 20310, 20, true, "b", 2));
        car.merge(phone, going);
        assertEquals(20317, car.odometer, .01);
    }

    @Test public void aStereoWithAWrongClockStillCorrects() {
        java.util.function.LongSupplier was = Refuel.clock;
        try {
            Refuel.clock = () -> 1000; // 1970: no GPS yet.
            Book car = new Book(), phone = new Book();
            Refuel a = r("2026-12-01T10:00", 20000, 30, true, "a", 1_798_000_000_000L);
            car.refuel(a); phone.refuel(a);
            app.punchplay.fuel.Form f = new app.punchplay.fuel.Form(a);
            f.missed = true;
            car.correct(a, f.refuel(null, a));
            phone.merge(car, null);
            assertTrue(phone.refuels.get(0).missedBefore);
            car.correct(car.refuels.get(0), null);
            phone.merge(car, null);
            assertTrue(phone.refuels.isEmpty());
        } finally { Refuel.clock = was; }
    }

    @Test public void theStereoWasEmptied() {
        Book phone = new Book();
        phone.refuel(r("2026-12-01T10:00", 20000, 30, true, "a", 5));
        phone.add(new Book.Trip(LocalDateTime.parse("2026-12-02T09:00"), 41, 60, Double.NaN));
        phone.days.put(LocalDate.of(2026, 12, 2), new double[] {41, 60});
        Book car = new Book();
        car.merge(phone, null);
        assertEquals("the phone brings it all back", 1, car.refuels.size() * car.trips.size() * car.days.size());
        assertEquals(20041, car.odometer, .01);
    }
}
