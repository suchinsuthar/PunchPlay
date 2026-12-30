package app.punchplay.drive;

import static org.junit.Assert.*;
import app.punchplay.data.Book;
import java.time.LocalDateTime;
import org.junit.Test;

public class TripLogTest {
    private final Book book = new Book();
    private TripLog log = new TripLog(book);
    private LocalDateTime time = LocalDateTime.parse("2026-12-30T09:00:00");
    private long clock = 5000;

    private int drive(int seconds, double kmh) { int ended = 0; for (int i = 0; i < seconds; i++) { time = time.plusSeconds(1); clock += 1000; if (log.tick(time, clock, kmh, kmh / 3600, Double.NaN)) ended++; } return ended; }

    @Test public void redLightsBelongToTheTripAndALongStopEndsIt() {
        assertEquals(0, drive(600, 36)); assertEquals(0, drive(120, 0)); assertEquals(0, drive(600, 36)); assertEquals(1, drive(400, 0));
        assertEquals(1, book.trips.size());
        assertEquals(12, book.trips.get(0).km, .1);
        assertEquals("with the red light, without the parking", 22, book.trips.get(0).minutes, .1);
        assertEquals(12, book.days.get(time.toLocalDate()).clone()[0], .1);
    }

    @Test public void goesOnAfterAPowerCut() {
        drive(600, 60); log.keep(time);
        Book b = Book.load(book.save());
        log = new TripLog(b); time = time.plusMinutes(2); clock = 0;
        for (int i = 0; i < 300; i++) { time = time.plusSeconds(1); clock += 1000; log.tick(time, clock, 60, 1 / 60.0, Double.NaN); }
        assertEquals(0, b.trips.size());
        assertEquals(15, log.now().km, .1);
        log.keep(time);
        b = Book.load(b.save());
        log = new TripLog(b);
        assertTrue("an hour later it was a trip of its own", log.tick(time.plusHours(1), 1000, 0, 0, Double.NaN));
        assertEquals(1, b.trips.size());
    }

    @Test public void movingInTheYardIsNoTrip() { drive(20, 8); drive(400, 0); assertEquals(0, book.trips.size()); }

    @Test public void theStereoSleptOvernight() { drive(600, 36); time = time.plusHours(9); clock += 9 * 3600000L; assertEquals(1, drive(1, 0)); assertEquals(10, book.trips.get(0).minutes, .1); }

    @Test public void drivingOrNot() {
        Guard g = new Guard();
        long t = 0;
        assertFalse(g.tick(t, 4)); assertTrue(g.tick(t += 1000, 8)); assertTrue("crawling in a jam", g.tick(t += 60000, 4));
        assertTrue(g.tick(t += 1000, 0)); assertTrue(g.tick(t += 9000, 0)); assertFalse("ten seconds standing", g.tick(t += 1000, 0));
        assertTrue(g.tick(t += 1000, 50)); assertTrue("a tunnel", g.tick(t += 1000, Double.NaN)); assertTrue(g.tick(t += 50000, Double.NaN)); assertFalse(g.tick(t + 60000, Double.NaN));
    }

    @Test public void gpsWithAndWithoutSpeed() {
        assertEquals(0, Distance.km(1, 3, true, .5, 5), 0); assertEquals(.0167, Distance.km(1, 16, true, 16.7, 5), .0001);
        assertEquals("drift", 0, Distance.km(30, 20, false, 0, 5), 0); assertEquals(.1, Distance.km(6, 100, false, 0, 5), .0001); assertEquals("a jump", 0, Distance.km(1, 5000, false, 0, 5), 0);
        assertEquals(60, Distance.kmh(1, 16.667, false, 0, 5), .1); assertTrue(Double.isNaN(Distance.kmh(1, 900, false, 0, 5)));
    }
}
