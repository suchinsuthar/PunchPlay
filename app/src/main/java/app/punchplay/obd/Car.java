package app.punchplay.obd;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.LongSupplier;

/**
 * Keeps the car's live values up to date. It finds out by itself what this car can tell, asks for fast-changing values
 * more often, and bundles questions where the car allows that. It only reads: nothing in the car is ever changed or cleared.
 */
public final class Car {
    /** For petrol with 20% ethanol, as sold in India: grams of air burnt with a gram of it, and grams in a litre. */
    private static final double AIR_PER_FUEL = 13.5, GRAMS_PER_LITRE = 754;
    private static final int TOGETHER = 6, HISTORY_MS = 60000;

    /** One value over time. */
    public static final class Reading {
        public double now, low = Double.POSITIVE_INFINITY, high = Double.NEGATIVE_INFINITY;
        long at = Long.MIN_VALUE / 2, asked = Long.MIN_VALUE / 2;
        /** Time and value of the last minute. */
        final ArrayDeque<double[]> minute = new ArrayDeque<>();
    }

    private final Plug plug;
    private final LongSupplier clock;
    private final double engineLitres;
    private final Map<Pid, Reading> readings = Collections.synchronizedMap(new EnumMap<>(Pid.class));
    private final Set<Pid> gives = EnumSet.noneOf(Pid.class);
    private boolean can, bundle;
    private int silent;
    private volatile double plugVolts = Double.NaN;
    private long voltsAt = Long.MIN_VALUE / 2;

    /** clock: milliseconds that never jump, such as the time since the stereo started. */
    public Car(Plug plug, double engineLitres, LongSupplier clock) { this.plug = plug; this.engineLitres = engineLitres; this.clock = clock; }

    /** Sets the plug up. Throws when whatever answers isn't an ELM327. */
    public void greet() throws IOException {
        try { plug.ask("ATZ", 5000); } catch (Plug.Silent e) { /* Some copies restart without a word. */ }
        if (!plug.ask("ATE0", 2000).contains("OK")) throw new IOException("Not an OBD plug");
        for (String s : new String[] {"ATL0", "ATS0", "ATH0", "ATAT1", "ATSP0"}) plug.ask(s, 2000);
    }

    /** Asks the car what it can tell. False while the ignition is off. */
    public boolean discover() throws IOException {
        gives.clear();
        readings.clear();
        silent = 0;
        plugVolts = volts();
        for (int from = 0; from < 0x100; from += 0x20) {
            List<String> l;
            try { l = plug.ask(String.format(Locale.ROOT, "01%02X", from), from == 0 ? 15000 : 4000); } catch (Plug.Silent e) { if (from == 0) return false; break; }
            long bits = Answer.bits(l, from);
            if (bits == 0) { if (from == 0) return false; break; }
            for (int i = 1; i <= 32; i++) if ((bits >> 32 - i & 1) == 1 && Pid.of(from + i) != null) gives.add(Pid.of(from + i));
            if ((bits & 1) == 0) break;
        }
        for (Pid p : gives) readings.put(p, new Reading());
        List<String> kind = plug.ask("ATDPN", 2000);
        String k = kind.isEmpty() ? "" : kind.get(0);
        can = !k.isEmpty() && "6789ABC".indexOf(k.charAt(k.length() - 1)) >= 0;
        bundle = can && gives.size() > 1;
        return true;
    }

    /** What this car can tell. */
    public Set<Pid> gives() { return Collections.unmodifiableSet(gives); }

    /** One round: asks for what is due. False when the car has gone quiet, as it does when the ignition is switched off. */
    public boolean step() throws IOException {
        List<Pid> due = due();
        if (due.isEmpty()) return true;
        long now = clock.getAsLong();
        for (Pid p : due) readings.get(p).asked = now;
        StringBuilder q = new StringBuilder("01");
        for (Pid p : due) q.append(String.format(Locale.ROOT, "%02X", p.code));
        Map<Pid, Double> got;
        try { got = Answer.values(plug.ask(q.toString(), 3000), due); } catch (Plug.Silent e) { got = Collections.emptyMap(); }
        if (due.size() > 1 && got.size() < due.size()) {
            // Not every car or plug understands several questions at once. From here on they are asked one by one.
            bundle = false;
            for (Pid p : due) if (!got.containsKey(p)) readings.get(p).asked = Long.MIN_VALUE / 2;
            if (got.isEmpty()) return true;
        }
        silent = got.isEmpty() ? silent + 1 : 0;
        for (Map.Entry<Pid, Double> e : got.entrySet()) put(e.getKey(), e.getValue());
        // The plug can measure the battery itself, less exactly.
        if (!gives.contains(Pid.VOLTS) && now - voltsAt > 5000) { voltsAt = now; plugVolts = volts(); }
        return silent < 4;
    }
    /** The most overdue first, so that slow ones get their turn as well. */
    private List<Pid> due() {
        long now = clock.getAsLong();
        List<Pid> out = new ArrayList<>();
        for (Pid p : gives) if (now - readings.get(p).asked >= p.every) out.add(p);
        out.sort((a, b) -> Double.compare(late(b, now), late(a, now)));
        return out.subList(0, Math.min(out.size(), bundle ? TOGETHER : 1));
    }

    private double late(Pid p, long now) { return (double) (now - readings.get(p).asked) / p.every; }

    private void put(Pid p, double v) {
        long now = clock.getAsLong();
        synchronized (readings) {
            Reading r = readings.get(p);
            r.now = v;
            r.at = now;
            r.low = Math.min(r.low, v);
            r.high = Math.max(r.high, v);
            r.minute.addLast(new double[] {now, v});
            while (now - r.minute.peekFirst()[0] > HISTORY_MS) r.minute.removeFirst();
        }
    }

    // ---- What the screens show ----
    /** The value now, or NaN if the car doesn't give it or hasn't lately. An old number is never passed off as a new one. */
    public double now(Pid p) {
        synchronized (readings) {
            Reading r = readings.get(p);
            return r == null || clock.getAsLong() - r.at > p.every * 3L + 4000 ? Double.NaN : r.now;
        }
    }

    public double low(Pid p) { Reading r = readings.get(p); return r == null || r.low > r.high ? Double.NaN : r.low; }
    public double high(Pid p) { Reading r = readings.get(p); return r == null || r.low > r.high ? Double.NaN : r.high; }

    /** Pairs of milliseconds ago and value, oldest first, for the graph. */
    public List<double[]> lastMinute(Pid p) {
        List<double[]> out = new ArrayList<>();
        synchronized (readings) {
            Reading r = readings.get(p);
            long now = clock.getAsLong();
            if (r != null) for (double[] d : r.minute) if (now - d[0] <= HISTORY_MS) out.add(new double[] {now - d[0], d[1]});
        }
        return out;
    }

    public double battery() { double v = now(Pid.VOLTS); return Double.isNaN(v) ? plugVolts : v; }

    private double volts() throws IOException {
        try { for (String l : plug.ask("ATRV", 2000)) if (l.matches("\\d{1,2}\\.\\d+V?")) return Double.parseDouble(l.replace("V", "")); } catch (Plug.Silent e) { /* Not every copy can. */ }
        return Double.NaN;
    }

    /** Litres an hour: the car's own figure if there is one, else from the air it breathes. NaN if neither is known. */
    public double litresPerHour() {
        double own = now(Pid.FUEL_RATE);
        if (!Double.isNaN(own)) return own;
        double rpm = now(Pid.RPM), air = now(Pid.AIR_FLOW);
        if (rpm == 0) return 0;
        // No air flow meter: from the pressure and warmth of the air in the intake. A petrol engine fills to about 80%.
        if (Double.isNaN(air)) air = rpm / 120 * engineLitres * .8 * now(Pid.INTAKE_PRESSURE) * 28.97 / (8.314 * (now(Pid.INTAKE_TEMP) + 273.15));
        double lambda = now(Pid.LAMBDA);
        return air * 3600 / AIR_PER_FUEL / GRAMS_PER_LITRE / (lambda > .5 && lambda < 1.5 ? lambda : 1);
    }

    /** Kilometres per litre at this moment. NaN while standing. */
    public double kmPerLitre() {
        double v = now(Pid.SPEED), l = litresPerHour();
        return v >= 5 && l > .05 ? v / l : Double.NaN;
    }

    // ---- Check-up ----
    public Health check() throws IOException {
        long status = Answer.bits(plug.ask("0101", 4000), 1);
        List<String> now = Answer.codes(plug.ask("03", 6000), 0x43, can), waiting = new ArrayList<>();
        try { waiting = Answer.codes(plug.ask("07", 6000), 0x47, can); } catch (Plug.Silent e) { /* Older cars don't know this one. */ }
        waiting.removeAll(now);
        return new Health(status, now, waiting, now(Pid.COOLANT), battery(), now(Pid.RPM), now(Pid.TRIM_LONG));
    }
}
