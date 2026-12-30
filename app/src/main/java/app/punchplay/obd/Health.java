package app.punchplay.obd;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** The result of one check-up, in words a driver can use. */
public final class Health {
    public static final int GOOD = 0, LOOK = 1, STOP = 2;

    public static final class Line {
        public final int level;
        public final String title, text;
        Line(int level, String title, String text) { this.level = level; this.title = title; this.text = text; }
    }

    public final boolean engineLight;
    /** Self-tests of the exhaust system: finished, and all that this car has. */
    public final int testsReady, tests;
    public final List<String> codes, waiting;
    public final List<Line> lines;

    Health(long status, List<String> codes, List<String> waiting, double temp, double volts, double rpm, double trim) {
        int a = (int) (status >> 24 & 255), b = (int) (status >> 16 & 255), c = (int) (status >> 8 & 255), d = (int) (status & 255);
        engineLight = (a & 128) != 0;
        int has = Integer.bitCount(b & 7) + Integer.bitCount(c), open = Integer.bitCount(b >> 4 & b & 7) + Integer.bitCount(c & d);
        tests = has;
        testsReady = has - open;
        this.codes = Collections.unmodifiableList(codes);
        this.waiting = Collections.unmodifiableList(waiting);

        List<Line> l = new ArrayList<>();
        for (String k : codes) { String[] w = Codes.words(k); l.add(new Line(LOOK, k + ": " + w[0], w[1])); }
        for (String k : waiting) { String[] w = Codes.words(k); l.add(new Line(LOOK, k + ": " + w[0], "Seen once, not confirmed yet. " + w[1])); }
        if (!Double.isNaN(temp)) l.add(temp >= 112 ? new Line(STOP, "Engine too hot", "Stop safely, switch off and let it cool. Don't open the coolant cap") : new Line(GOOD, "Cooling", Math.round(temp) + " °C" + (temp < 70 ? ", still warming up" : "")));
        if (!Double.isNaN(volts)) {
            boolean runs = rpm > 400;
            String v = String.format(java.util.Locale.ROOT, "%.1f V", volts);
            l.add(volts < (runs ? 13 : 12) ? new Line(LOOK, runs ? "Battery isn't charging well" : "Battery is low", v) : new Line(GOOD, "Battery", v + (runs ? ", charging" : "")));
        }
        if (Math.abs(trim) >= 10) l.add(new Line(LOOK, trim > 0 ? "Engine adds extra petrol" : "Engine cuts petrol back", String.format(java.util.Locale.ROOT, "%+.0f%%. Mention this at the service", trim)));
        if (tests > 0) l.add(new Line(GOOD, "Pollution self-tests", testsReady + " of " + tests + " finished"));
        l.sort((x, y) -> y.level - x.level);
        lines = Collections.unmodifiableList(l);
    }

    public int worst() { return lines.isEmpty() ? GOOD : lines.get(0).level; }
    public int toLookAt() { int n = 0; for (Line l : lines) if (l.level > GOOD) n++; return n; }
}
