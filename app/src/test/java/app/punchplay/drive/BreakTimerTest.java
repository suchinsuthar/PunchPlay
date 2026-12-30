package app.punchplay.drive;

import static org.junit.Assert.*;
import org.junit.Test;

public class BreakTimerTest {
    private final BreakTimer b = new BreakTimer();
    private long now;
    private int popups;
    private void go(int minutes, boolean moving) { for (int i = 0; i < minutes * 60; i++) { now += 1000; if (b.tick(now, moving)) popups++; } }

    @Test public void oncePerTwoHours() { go(119, true); assertEquals(0, popups); go(2, true); assertEquals(1, popups); go(110, true); assertEquals(1, popups); go(10, true); assertEquals(2, popups); }
    @Test public void aRealStopStartsAfresh() { go(110, true); go(11, false); go(119, true); assertEquals(0, popups); go(2, true); assertEquals(1, popups); }
    @Test public void redLightsAreStillDriving() { for (int i = 0; i < 13; i++) { go(8, true); go(2, false); } assertEquals(1, popups); }
    @Test public void stereoSleptWhileParked() { go(100, true); now += 3600000; go(100, true); assertEquals(0, popups); }
    @Test public void neverWhileStanding() { go(115, true); go(9, false); assertEquals(0, popups); go(1, true); assertEquals(1, popups); }
}
