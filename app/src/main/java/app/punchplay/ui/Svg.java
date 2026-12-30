package app.punchplay.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reads the path of a line icon and turns it into moves, lines and curves. */
public final class Svg {
    public interface Sink {
        void move(double x, double y);
        void line(double x, double y);
        void curve(double a, double b, double c, double d, double x, double y);
        void close();
    }

    private static final Pattern PART = Pattern.compile("[A-Za-z]|-?(?:\\d*\\.\\d+|\\d+)");
    private Svg() {}

    public static void draw(String path, Sink out) {
        List<String> t = new ArrayList<>();
        Matcher m = PART.matcher(path);
        while (m.find()) t.add(m.group());
        double x = 0, y = 0, sx = 0, sy = 0;
        char c = 'M';
        for (int i = 0; i < t.size(); ) {
            if (Character.isLetter(t.get(i).charAt(0))) c = t.get(i++).charAt(0);
            char k = Character.toUpperCase(c);
            boolean rel = Character.isLowerCase(c);
            double ox = rel ? x : 0, oy = rel ? y : 0;
            if (k == 'Z') { out.close(); x = sx; y = sy; continue; }
            int n = k == 'M' || k == 'L' ? 2 : k == 'H' || k == 'V' ? 1 : k == 'C' ? 6 : k == 'A' ? 7 : -1;
            if (n < 0) throw new IllegalArgumentException("Unknown " + c + " in " + path);
            double[] v = new double[n];
            for (int j = 0; j < n; j++) {
                String s = t.get(i);
                // The two flags of an arc may be written without a space: "11" is 1 and 1.
                if (k == 'A' && (j == 3 || j == 4) && s.length() > 1) { v[j] = s.charAt(0) - '0'; t.set(i, s.substring(1)); } else { v[j] = Double.parseDouble(s); i++; }
            }
            switch (k) {
                case 'M': x = sx = ox + v[0]; y = sy = oy + v[1]; out.move(x, y); c = rel ? 'l' : 'L'; break;
                case 'L': x = ox + v[0]; y = oy + v[1]; out.line(x, y); break;
                case 'H': x = ox + v[0]; out.line(x, y); break;
                case 'V': y = oy + v[0]; out.line(x, y); break;
                case 'C': out.curve(ox + v[0], oy + v[1], ox + v[2], oy + v[3], ox + v[4], oy + v[5]); x = ox + v[4]; y = oy + v[5]; break;
                default: arc(out, x, y, v[0], v[1], v[2], v[3] != 0, v[4] != 0, ox + v[5], oy + v[6]); x = ox + v[5]; y = oy + v[6];
            }
        }
    }

    /** As the SVG standard works it out, in pieces of at most a quarter turn. */
    private static void arc(Sink out, double x1, double y1, double rx, double ry, double tilt, boolean large, boolean sweep, double x2, double y2) {
        if (x1 == x2 && y1 == y2) return;
        double p = Math.toRadians(tilt), cp = Math.cos(p), sp = Math.sin(p), dx = (x1 - x2) / 2, dy = (y1 - y2) / 2;
        double a = cp * dx + sp * dy, b = -sp * dx + cp * dy, big = a * a / (rx * rx) + b * b / (ry * ry);
        if (big > 1) { rx *= Math.sqrt(big); ry *= Math.sqrt(big); }
        double f = Math.sqrt(Math.max(0, (rx * rx * ry * ry - rx * rx * b * b - ry * ry * a * a) / (rx * rx * b * b + ry * ry * a * a))) * (large == sweep ? -1 : 1);
        double cx = f * rx * b / ry, cy = -f * ry * a / rx, mx = cp * cx - sp * cy + (x1 + x2) / 2, my = sp * cx + cp * cy + (y1 + y2) / 2;
        double from = Math.atan2((b - cy) / ry, (a - cx) / rx), turn = Math.atan2((-b - cy) / ry, (-a - cx) / rx) - from;
        if (sweep && turn < 0) turn += 2 * Math.PI;
        if (!sweep && turn > 0) turn -= 2 * Math.PI;
        int n = (int) Math.ceil(Math.abs(turn) / (Math.PI / 2) - 1e-9);
        double step = turn / n, h = 4 / 3.0 * Math.tan(step / 4);
        for (int i = 0; i < n; i++) {
            double s = from + i * step, e = s + step;
            double[] q = {Math.cos(s) - h * Math.sin(s), Math.sin(s) + h * Math.cos(s), Math.cos(e) + h * Math.sin(e), Math.sin(e) - h * Math.cos(e), Math.cos(e), Math.sin(e)};
            double[] r = new double[6];
            for (int j = 0; j < 6; j += 2) { r[j] = cp * rx * q[j] - sp * ry * q[j + 1] + mx; r[j + 1] = sp * rx * q[j] + cp * ry * q[j + 1] + my; }
            out.curve(r[0], r[1], r[2], r[3], r[4], r[5]);
        }
    }
}
