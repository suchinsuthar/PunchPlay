package app.punchplay.data;

/** Air quality, weather words, and day or night. From Car Home 1.3.0 by Tanmay Pandey (MIT licence, see NOTICE). */
public final class Sky {
    private static final double[][] PM25 = {{30, 50}, {60, 100}, {90, 200}, {120, 300}, {250, 400}, {380, 500}};
    private static final double[][] PM10 = {{50, 50}, {100, 100}, {250, 200}, {350, 300}, {430, 400}, {510, 500}};
    private Sky() {}

    private static double sub(double v, double[][] table) {
        double lo = 0, index = 0;
        for (double[] step : table) {
            if (v <= step[0]) return index + (v - lo) * (step[1] - index) / (step[0] - lo);
            lo = step[0];
            index = step[1];
        }
        return 500;
    }

    /** On India's scale, from the last 24 hours. 0 means not known: the rule asks for at least 16 of them. */
    public static int aqi(double[] pm25, double[] pm10) {
        double a = average(pm25), b = average(pm10);
        if (Double.isNaN(a) && Double.isNaN(b)) return 0;
        return (int) Math.max(1, Math.round(Math.max(Double.isNaN(a) ? 0 : sub(a, PM25), Double.isNaN(b) ? 0 : sub(b, PM10))));
    }

    private static double average(double[] hours) {
        double sum = 0;
        int n = 0;
        for (double h : hours) if (!Double.isNaN(h) && h >= 0) { sum += h; n++; }
        return n < 16 ? Double.NaN : sum / n;
    }

    public static String word(int c) {
        return c <= 1 ? "Clear" : c == 2 ? "Some cloud" : c == 3 ? "Cloudy" : c <= 48 ? "Misty" : c <= 57 ? "Drizzle" : c <= 67 ? "Rain" : c <= 77 ? "Snow" : c <= 82 ? "Rain" : c <= 86 ? "Snow" : "Storm";
    }

    public static String icon(int c, boolean day) {
        return c <= 1 ? (day ? "sun" : "moon") : c <= 3 ? "cloud" : c <= 48 ? "fog" : c >= 95 ? "storm" : c >= 71 && c <= 77 || c == 85 || c == 86 ? "snow" : "rain";
    }

    /** From the sun's height above the horizon. now: milliseconds since 1970. */
    public static boolean isDay(long now, double lat, double lon) {
        double d = now / 86400000.0 - 10957.5;
        double g = Math.toRadians(357.529 + 0.98560028 * d), q = 280.459 + 0.98564736 * d;
        double l = Math.toRadians(q + 1.915 * Math.sin(g) + 0.020 * Math.sin(2 * g)), e = Math.toRadians(23.439);
        double ra = Math.atan2(Math.cos(e) * Math.sin(l), Math.cos(l)), dec = Math.asin(Math.sin(e) * Math.sin(l));
        double hour = Math.toRadians((18.697374558 + 24.06570982441908 * d) % 24 * 15 + lon) - ra, la = Math.toRadians(lat);
        return Math.toDegrees(Math.asin(Math.sin(la) * Math.sin(dec) + Math.cos(la) * Math.cos(dec) * Math.cos(hour))) > -0.833;
    }
}
