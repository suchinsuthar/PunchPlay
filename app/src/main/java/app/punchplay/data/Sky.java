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

    public static String air(int aqi) { return aqi <= 50 ? "good" : aqi <= 100 ? "fair" : aqi <= 200 ? "moderate" : aqi <= 300 ? "poor" : aqi <= 400 ? "very poor" : "severe"; }

    private static double average(double[] hours) {
        double sum = 0;
        int n = 0;
        for (double h : hours) if (!Double.isNaN(h) && h >= 0) { sum += h; n++; }
        return n < 16 ? Double.NaN : sum / n;
    }

    /** c: the code of the World Meteorological Organization that weather services use. */
    public static String word(int c) {
        return c <= 1 ? "Clear" : c == 2 ? "Some cloud" : c == 3 ? "Cloudy" : c <= 48 ? "Foggy" : c <= 55 ? "Drizzle" : c <= 57 ? "Icy rain" : c <= 63 ? "Rain" : c == 65 ? "Heavy rain" : c <= 67 ? "Icy rain" : c <= 77 ? "Snow" : c <= 81 ? "Showers" : c == 82 ? "Heavy rain" : c <= 86 ? "Snow" : c == 95 || c == 97 ? "Storm" : "Hail";
    }

    public static String icon(int c, boolean day) {
        return c <= 1 ? (day ? "sun" : "moon") : c == 2 ? (day ? "partly" : "partly night") : c == 3 ? "cloudy" : c <= 48 ? "fog" : c <= 55 ? "drizzle" : c <= 57 ? "sleet" : c <= 63 ? "rain" : c == 65 ? "heavy rain" : c <= 67 ? "sleet" : c <= 77 ? "snow" : c <= 81 ? (day ? "showers" : "rain") : c == 82 ? "heavy rain" : c <= 86 ? "snow" : c == 95 || c == 97 ? "storm" : "hail";
    }

    public static final int WINDY = 40;
    /** What an hour looks like in words and as an icon. sight in metres, wind in km/h, chance of rain in per cent. */
    public static String[] look(int c, boolean day, double sight, double wind, int chance) {
        if (sight < 500) return new String[] {"fog", "Foggy"};
        String icon = icon(c, day), word = word(c);
        boolean dry = c <= 48;
        if (dry && chance >= 50) { icon = day ? "showers" : "rain"; word = "Rain"; }
        else if (c <= 3 && wind >= WINDY) { icon = "wind"; word = "Windy"; }
        if (chance >= 20 && !word.equals("Windy")) word = (icon.equals("snow") ? "Snow " : icon.equals("storm") ? "Storm " : icon.equals("hail") ? "Hail " : "Rain ") + chance + "%";
        return new String[] {icon, word};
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
