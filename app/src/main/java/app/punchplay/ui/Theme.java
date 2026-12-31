package app.punchplay.ui;

/** Light by day, dark at night. */
public final class Theme {
    public final int bg, panel, face, rim, ink, soft, minor, track, alert;
    public static final int ACCENT = 0xFFF06A1D, ON_ACCENT = 0xFF171411;
    public final boolean night;

    private Theme(boolean night, int bg, int panel, int face, int rim, int ink, int soft, int minor, int track, int alert) {
        this.night = night; this.bg = bg; this.panel = panel; this.face = face; this.rim = rim; this.ink = ink; this.soft = soft; this.minor = minor; this.track = track; this.alert = alert;
    }

    private static final int[][] LEVELS = {{0xFFD0241F, 0xFFEB9500, 0xFF1F9D4D}, {0xFFF0564A, 0xFFFFB52E, 0xFF3FBF6B}};
    /** 0 is red, a half amber, 1 green, with everything in between. */
    public int level(double t) {
        t = Math.max(0, Math.min(1, t)) * 2;
        int[] l = LEVELS[night ? 1 : 0];
        int from = t < 1 ? l[0] : l[1], to = t < 1 ? l[1] : l[2];
        double k = t < 1 ? t : t - 1;
        int out = 0xFF;
        for (int s = 16; s >= 0; s -= 8) out = out << 8 | (int) Math.round((from >> s & 255) * (1 - k) + (to >> s & 255) * k);
        return out;
    }
    /** share of a full tank: green from three quarters up, red where the reserve begins. */
    public int fuel(double share) { return level((share - .12) / .63); }
    /** Green in town, then amber, and red from the limit on. With 80 allowed: green up to 48, amber at 64. */
    public int speed(double kmh, int limit) { return level(2.5 - 2.5 * kmh / (limit > 0 ? limit : 80)); }

    /** The gauge when it is far too fast. */
    public static final Theme DANGER = new Theme(true, 0xFFB3121A, 0xFFB3121A, 0xFFB3121A, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFFFE1DE, 0xFFF3A6A2, 0xFF7D0B11, 0xFFFFFFFF);
    public static final Theme DAY = new Theme(false, 0xFFDDE1E4, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFAEB6BC, 0xFF1A1C1E, 0xFF50575D, 0xFF8E979E, 0xFFCDD3D8, 0xFFC4161C);
    public static final Theme NIGHT = new Theme(true, 0xFF14110F, 0xFF2A2521, 0xFF1F1B18, 0xFF4A4239, 0xFFF3E9D8, 0xFFC9BCA8, 0xFF8F8474, 0xFF4A4239, 0xFFFF6F61);
}
