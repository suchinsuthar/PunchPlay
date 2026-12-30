package app.punchplay.ui;

/** Light by day, dark at night. */
public final class Theme {
    public final int bg, panel, face, rim, ink, soft, minor, track, alert;
    public static final int ACCENT = 0xFFF06A1D, ON_ACCENT = 0xFF171411;
    public final boolean night;

    private Theme(boolean night, int bg, int panel, int face, int rim, int ink, int soft, int minor, int track, int alert) {
        this.night = night; this.bg = bg; this.panel = panel; this.face = face; this.rim = rim; this.ink = ink; this.soft = soft; this.minor = minor; this.track = track; this.alert = alert;
    }

    public static final Theme DAY = new Theme(false, 0xFFDDE1E4, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFAEB6BC, 0xFF1A1C1E, 0xFF50575D, 0xFF8E979E, 0xFFCDD3D8, 0xFFC4161C);
    public static final Theme NIGHT = new Theme(true, 0xFF14110F, 0xFF2A2521, 0xFF1F1B18, 0xFF4A4239, 0xFFF3E9D8, 0xFFC9BCA8, 0xFF8F8474, 0xFF4A4239, 0xFFFF6F61);
}
