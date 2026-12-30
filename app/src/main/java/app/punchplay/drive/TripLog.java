package app.punchplay.drive;

import app.punchplay.data.Book;
import java.time.LocalDateTime;

/**
 * Turns speed into trips. A trip starts when the car moves and ends after five minutes of standing. The one going on is kept
 * in the book's settings as well, because the power goes without warning, and it goes on if the car starts again soon.
 */
public final class TripLog {
    static final double END_MIN = 5;
    private static final String OPEN = "open trip";
    private final Book book;
    private Book.Trip now;
    private double standing;
    private long last = -1;

    /** When the trip in the settings was last heard of. Whether it still goes on is only known once the clock is right. */
    private LocalDateTime heard;

    public TripLog(Book book) {
        this.book = book;
        String[] p = book.get(OPEN, "").split(" ");
        if (p.length != 5) return;
        try {
            now = new Book.Trip(LocalDateTime.parse(p[0]), Double.parseDouble(p[1]), Double.parseDouble(p[2]), Double.parseDouble(p[3]));
            heard = LocalDateTime.parse(p[4]);
        } catch (RuntimeException e) { now = null; book.set(OPEN, (String) null); }
    }

    /** The trip going on, or null. */
    public Book.Trip now() { return now; }

    /**
     * Call it about once a second. clock: milliseconds since the stereo started. km and litres: since the last call, litres NaN
     * without a plug. Only once the time is known to be right. True when a trip has ended.
     */
    public boolean tick(LocalDateTime time, long clock, double kmh, double km, double litres) {
        double min = last < 0 ? 0 : Math.max(0, clock - last) / 60000.0;
        last = clock;
        boolean moving = kmh >= 3 || km > .002;
        boolean ended = false;
        if (heard != null) {
            double off = java.time.Duration.between(heard, time).toMillis() / 60000.0;
            heard = null;
            if (off < 0 || off > END_MIN) { finish(); ended = true; }
        }
        if (min > END_MIN && now != null) { finish(); ended = true; min = 0; } // The stereo slept.
        min = Math.min(min, .5);
        if (moving) {
            if (now == null) now = new Book.Trip(time, 0, 0, Double.isNaN(litres) ? Double.NaN : 0);
            // Red lights belong to the trip.
            double all = min + standing;
            standing = 0;
            now.km += km;
            now.minutes += all;
            now.litres += litres; // One stretch without the plug and the sum is no longer known.
            book.drove(time.toLocalDate(), km, all, litres);
        } else if (now != null) {
            standing += min;
            if (!Double.isNaN(litres)) { now.litres += litres; book.drove(time.toLocalDate(), 0, 0, litres); }
            if (standing > END_MIN) { finish(); ended = true; }
        } else if (litres > 0) book.drove(time.toLocalDate(), 0, 0, litres);
        return ended;
    }

    /** Before the book is saved. */
    public void keep(LocalDateTime time) { if (heard == null) book.set(OPEN, now == null ? null : now.start + " " + now.km + " " + now.minutes + " " + now.litres + " " + time); }

    private void finish() {
        if (now.km >= .3) book.add(now); // Not for moving the car in the yard.
        now = null;
        standing = 0;
        book.set(OPEN, (String) null);
    }
}
