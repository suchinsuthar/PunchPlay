package app.punchplay.ui;

import static org.junit.Assert.*;
import org.junit.Test;

public class ThemeTest {
    private static boolean red(int c) { return (c >> 16 & 255) > 2 * (c >> 8 & 255); }
    private static boolean green(int c) { return (c >> 8 & 255) > 1.8 * (c >> 16 & 255); }

    @Test public void aFullTankIsGreenAndAnEmptyOneRed() {
        for (Theme t : new Theme[] {Theme.DAY, Theme.NIGHT}) {
            assertTrue(green(t.fuel(1)) && green(t.fuel(.76)));
            assertTrue(red(t.fuel(0)) && red(t.fuel(.13)));
            int half = t.fuel(.45);
            assertFalse(red(half) || green(half));
            assertEquals("solid", 0xFF, half >>> 24);
        }
    }

    @Test public void slowIsGreenAndEightyIsRed() {
        for (Theme t : new Theme[] {Theme.DAY, Theme.NIGHT}) {
            assertTrue(green(t.speed(0, 80)) && green(t.speed(48, 80)));
            assertTrue(red(t.speed(80, 80)) && red(t.speed(130, 80)));
            assertFalse(red(t.speed(64, 80)) || green(t.speed(64, 80)));
            assertEquals("with the warning off, 80 counts", t.speed(70, 80), t.speed(70, 0));
        }
    }

    @Test public void theAlarmStartsAtAHundred() {
        Pretend m = new Pretend();
        m.kmh = 99; assertFalse(m.tooFast(false));
        m.kmh = 100; assertTrue(m.tooFast(false));
        m.kmh = 98; assertTrue("doesn't flicker", m.tooFast(true)); assertFalse(m.tooFast(false));
        m.kmh = 96; assertFalse(m.tooFast(true));
        m.kmh = Double.NaN; assertFalse(m.tooFast(true));
        m.book.set("limit", "120"); m.kmh = 110; assertFalse(m.tooFast(false));
        m.kmh = 121; assertTrue(m.tooFast(false));
    }
}
