package app.punchplay.drive;

/** Distance and speed from one satellite position to the next. The first rule is from Car Home 1.3.0 (MIT licence, see NOTICE). */
public final class Distance {
    private Distance() {}

    /** Without a speed, a second's distance can't be told from drift: measure from an older position until it is this old. */
    public static final double PATIENCE = 60;

    /** Kilometres. Ignores the small drift GPS shows while standing. */
    public static double km(double seconds, double metres, boolean hasSpeed, double metresPerSecond, double accuracy) {
        if (seconds <= 0 || seconds > 1800) return 0;
        if (hasSpeed && seconds <= 5) return metresPerSecond < 0.8 ? 0 : metresPerSecond * seconds / 1000;
        // After a gap such as an underpass, use the straight line, if it is believable.
        return accuracy < 50 && metres > 50 && metres / seconds < 45 ? metres / 1000 : 0;
    }

    /** km/h. Some stereos give positions without a speed: then it comes from the distance. NaN when that can't be trusted. */
    public static double kmh(double seconds, double metres, boolean hasSpeed, double metresPerSecond, double accuracy) {
        if (hasSpeed) return metresPerSecond < 0.8 ? 0 : metresPerSecond * 3.6;
        if (seconds <= 0 || seconds > 10 || accuracy > 30) return Double.NaN;
        double v = metres / seconds;
        return v > 60 ? Double.NaN : v < 1.5 ? 0 : v * 3.6;
    }
}
