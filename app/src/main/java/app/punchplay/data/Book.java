package app.punchplay.data;

import app.punchplay.fuel.Mileage;
import app.punchplay.fuel.Refuel;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Everything PunchPlay remembers: refuels, trips, papers and settings. Kept as plain lines of text, one fact on each, so a
 * backup can be read with any text program and a line this version doesn't know is kept and not lost.
 */
public final class Book {
    /** A Tata Punch petrol: its tank, and about what is left when the fuel light comes on. */
    public static final double TANK = 37, RESERVE = 5;
    /** Used until the first full tanks show the real figure. Below the 18.8 to 20.09 of the official test, as real roads are. */
    public static final double FIRST_GUESS = 15;
    private static final String HEAD = "PUNCHPLAY 1";
    private static final int TRIPS = 3000;

    public static final class Trip {
        public final LocalDateTime start;
        public double km, minutes;
        /** Measured through the OBD plug, else NaN. */
        public double litres;
        public Trip(LocalDateTime start, double km, double minutes, double litres) { this.start = start; this.km = km; this.minutes = minutes; this.litres = litres; }
    }

    public final List<Refuel> refuels = new ArrayList<>();
    /** Newest last. */
    public final List<Trip> trips = new ArrayList<>();
    /** Km and minutes on each day. */
    public final TreeMap<LocalDate, double[]> days = new TreeMap<>();
    public final TreeMap<LocalDateTime, String> checkups = new TreeMap<>();
    private final TreeMap<String, String> settings = new TreeMap<>();
    private final List<String> unknown = new ArrayList<>();
    /** What the car's meter shows, kept up with the distance driven. NaN until it is typed in. */
    public double odometer = Double.NaN;
    /** Since the last refuel: litres measured through the plug, and km driven without it. The same since the last full tank. */
    public double measured, blind, measuredFull, blindFull;
    /** Litres measured and really filled between two full tanks. */
    public final List<double[]> pairs = new ArrayList<>();

    // ---- Settings ----
    public String get(String key, String otherwise) { String v = settings.get(key); return v == null ? otherwise : v; }
    public boolean is(String key, boolean otherwise) { return get(key, otherwise ? "1" : "0").equals("1"); }
    public int number(String key, int otherwise) { try { return Integer.parseInt(get(key, "")); } catch (NumberFormatException e) { return otherwise; } }
    public LocalDate date(String key) { try { return LocalDate.parse(get(key, "")); } catch (RuntimeException e) { return null; } }
    public void set(String key, String value) { if (value == null || value.isEmpty()) settings.remove(key); else settings.put(key, value.replaceAll("[\t\r\n]", " ")); }
    public void set(String key, boolean on) { set(key, on ? "1" : "0"); }

    // ---- Driving ----
    /** litres: measured through the plug for this stretch, or NaN. */
    public void drove(LocalDate day, double km, double minutes, double litres) {
        if (!Double.isNaN(odometer)) odometer += km;
        if (Double.isNaN(litres)) { blind += km; blindFull += km; } else { measured += litres; measuredFull += litres; }
        double[] d = days.computeIfAbsent(day, k -> new double[2]);
        d[0] += km;
        d[1] += minutes;
    }

    public void add(Trip t) { trips.add(t); while (trips.size() > TRIPS) trips.remove(0); }

    // ---- Petrol ----
    /** Km per litre, a first guess until it is known. */
    public double average() { double a = Mileage.average(refuels); return Double.isNaN(a) ? FIRST_GUESS : a; }

    /** Litres in the tank, or NaN before the first refuel. */
    public double left() {
        if (refuels.isEmpty()) return Double.NaN;
        double used = measured > 0 ? measured * Mileage.correction(pairs) + blind / average() : Math.max(0, odometer - lastRefuel().odometer) / average();
        return Mileage.left(refuels, TANK, RESERVE, odometer, used);
    }

    public void refuel(Refuel r) {
        Refuel full = null;
        double since = r.litres;
        boolean whole = !r.missedBefore;
        for (int i = refuels.size() - 1; i >= 0 && full == null; i--) { if (refuels.get(i).full) full = refuels.get(i); else since += refuels.get(i).litres; whole &= full != null || !refuels.get(i).missedBefore; }
        if (r.full) {
            // Only if the plug was there for nearly the whole way.
            if (full != null && whole && measuredFull > 0 && blindFull < .05 * (r.odometer - full.odometer)) pairs.add(new double[] {measuredFull, since});
            measuredFull = blindFull = 0;
        }
        measured = blind = 0;
        refuels.add(r);
        odometer = r.odometer;
    }

    /** Puts another in the place of one that was typed wrong. now null takes it out. */
    public void correct(Refuel was, Refuel now) {
        int i = refuels.indexOf(was);
        if (i < 0) return;
        refuels.remove(i);
        if (now != null) refuels.add(i, now);
        if (now != null && i == refuels.size() - 1) odometer = Double.isNaN(odometer) ? now.odometer : Math.max(now.odometer, odometer + now.odometer - was.odometer);
    }

    public Refuel lastRefuel() { return refuels.isEmpty() ? null : refuels.get(refuels.size() - 1); }

    // ---- To and from text ----
    public String save() {
        StringBuilder s = new StringBuilder(HEAD).append('\n');
        for (Map.Entry<String, String> e : settings.entrySet()) row(s, "set", e.getKey(), e.getValue());
        row(s, "meter", odometer, measured, blind, measuredFull, blindFull);
        for (double[] p : pairs) row(s, "pair", p[0], p[1]);
        for (Refuel r : refuels) row(s, "refuel", r.when, r.odometer, r.litres, r.paid, r.full ? 1 : 0, r.light ? 1 : 0, r.missedBefore ? 1 : 0);
        for (Map.Entry<LocalDate, double[]> d : days.entrySet()) row(s, "day", d.getKey(), d.getValue()[0], d.getValue()[1]);
        for (Trip t : trips) row(s, "trip", t.start, t.km, t.minutes, t.litres);
        for (Map.Entry<LocalDateTime, String> e : checkups.entrySet()) row(s, "check", e.getKey(), e.getValue());
        for (String u : unknown) s.append(u).append('\n');
        return s.toString();
    }

    private static void row(StringBuilder s, Object... parts) {
        for (int i = 0; i < parts.length; i++) s.append(i == 0 ? "" : "\t").append(parts[i] instanceof Double ? num((Double) parts[i]) : parts[i]);
        s.append('\n');
    }
    private static String num(double d) { return Double.isNaN(d) ? "-" : String.valueOf(Math.round(d * 1000) / 1000.0); }
    private static double num(String s) { return s.equals("-") ? Double.NaN : Double.parseDouble(s); }

    /** Null if it isn't ours. One bad line never costs the others. */
    public static Book load(String text) {
        if (text == null || !text.startsWith(HEAD + "\n")) return null;
        Book b = new Book();
        for (String l : text.substring(HEAD.length() + 1).split("\n")) {
            if (l.isEmpty()) continue;
            String[] p = l.split("\t", -1);
            try {
                switch (p[0]) {
                    case "set": b.settings.put(p[1], p[2]); break;
                    case "meter": b.odometer = num(p[1]); b.measured = num(p[2]); b.blind = num(p[3]); b.measuredFull = num(p[4]); b.blindFull = num(p[5]); break;
                    case "pair": b.pairs.add(new double[] {num(p[1]), num(p[2])}); break;
                    case "refuel": b.refuels.add(new Refuel(LocalDateTime.parse(p[1]), num(p[2]), num(p[3]), num(p[4]), p[5].equals("1"), p[6].equals("1"), p[7].equals("1"))); break;
                    case "day": b.days.put(LocalDate.parse(p[1]), new double[] {num(p[2]), num(p[3])}); break;
                    case "trip": b.trips.add(new Trip(LocalDateTime.parse(p[1]), num(p[2]), num(p[3]), num(p[4]))); break;
                    case "check": b.checkups.put(LocalDateTime.parse(p[1]), p[2]); break;
                    default: b.unknown.add(l);
                }
            } catch (RuntimeException e) { b.unknown.add(l); }
        }
        return b;
    }

    // ---- For a spreadsheet ----
    public String refuelsTable() {
        StringBuilder s = new StringBuilder("Date,Time,Odometer km,Litres,Paid,Price per litre,Tank full,Fuel light\r\n");
        for (Refuel r : refuels) s.append(String.format(java.util.Locale.ROOT, "%s,%s,%.0f,%.2f,%.2f,%.2f,%s,%s\r\n", r.when.toLocalDate(), r.when.toLocalTime().withSecond(0).withNano(0), r.odometer, r.litres, r.paid, r.price(), r.full ? "yes" : "no", r.light ? "yes" : "no"));
        return s.toString();
    }
    public String tripsTable() {
        StringBuilder s = new StringBuilder("Date,Time,Km,Minutes,Litres measured\r\n");
        for (Trip t : trips) s.append(String.format(java.util.Locale.ROOT, "%s,%s,%.1f,%.0f,%s\r\n", t.start.toLocalDate(), t.start.toLocalTime().withSecond(0).withNano(0), t.km, t.minutes, Double.isNaN(t.litres) ? "" : String.format(java.util.Locale.ROOT, "%.2f", t.litres)));
        return s.toString();
    }
}
