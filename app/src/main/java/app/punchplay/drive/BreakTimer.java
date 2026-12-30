package app.punchplay.drive;

/** Asks for a break once after two hours at the wheel, then once more for every two hours after that. A stop of ten minutes starts it afresh. */
public final class BreakTimer {
    static final long AFTER = 2 * 3600000L, REST = 10 * 60000L;
    private long driven, last = -1, stopped = -1, next = AFTER;

    /** Call it about once a second. now: milliseconds since the stereo started. True only at the moment to show the popup. */
    public boolean tick(long now, boolean moving) {
        long passed = last < 0 ? 0 : Math.max(0, now - last);
        last = now;
        if (!moving) {
            if (stopped < 0) stopped = now;
            if (now - stopped >= REST) { driven = 0; next = AFTER; return false; }
        } else {
            // The stereo may have slept through the stop.
            if (passed >= REST) { driven = 0; next = AFTER; passed = 0; }
            stopped = -1;
        }
        driven += passed; // Traffic jams and red lights count as driving.
        if (driven < next || !moving) return false;
        next += AFTER;
        return true;
    }

    public long minutes() { return driven / 60000; }
}
