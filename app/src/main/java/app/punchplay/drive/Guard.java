package app.punchplay.drive;

/** Whether the car is being driven, without flickering at every crawl in a jam. */
public final class Guard {
    private boolean driving;
    private long slowSince = -1;

    /** kmh NaN when not known. */
    public boolean tick(long now, double kmh) {
        if (kmh >= 7) { driving = true; slowSince = -1; return true; }
        if (!driving) return false;
        if (kmh >= 3) { slowSince = -1; return true; }
        if (slowSince < 0) slowSince = now;
        // A lost signal may be a tunnel: wait longer.
        if (now - slowSince >= (Double.isNaN(kmh) ? 60000 : 10000)) driving = false;
        return driving;
    }
}
