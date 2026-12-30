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
    /** Refuels that were deleted, and when: else the other side would bring them back. */
    private final TreeMap<String, Long> gone = new TreeMap<>();
    /** When each paper was last changed. */
    private final TreeMap<String, Long> stamps = new TreeMap<>();
    public static final String[] PAPERS = {"puc", "insurance", "service", "tyre"};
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

    /** A date or km under Papers. It goes to the phone and back, so the time of the change is kept. */
    public void paper(String key, String value) { set(key, value); stamps.put(key, Math.max(stamps.getOrDefault(key, 0L) + 1, Refuel.clock.getAsLong())); }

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
        if (now != null) refuels.add(i, now); else gone.put(was.id, Math.max(was.changed + 1, Refuel.clock.getAsLong()));
        if (now != null && i == refuels.size() - 1) odometer = Double.isNaN(odometer) ? now.odometer : Math.max(now.odometer, odometer + now.odometer - was.odometer);
    }

    // ---- The phone and the stereo ----
    /**
     * Takes in what the other side has. Of two versions of one refuel or paper the newer one counts, trips and days come
     * together, and nothing is lost by syncing twice. Returns how many refuels and papers are new here. Only the stereo
     * follows the odometer, so it is the stereo that works out a new one. going: the trip under way, or null.
     */
    public int merge(Book other, Trip going) {
        int news = 0;
        Refuel before = lastRefuel();
        for (Map.Entry<String, Long> g : other.gone.entrySet()) {
            if (gone.containsKey(g.getKey())) continue;
            boolean newer = false;
            for (int i = refuels.size() - 1; i >= 0; i--) if (refuels.get(i).id.equals(g.getKey())) { if (refuels.get(i).changed > g.getValue()) newer = true; else { refuels.remove(i); news++; } }
            if (!newer) gone.put(g.getKey(), g.getValue());
        }
        for (Refuel r : other.refuels) {
            Long g = gone.get(r.id);
            if (g != null) { if (g >= r.changed) continue; gone.remove(r.id); }
            int at = -1;
            for (int i = 0; i < refuels.size(); i++) if (refuels.get(i).id.equals(r.id)) at = i;
            if (at >= 0 && refuels.get(at).changed >= r.changed) continue;
            if (at >= 0) refuels.set(at, r); else refuels.add(r);
            news++;
        }
        refuels.sort(java.util.Comparator.<Refuel, LocalDateTime>comparing(r -> r.when).thenComparingDouble(r -> r.odometer));
        for (String k : PAPERS) {
            long mine = stamps.getOrDefault(k, 0L), theirs = other.stamps.getOrDefault(k, 0L);
            if (theirs < mine || theirs == mine && !get(k, "").isEmpty() || get(k, "").equals(other.get(k, ""))) continue;
            set(k, other.get(k, ""));
            stamps.put(k, theirs);
            news++;
        }
        java.util.Set<LocalDateTime> have = new java.util.HashSet<>();
        for (Trip t : trips) have.add(t.start);
        for (Trip t : other.trips) if (have.add(t.start)) trips.add(t);
        trips.sort(java.util.Comparator.comparing(t -> t.start));
        while (trips.size() > TRIPS) trips.remove(0);
        for (Map.Entry<LocalDate, double[]> d : other.days.entrySet()) { double[] m = days.get(d.getKey()); if (m == null || m[0] < d.getValue()[0]) days.put(d.getKey(), d.getValue().clone()); }
        for (Map.Entry<LocalDateTime, String> c : other.checkups.entrySet()) checkups.putIfAbsent(c.getKey(), c.getValue());
        Refuel last = lastRefuel();
        if (last != null && (before == null || last != before)) late(last, going);
        return news;
    }

    /** A newest refuel that came in from the phone, maybe hours after it was made: the meter then showed what was typed. */
    private void late(Refuel r, Trip going) {
        double since = going != null && going.start.isAfter(r.when) ? going.km : 0;
        for (Trip t : trips) if (t.start.isAfter(r.when)) since += t.km;
        odometer = r.odometer + since;
        measured = blind = 0; // From here the gauge goes by the odometer until the next refuel.
        if (r.full) { measuredFull = 0; blindFull = Math.max(1, since) * 1000; } // This tank can't teach how far off the plug is.
    }

    /** The phone takes over everything from the stereo and keeps only what it was told itself. */
    public static Book from(Book stereo, Book phone) {
        Book b = load(stereo.share());
        b.merge(phone, null);
        for (Map.Entry<String, String> e : phone.settings.entrySet()) if (!paper(e.getKey())) b.settings.put(e.getKey(), e.getValue());
        b.unknown.addAll(phone.unknown);
        b.odometer = Math.max(Double.isNaN(stereo.odometer) ? 0 : stereo.odometer, b.lastRefuel() == null ? 0 : b.lastRefuel().odometer);
        if (b.odometer == 0) b.odometer = Double.NaN;
        b.measured = stereo.measured; b.blind = stereo.blind; b.measuredFull = stereo.measuredFull; b.blindFull = stereo.blindFull;
        return b;
    }

    public Refuel lastRefuel() { return refuels.isEmpty() ? null : refuels.get(refuels.size() - 1); }

    // ---- To and from text ----
    public String save() { return text(true); }
    /** What the phone and the stereo tell each other: everything but the settings, such as the PIN. */
    public String share() { return text(false); }
    private static boolean paper(String key) { return java.util.Arrays.asList(PAPERS).contains(key); }
    private String text(boolean all) {
        StringBuilder s = new StringBuilder(HEAD).append('\n');
        for (Map.Entry<String, String> e : settings.entrySet()) if (all || paper(e.getKey())) row(s, "set", e.getKey(), e.getValue());
        row(s, "meter", odometer, measured, blind, measuredFull, blindFull);
        for (double[] p : pairs) row(s, "pair", p[0], p[1]);
        for (Refuel r : refuels) row(s, "refuel", r.when, r.odometer, r.litres, r.paid, r.full ? 1 : 0, r.light ? 1 : 0, r.missedBefore ? 1 : 0, r.id, r.changed);
        for (Map.Entry<String, Long> g : gone.entrySet()) row(s, "gone", g.getKey(), g.getValue());
        for (Map.Entry<String, Long> g : stamps.entrySet()) row(s, "stamp", g.getKey(), g.getValue());
        for (Map.Entry<LocalDate, double[]> d : days.entrySet()) row(s, "day", d.getKey(), d.getValue()[0], d.getValue()[1]);
        for (Trip t : trips) row(s, "trip", t.start, t.km, t.minutes, t.litres);
        for (Map.Entry<LocalDateTime, String> e : checkups.entrySet()) row(s, "check", e.getKey(), e.getValue());
        if (all) for (String u : unknown) s.append(u).append('\n');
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
                    case "refuel": if (p.length < 10) { b.refuels.add(new Refuel(LocalDateTime.parse(p[1]), num(p[2]), num(p[3]), num(p[4]), p[5].equals("1"), p[6].equals("1"), p[7].equals("1"))); break; }
                        b.refuels.add(new Refuel(LocalDateTime.parse(p[1]), num(p[2]), num(p[3]), num(p[4]), p[5].equals("1"), p[6].equals("1"), p[7].equals("1"), p[8], Long.parseLong(p[9]))); break;
                    case "gone": b.gone.put(p[1], Long.parseLong(p[2])); break;
                    case "stamp": b.stamps.put(p[1], Long.parseLong(p[2])); break;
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
