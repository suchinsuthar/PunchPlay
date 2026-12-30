package app.punchplay.obd;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** One question, one answer with an ELM327 plug. Works on any pair of streams: Bluetooth, Wi-Fi, or the pretend plug in the tests. */
public final class Plug {
    /** The plug stayed silent. The connection itself may still be fine. */
    public static final class Silent extends IOException { private static final long serialVersionUID = 1; Silent(String what) { super("No answer to " + what); } }

    private static final int LONGEST = 8192;
    private final InputStream in;
    private final OutputStream out;

    public Plug(InputStream in, OutputStream out) { this.in = in; this.out = out; }

    /** The answer's lines in capitals and without spaces. The echo, "SEARCHING..." and empty lines are left out. */
    public List<String> ask(String what, int waitMs) throws IOException {
        while (in.available() > 0) if (in.read() < 0) throw new IOException("Disconnected"); // Left over from before.
        write(what);
        String raw = untilPrompt(waitMs);
        if (raw == null) {
            // A late answer would be taken for the next one. Any key makes the plug stop and show its prompt again.
            write("");
            untilPrompt(1000);
            throw new Silent(what);
        }
        List<String> lines = new ArrayList<>();
        for (String l : raw.toUpperCase(Locale.ROOT).split("[\r\n]+")) {
            l = l.replace(" ", "").replaceAll("^SEARCHING\\.*", "").replaceAll("^BUSINIT:?\\.*(OK)?", "");
            if (!l.isEmpty() && !l.equals(what.toUpperCase(Locale.ROOT).replace(" ", ""))) lines.add(l);
        }
        return lines;
    }

    private void write(String s) throws IOException {
        out.write((s + "\r").getBytes(StandardCharsets.US_ASCII));
        out.flush();
    }

    /** Null when the time is up. A Bluetooth stream can't be given a time limit, so this only reads what is already there. */
    private String untilPrompt(int waitMs) throws IOException {
        StringBuilder s = new StringBuilder();
        long end = System.nanoTime() + waitMs * 1_000_000L;
        do {
            while (in.available() > 0) {
                int c = in.read();
                if (c < 0) throw new IOException("Disconnected");
                if (c == '>') return s.toString();
                if (c >= ' ' || c == '\r' || c == '\n') s.append((char) c); // Cheap plugs mix zeros in.
                if (s.length() > LONGEST) throw new IOException("Not an OBD plug");
            }
            try { Thread.sleep(5); } catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new IOException("Stopped"); }
        } while (System.nanoTime() < end);
        return null;
    }
}
