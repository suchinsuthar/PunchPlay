package app.punchplay.obd;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;

/** An ELM327 plug in a small petrol car, with the habits of cheap copies. */
public class PretendPlug {
    public final Map<Integer, String> car = new TreeMap<>();
    public final Map<String, String> fixed = new HashMap<>();
    final ArrayDeque<String> asked = new ArrayDeque<>();
    public boolean ignition = true, bundles = true, echo = true, zeros, unplugged, oldCar;
    /** Answers to leave out, once each. */
    int mute;
    private final ArrayDeque<Integer> wire = new ArrayDeque<>();

    public PretendPlug() {
        car.put(0x04, "38"); car.put(0x05, "80"); car.put(0x06, "82"); car.put(0x07, "92"); car.put(0x0B, "22"); car.put(0x0C, "0CD0"); car.put(0x0D, "00");
        car.put(0x0F, "47"); car.put(0x11, "24"); car.put(0x1F, "0258"); car.put(0x42, "3714"); car.put(0x44, "8000");
        fixed.put("0101", "4101" + "81076500"); fixed.put("03", "4301" + "0171"); fixed.put("07", "4700");
    }

    public final InputStream in = new InputStream() {
        @Override public int available() { return wire.size(); }
        @Override public int read() { return wire.isEmpty() ? -1 : wire.poll(); }
    };
    public final OutputStream out = new OutputStream() {
        private final ByteArrayOutputStream line = new ByteArrayOutputStream();
        @Override public void write(int b) throws IOException {
            if (unplugged) throw new IOException("Broken pipe");
            if (b != '\r') { line.write(b); return; }
            String q = line.toString();
            line.reset();
            if (q.isEmpty()) { send("STOPPED\r\r>"); return; }
            asked.add(q);
            if (mute > 0) { mute--; return; }
            send((echo ? q + "\r" : "") + answer(q) + "\r\r>");
        }
    };

    private void send(String s) { for (char c : s.toCharArray()) { if (zeros) wire.add(0); wire.add((int) c); } }

    private String answer(String q) {
        if (q.equals("ATZ")) return "\r\rELM327 v1.5";
        if (q.equals("ATE0")) { echo = false; return "OK"; }
        if (q.equals("ATRV")) return "12.4V";
        if (q.equals("ATDPN")) return oldCar ? "A5" : "A6";
        if (q.startsWith("AT")) return q.equals("ATAT1") && zeros ? "?" : "OK";
        if (!ignition) return "SEARCHING...\rUNABLE TO CONNECT";
        if (fixed.containsKey(q)) return fixed.get(q);
        if (q.length() == 4 && Integer.parseInt(q.substring(2), 16) % 0x20 == 0) {
            int from = Integer.parseInt(q.substring(2), 16);
            long bits = 0;
            for (int p : car.keySet()) if (p > from && p <= from + 32) bits |= 1L << 32 - (p - from);
            for (int p : car.keySet()) if (p > from + 32) bits |= 1;
            return (from == 0 ? "SEARCHING...\r" : "") + (bits == 0 ? "NO DATA" : String.format("41 %02X %02X %02X %02X %02X", from, bits >> 24 & 255, bits >> 16 & 255, bits >> 8 & 255, bits & 255));
        }
        if (q.length() > 4 && !bundles) return "?";
        StringBuilder a = new StringBuilder("41");
        for (int i = 2; i < q.length(); i += 2) { String v = car.get(Integer.parseInt(q.substring(i, i + 2), 16)); if (v != null) a.append(q, i, i + 2).append(v); }
        if (a.length() == 2) return "NO DATA";
        if (a.length() <= 14) return a.toString();
        // Long answers of CAN cars: the length, then six bytes and after that seven at a time, the last one filled up.
        StringBuilder s = new StringBuilder(String.format("%03X\r0: ", a.length() / 2)).append(a, 0, 12);
        for (int at = 12, n = 1; at < a.length(); at += 14, n++) s.append(String.format("\r%X: ", n % 16)).append((a + "AAAAAAAAAAAAAA").substring(at, at + 14));
        return s.toString();
    }
}
