package app.punchplay.ui;

import static org.junit.Assert.*;
import java.time.LocalDateTime;
import java.util.*;
import org.junit.Test;

public class HelloTest {
    @Test public void anotherLineEachTime() {
        Pretend m = new Pretend();
        Random r = new Random(7);
        Set<String> seen = new HashSet<>();
        String last = "";
        for (int i = 0; i < 2000; i++) {
            String s = Hello.pick(m, r, last);
            assertNotEquals("not twice in a row", last, s);
            seen.add(last = s);
        }
        assertTrue("all of them come by", seen.containsAll(Arrays.asList(Hello.ALWAYS)));
    }

    @Test public void someLinesFitTheDay() {
        Pretend m = new Pretend();
        m.time = LocalDateTime.of(2026, 12, 30, 12, 0);
        m.skyIcon = "sun";
        assertTrue(Hello.now(m).isEmpty());
        m.skyIcon = "fog";
        assertEquals("[Foggy outside. Lights on, go slow]", Hello.now(m).toString());
        m.book.odometer = 24662; m.time = LocalDateTime.of(2026, 12, 30, 23, 0);
        assertEquals(3, Hello.now(m).size());
        int fit = 0;
        Random r = new Random(7);
        for (int i = 0; i < 1000; i++) if (Hello.now(m).contains(Hello.pick(m, r, ""))) fit++;
        assertTrue("now and then: " + fit, fit > 300 && fit < 500);
    }

    @Test public void theHandGoesToTheEndAndBack() {
        assertEquals(0, Home.sweep(0), 0);
        assertEquals(1, Home.sweep(1.55), .001);
        assertEquals(0, Home.sweep(2.8), 0);
        assertEquals(0, Home.sweep(5), 0);
        for (double t = .3; t < 1.5; t += .02) assertTrue(Home.sweep(t + .02) > Home.sweep(t));
        for (double t = 1.6; t < 2.76; t += .02) assertTrue(Home.sweep(t + .02) < Home.sweep(t));
    }
}
