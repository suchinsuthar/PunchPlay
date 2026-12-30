package app.punchplay.fuel;

import java.time.LocalDateTime;

/** One visit to the petrol pump. */
public final class Refuel {
    public final LocalDateTime when;
    /** Odometer in km. */
    public final double odometer;
    public final double litres, paid;
    public final boolean full, light;
    /** At least one refuel before this one was never written down. */
    public final boolean missedBefore;

    /** The time for changes. The stereo puts in the one it gets by GPS, as its own clock is often wrong. */
    public static java.util.function.LongSupplier clock = System::currentTimeMillis;
    /** The same on the phone and on the stereo. */
    public final String id;
    /** When it was typed or last corrected, in milliseconds since 1970. The newer one counts when both sides have it. */
    public final long changed;

    public Refuel(LocalDateTime when, double odometer, double litres, double paid, boolean full, boolean light, boolean missedBefore, String id, long changed) {
        this.when = when; this.odometer = odometer; this.litres = litres; this.paid = paid; this.full = full; this.light = light; this.missedBefore = missedBefore; this.id = id; this.changed = changed;
    }

    /** From before there were ids: both sides work out the same one from what it says. */
    public Refuel(LocalDateTime when, double odometer, double litres, double paid, boolean full, boolean light, boolean missedBefore) {
        this(when, odometer, litres, paid, full, light, missedBefore, String.format("%016x", java.util.Objects.hash(when, Math.round(odometer)) * 0x9E3779B97F4A7C15L), 0);
    }

    public static Refuel of(LocalDateTime when, double odometer, double litres, double paid, boolean full, boolean light, boolean missedBefore) {
        return new Refuel(when, odometer, litres, paid, full, light, missedBefore, String.format("%016x", new java.security.SecureRandom().nextLong()), clock.getAsLong());
    }

    public double price() { return paid / litres; }
}
