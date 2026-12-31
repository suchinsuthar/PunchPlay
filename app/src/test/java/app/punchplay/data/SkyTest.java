package app.punchplay.data;

import static org.junit.Assert.*;
import app.punchplay.ui.Icons;
import org.junit.Test;

public class SkyTest {
    /** Every code Open-Meteo can send. */
    private static final int[] CODES = {0, 1, 2, 3, 45, 48, 51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 71, 73, 75, 77, 80, 81, 82, 85, 86, 95, 96, 97, 99};

    @Test public void everyKindHasItsIconAndItsWord() {
        java.util.Set<String> seen = new java.util.TreeSet<>();
        for (int c : CODES) for (boolean day : new boolean[] {true, false}) {
            for (double wind : new double[] {0, 60}) for (int chance : new int[] {0, 30, 90}) for (double sight : new double[] {200, 9000}) {
                String[] l = Sky.look(c, day, sight, wind, chance);
                assertFalse(Icons.of(l[0]).isEmpty()); // Throws when there is no such icon.
                assertFalse(l[1].isEmpty());
                seen.add(l[0]);
            }
            if (!day) assertFalse("no sun at night: " + c, Sky.icon(c, false).equals("sun") || Sky.icon(c, false).equals("partly") || Sky.icon(c, false).equals("showers"));
        }
        assertEquals("[cloudy, drizzle, fog, hail, heavy rain, moon, partly, partly night, rain, showers, sleet, snow, storm, sun, wind]", seen.toString());
    }

    @Test public void wordsAndIconsAgree() {
        assertArrayEquals(new String[] {"fog", "Foggy"}, Sky.look(0, true, 300, 0, 0));
        assertArrayEquals(new String[] {"showers", "Rain 60%"}, Sky.look(3, true, 9000, 0, 60));
        assertArrayEquals(new String[] {"rain", "Rain 60%"}, Sky.look(3, false, 9000, 0, 60));
        assertArrayEquals(new String[] {"cloudy", "Rain 30%"}, Sky.look(3, true, 9000, 0, 30));
        assertArrayEquals(new String[] {"snow", "Snow 70%"}, Sky.look(73, true, 9000, 0, 70));
        assertArrayEquals(new String[] {"storm", "Storm 70%"}, Sky.look(95, true, 9000, 0, 70));
        assertEquals("storm", Sky.icon(97, true));
        assertArrayEquals(new String[] {"wind", "Windy"}, Sky.look(1, true, 9000, 45, 0));
    }
}
