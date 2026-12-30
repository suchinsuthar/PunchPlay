package app.punchplay.obd;

import java.util.HashMap;
import java.util.Map;

/** Plain words for fault codes a small petrol car is likely to show. More can be added to the list at any time. */
final class Codes {
    private static final Map<String, String[]> KNOWN = new HashMap<>();
    private static void add(String code, String what, String do_) { KNOWN.put(code, new String[] {what, do_}); }
    static {
        String soon = "You can drive. Get it checked soon", gentle = "Drive gently and get it checked this week";
        add("P0101", "Air flow reading is off", soon); add("P0106", "Intake pressure reading is off", soon); add("P0113", "Intake air sensor", soon);
        add("P0117", "Engine temperature sensor", "Watch for heat and get it checked"); add("P0118", "Engine temperature sensor", "Watch for heat and get it checked");
        add("P0122", "Throttle sensor", gentle); add("P0128", "Engine warms up too slowly", soon); add("P0131", "Front oxygen sensor", soon); add("P0135", "Oxygen sensor heater", soon);
        add("P0171", "Too little petrol for the air", "Often an air leak or a dirty sensor. You can drive, but get it checked soon"); add("P0172", "Too much petrol for the air", "Uses more petrol. Get it checked soon");
        add("P0300", "Engine misses, several cylinders", "If the engine light blinks, stop"); add("P0301", "Cylinder 1 misses", "If the engine light blinks, stop"); add("P0302", "Cylinder 2 misses", "If the engine light blinks, stop"); add("P0303", "Cylinder 3 misses", "If the engine light blinks, stop");
        add("P0325", "Knock sensor", soon); add("P0335", "Crankshaft sensor", "The engine may stop by itself. Get it checked now"); add("P0340", "Camshaft sensor", gentle);
        add("P0420", "Catalyst works poorly", "You can drive, but the PUC test may fail"); add("P0442", "Small leak of petrol vapour", "Check that the petrol cap is tight"); add("P0455", "Big leak of petrol vapour", "Check that the petrol cap is tight");
        add("P0500", "Speed sensor", soon); add("P0505", "Idle speed control", soon); add("P0562", "Battery voltage too low", "The car may not start again. Get it checked now");
    }
    private Codes() {}

    static String[] words(String code) {
        String[] k = KNOWN.get(code);
        if (k != null) return k;
        String where = code.charAt(0) == 'P' ? "Engine or gearbox" : code.charAt(0) == 'C' ? "Brakes or steering" : code.charAt(0) == 'B' ? "Body, such as airbags" : "Wiring between computers";
        return new String[] {where, code.charAt(1) == '1' ? "A code of Tata's own. A workshop can look it up" : "Show this code to a workshop"};
    }
}
