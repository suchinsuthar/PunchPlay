package app.punchplay.fuel;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Km per litre from refuels. The way it measures comes from Fuel Log 1.3.0 by Tanmay Pandey (MIT licence, see NOTICE),
 * rewritten for petrol only. New here: petrol left from the car's own measurement, and correcting that at each full tank.
 */
public final class Mileage {
    /** A stretch between two moments when the level in the tank was the same, so the petrol used is known exactly. */
    public static final class Stretch {
        public final Refuel end;
        public final double km, litres;
        Stretch(Refuel end, double km, double litres) { this.end = end; this.km = km; this.litres = litres; }
        public double kmPerLitre() { return km / litres; }
    }

    private static final Comparator<Refuel> ORDER = Comparator.<Refuel, java.time.LocalDateTime>comparing(r -> r.when).thenComparingDouble(r -> r.odometer);
    /** With fewer refuels an estimate jumps about too much to show. */
    private static final int ENOUGH = 3, RECENT = 6;
    private Mileage() {}

    static List<Refuel> sorted(List<Refuel> all) { List<Refuel> s = new ArrayList<>(all); s.sort(ORDER); return s; }

    /**
     * Full to full: everything after the first full tank up to and including the next. Part fills in between count too.
     * Light to light: the fuel light comes on at the same level each time, so everything from the first one up to the next.
     */
    public static List<Stretch> exact(List<Refuel> all) {
        List<Refuel> s = sorted(all);
        List<Stretch> out = new ArrayList<>();
        int full = -1, light = -1;
        for (int i = 0; i < s.size(); i++) {
            Refuel r = s.get(i);
            if (r.missedBefore) full = light = -1;
            if (r.light) { if (light >= 0) add(out, s, light, i, light, i - 1); light = i; }
            if (r.full) { if (full >= 0) add(out, s, full, i, full + 1, i); full = i; }
        }
        out.sort(Comparator.comparing((Stretch x) -> x.end.when));
        return out;
    }

    private static void add(List<Stretch> out, List<Refuel> s, int from, int to, int first, int last) {
        double litres = 0, km = s.get(to).odometer - s.get(from).odometer;
        for (int i = first; i <= last; i++) litres += s.get(i).litres;
        if (km > 0 && litres > 0) out.add(new Stretch(s.get(to), km, litres));
    }

    /** The average of all exact stretches, else an estimate from the last few refuels, else NaN. */
    public static double average(List<Refuel> all) {
        double km = 0, litres = 0;
        for (Stretch x : exact(all)) { km += x.km; litres += x.litres; }
        if (litres > 0) return km / litres;
        List<Refuel> s = sorted(all);
        s = s.subList(Math.max(0, s.size() - RECENT), s.size());
        if (s.size() < ENOUGH) return Double.NaN;
        for (int i = 1; i < s.size(); i++) if (!s.get(i).missedBefore) { km += s.get(i).odometer - s.get(i - 1).odometer; litres += s.get(i - 1).litres; }
        return km > 0 && litres > 0 ? km / litres : Double.NaN;
    }

    /** The newest exact stretch, or null. */
    public static Stretch last(List<Refuel> all) { List<Stretch> e = exact(all); return e.isEmpty() ? null : e.get(e.size() - 1); }

    /** What a refuel being typed in would give, before it is saved. NaN until it is a full tank after another one. */
    public static double preview(List<Refuel> before, Refuel now) {
        if (!now.full) return Double.NaN;
        List<Refuel> all = new ArrayList<>(before);
        all.add(now);
        double v = Double.NaN;
        for (Stretch x : exact(all)) if (x.end == now) v = x.kmPerLitre();
        return v;
    }

    /**
     * Litres in the tank now. usedSince: litres the car itself measured since the last refuel, or NaN without an OBD plug.
     * Then the distance since and the average are used. NaN before the first refuel.
     */
    public static double left(List<Refuel> all, double tank, double reserve, double odometer, double usedSince) {
        List<Refuel> s = sorted(all);
        if (s.isEmpty()) return Double.NaN;
        double average = average(all), level = 0;
        for (int i = 0; i < s.size(); i++) {
            Refuel r = s.get(i);
            if (r.missedBefore) level = 0;
            else if (i > 0) level = Double.isNaN(average) ? 0 : Math.max(0, level - Math.max(0, r.odometer - s.get(i - 1).odometer) / average);
            level = r.full ? tank : Math.min(tank, (r.light ? reserve : level) + r.litres);
        }
        double used = !Double.isNaN(usedSince) ? usedSince : Double.isNaN(average) ? 0 : Math.max(0, odometer - s.get(s.size() - 1).odometer) / average;
        return Math.max(0, level - used);
    }

    /**
     * How far the petrol measured through the OBD plug is off, learned at the pump: multiply its figures by this.
     * Each pair is measured and really filled litres between two full tanks. The last five count, and nonsense is ignored.
     */
    public static double correction(List<double[]> pairs) {
        double measured = 0, filled = 0;
        for (double[] p : pairs.subList(Math.max(0, pairs.size() - 5), pairs.size())) if (p[0] > 3 && p[1] / p[0] > .6 && p[1] / p[0] < 1.6) { measured += p[0]; filled += p[1]; }
        return measured > 0 ? filled / measured : 1;
    }
}
