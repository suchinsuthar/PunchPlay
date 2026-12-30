package app.punchplay.obd;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Turns the plug's lines into bytes. Long answers of newer cars (CAN) come in numbered pieces with their length first. */
final class Answer {
    private Answer() {}

    /** Whole messages that start with this service's reply number, e.g. 41 for 01. */
    static List<int[]> messages(List<String> lines, int reply) {
        List<int[]> out = new ArrayList<>();
        StringBuilder pieces = new StringBuilder();
        int length = 0, long_ = 0;
        for (String l : lines) {
            if (l.matches("[0-9A-F]{3}")) { length = Integer.parseInt(l, 16); long_++; }
            else if (l.matches("[0-9A-F]:([0-9A-F]{2})+")) pieces.append(l.substring(2));
            else if (l.matches("([0-9A-F]{2})+")) add(out, bytes(l), reply);
        }
        // Two computers sending long answers at once can't be told apart, so neither is believed.
        if (long_ == 1 && pieces.length() >= length * 2) add(out, bytes(pieces.substring(0, length * 2)), reply);
        return out;
    }

    private static void add(List<int[]> out, int[] m, int reply) { if (m.length > 0 && m[0] == reply) out.add(m); }

    private static int[] bytes(String hex) {
        int[] b = new int[hex.length() / 2];
        for (int i = 0; i < b.length; i++) b[i] = Integer.parseInt(hex.substring(2 * i, 2 * i + 2), 16);
        return b;
    }

    /** Values from an answer to one or several questions at once. The engine's computer answers first, so the first one counts. */
    static Map<Pid, Double> values(List<String> lines, Collection<Pid> asked) {
        Map<Pid, Double> out = new EnumMap<>(Pid.class);
        for (int[] m : messages(lines, 0x41)) {
            for (int at = 1; at < m.length; ) {
                Pid p = Pid.of(m[at]);
                if (p == null || !asked.contains(p) || at + 1 + p.bytes > m.length) break;
                int[] data = new int[p.bytes];
                System.arraycopy(m, at + 1, data, 0, p.bytes);
                out.putIfAbsent(p, p.value(data));
                at += 1 + p.bytes;
            }
        }
        return out;
    }

    /** The four bytes of a list or status, put together from every computer that answers. Zero when none does. */
    static long bits(List<String> lines, int code) {
        long all = 0;
        for (int[] m : messages(lines, 0x41)) if (m.length >= 6 && m[1] == code) all |= (long) m[2] << 24 | m[3] << 16 | m[4] << 8 | m[5];
        return all;
    }

    /** Fault codes. Newer cars put their number first. Older ones send three at a time, filled up with zeros. */
    static List<String> codes(List<String> lines, int reply, boolean can) {
        List<String> out = new ArrayList<>();
        for (int[] m : messages(lines, reply)) {
            int from = can ? 2 : 1, end = can && m.length > 1 ? Math.min(m.length, 2 + m[1] * 2) : m.length;
            for (int i = from; i + 1 < end; i += 2) {
                int c = m[i] << 8 | m[i + 1];
                if (c == 0) continue;
                String s = "PCBU".charAt(c >> 14) + String.format("%04X", c & 0x3FFF);
                if (!out.contains(s)) out.add(s);
            }
        }
        return out;
    }
}
