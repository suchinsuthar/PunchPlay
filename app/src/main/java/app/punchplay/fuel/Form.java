package app.punchplay.fuel;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Typing in a refuel. Any two of litres, price and amount give the third, so it works with whatever the bill shows. */
public final class Form {
    public static final int LITRES = 0, PRICE = 1, PAID = 2, ODOMETER = 3;
    public final String[] text = {"", "", "", ""};
    public int on = PAID;
    public boolean full, light, missed;
    /** The next key starts the field afresh. */
    private boolean fresh = true;
    private final List<Integer> typed = new ArrayList<>();

    public Form(double price, double odometer) {
        if (price > 0) text[PRICE] = plain(price, 2);
        if (odometer > 0) text[ODOMETER] = String.valueOf(Math.round(odometer));
    }

    public Form(Refuel r) {
        text[LITRES] = plain(r.litres, 2); text[PRICE] = plain(r.price(), 2); text[PAID] = plain(r.paid, 2); text[ODOMETER] = String.valueOf(Math.round(r.odometer));
        full = r.full; light = r.light; missed = r.missedBefore;
    }

    public static String plain(double v, int digits) {
        String s = String.format(Locale.ROOT, "%." + digits + "f", v);
        return s.contains(".") ? s.replaceAll("0+$", "").replaceAll("\\.$", "") : s;
    }

    public double num(int f) { try { return Double.parseDouble(text[f]); } catch (NumberFormatException e) { return 0; } }

    public void pick(int f) { on = f; fresh = true; }

    /** A digit, a point, or x to take the last one away. */
    public void press(char k) {
        String old = fresh && k != 'x' ? "" : text[on];
        if (k == 'x') { put(on, old.isEmpty() ? "" : old.substring(0, old.length() - 1)); return; }
        if (k == '.' && (on == ODOMETER || old.contains("."))) return;
        if (old.replace(".", "").length() >= 7 || old.matches(".*\\.\\d\\d")) return;
        put(on, k == '.' && old.isEmpty() ? "0." : old.equals("0") && k != '.' ? String.valueOf(k) : old + k);
    }

    /** Petrol for a round sum. */
    public void amount(int rupees) { typed.clear(); on = PAID; full = false; put(PAID, String.valueOf(rupees)); fresh = true; }

    private void put(int f, String s) {
        text[f] = s;
        fresh = false;
        if (f == ODOMETER) return;
        typed.remove((Integer) f);
        typed.add(0, f);
        // The one typed longest ago, or never, follows from the other two. The price is known best, so it gives way last.
        int free = -1;
        for (int k : new int[] {LITRES, PAID, PRICE}) if (free < 0 && !typed.subList(0, Math.min(2, typed.size())).contains(k)) free = k;
        double l = num(LITRES), p = num(PRICE), a = num(PAID), v = free == LITRES ? (p > 0 ? a / p : 0) : free == PAID ? l * p : l > 0 ? a / l : 0;
        text[free] = v > 0 ? plain(v, 2) : "";
    }

    /** was: the one being corrected, or null for a new one. */
    public Refuel refuel(LocalDateTime when, Refuel was) {
        return was == null ? Refuel.of(when, num(ODOMETER), num(LITRES), num(PAID), full, light, missed) : new Refuel(was.when, num(ODOMETER), num(LITRES), num(PAID), full, light, missed, was.id, Math.max(was.changed + 1, Refuel.clock.getAsLong()));
    }

    /** What is wrong or still missing, or null when it can be saved. before: the odometer at the refuel before this one, or 0. */
    public String[] wrong(double tank, double before) {
        if (num(LITRES) <= 0) return new String[] {"Type the litres or the amount", "Your average shows here"};
        // The filling pipe takes a little more than the tank.
        if (num(LITRES) > tank + 5) return new String[] {"More than the tank holds", "A Punch petrol tank is " + Math.round(tank) + " litres"};
        if (num(PAID) <= 0) return new String[] {"Type the price or the total", "It is used for your costs"};
        if (num(ODOMETER) <= 0) return new String[] {"Type the odometer", "The total km on your meter"};
        if (num(ODOMETER) <= before) return new String[] {"Check the odometer", "It was " + Math.round(before) + " km at the last refuel"};
        return null;
    }
}
