package app.punchplay.ui;

import static org.junit.Assert.*;
import app.punchplay.data.Book;
import java.time.LocalDate;
import java.util.List;
import org.junit.Test;

public class ChartsTest {
    @Test public void thePointsAreTheRealFigures() {
        Book b = Pretend.book();
        List<Charts.Point> km = Charts.mileage(b), rs = Charts.prices(b);
        assertEquals("four full tanks make three stretches", 3, km.size());
        assertEquals(505 / 29.5, km.get(0).v, 1e-9);
        assertEquals("the part fill counts in the next stretch", 533 / 31.0, km.get(2).v, 1e-9);
        assertEquals(5, rs.size());
        assertEquals(100, rs.get(0).v, 1e-9);
        assertEquals(4, Charts.since(rs, LocalDate.of(2026, 11, 1)).size());
        assertTrue(Charts.mileage(new Book()).isEmpty());
        assertTrue(Charts.prices(new Book()).isEmpty());
    }

    @Test public void everyValueLiesBetweenTheLines() {
        for (double low = .3; low < 300; low *= 1.13) for (double room = 0; room < 120; room = room * 1.7 + .1) {
            double[] s = Charts.steps(low, low + room);
            assertTrue("lines from " + s[0], s[0] <= low && s[0] + s[1] * s[2] >= low + room);
            assertTrue(s[2] >= 2 && s[2] <= 5);
        }
    }
}
