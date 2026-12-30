package app.punchplay.obd;

import java.util.HashMap;
import java.util.Map;
import java.util.function.ToDoubleFunction;

/** Live values of the public OBD-II standard (SAE J1979, service 01), with their formulas. A car only gives some of them. */
public enum Pid {
    LOAD(0x04, 1, "Engine load", "%", 1000, b -> b[0] * 100 / 255.0),
    COOLANT(0x05, 1, "Engine temperature", "°C", 3000, b -> b[0] - 40),
    TRIM_SHORT(0x06, 1, "Petrol trim, now", "%", 2000, b -> (b[0] - 128) * 100 / 128.0),
    TRIM_LONG(0x07, 1, "Petrol trim, learned", "%", 10000, b -> (b[0] - 128) * 100 / 128.0),
    FUEL_PRESSURE(0x0A, 1, "Petrol pressure", "kPa", 5000, b -> b[0] * 3),
    INTAKE_PRESSURE(0x0B, 1, "Intake pressure", "kPa", 1000, b -> b[0]),
    RPM(0x0C, 2, "Engine speed", "rpm", 300, b -> two(b) / 4.0),
    SPEED(0x0D, 1, "Speed", "km/h", 500, b -> b[0]),
    TIMING(0x0E, 1, "Ignition timing", "°", 2000, b -> b[0] / 2.0 - 64),
    INTAKE_TEMP(0x0F, 1, "Intake air", "°C", 5000, b -> b[0] - 40),
    AIR_FLOW(0x10, 2, "Air flow", "g/s", 1000, b -> two(b) / 100.0),
    THROTTLE(0x11, 1, "Throttle", "%", 500, b -> b[0] * 100 / 255.0),
    RUN_TIME(0x1F, 2, "Time since start", "s", 10000, Pid::two),
    KM_WITH_LIGHT(0x21, 2, "Driven with engine light on", "km", 60000, Pid::two),
    FUEL_LEVEL(0x2F, 1, "Petrol in tank", "%", 10000, b -> b[0] * 100 / 255.0),
    KM_SINCE_CLEAR(0x31, 2, "Driven since codes were cleared", "km", 60000, Pid::two),
    OUTSIDE_PRESSURE(0x33, 1, "Air pressure", "kPa", 60000, b -> b[0]),
    CATALYST(0x3C, 2, "Catalyst", "°C", 5000, b -> two(b) / 10.0 - 40),
    VOLTS(0x42, 2, "Battery", "V", 2000, b -> two(b) / 1000.0),
    LAMBDA(0x44, 2, "Air to petrol, wanted", "", 2000, b -> two(b) / 32768.0),
    OUTSIDE_TEMP(0x46, 1, "Outside air", "°C", 30000, b -> b[0] - 40),
    PEDAL(0x49, 1, "Accelerator", "%", 1000, b -> b[0] * 100 / 255.0),
    ETHANOL(0x52, 1, "Ethanol in petrol", "%", 60000, b -> b[0] * 100 / 255.0),
    OIL_TEMP(0x5C, 1, "Engine oil", "°C", 5000, b -> b[0] - 40),
    FUEL_RATE(0x5E, 2, "Petrol use", "L/h", 1000, b -> two(b) / 20.0);

    public final int code, bytes;
    public final String label, unit;
    /** How often it is worth asking for, in milliseconds. */
    public final int every;
    private final ToDoubleFunction<int[]> formula;

    Pid(int code, int bytes, String label, String unit, int every, ToDoubleFunction<int[]> formula) {
        this.code = code; this.bytes = bytes; this.label = label; this.unit = unit; this.every = every; this.formula = formula;
    }

    private static int two(int[] b) { return b[0] << 8 | b[1]; }

    public double value(int[] data) { return formula.applyAsDouble(data); }

    private static final Map<Integer, Pid> BY_CODE = new HashMap<>();
    static { for (Pid p : values()) BY_CODE.put(p.code, p); }
    /** Null for one this app doesn't know. */
    public static Pid of(int code) { return BY_CODE.get(code); }
}
