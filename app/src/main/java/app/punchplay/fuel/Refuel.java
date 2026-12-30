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

    public Refuel(LocalDateTime when, double odometer, double litres, double paid, boolean full, boolean light, boolean missedBefore) {
        this.when = when; this.odometer = odometer; this.litres = litres; this.paid = paid; this.full = full; this.light = light; this.missedBefore = missedBefore;
    }

    public double price() { return paid / litres; }
}
