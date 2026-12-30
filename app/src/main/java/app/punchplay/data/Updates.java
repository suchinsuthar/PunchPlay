package app.punchplay.data;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigInteger;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;

/**
 * The list of our own apps. It is a small text file in the newest release of the GitHub project, one app on each line:
 * package, name, version number, version, oldest Android it runs on, address, size in bytes, SHA-256.
 */
public final class Updates {
    public static final class App {
        public final String id, name, version, url, sha256;
        public final int number, minSdk, size;
        App(String[] p) {
            id = p[0]; name = p[1]; number = Integer.parseInt(p[2]); version = p[3]; minSdk = Integer.parseInt(p[4]); url = p[5]; size = Integer.parseInt(p[6]); sha256 = p[7];
            if (!id.matches("[a-zA-Z][\\w.]+") || !sha256.matches("[0-9a-f]{64}") || size <= 0 || number <= 0) throw new IllegalArgumentException();
        }
    }
    private Updates() {}

    public static String list(String owner) { return "https://github.com/" + owner + "/PunchPlay/releases/latest/download/apps.txt"; }

    /** The phone app has a list of its own, so that the stereo doesn't offer it. */
    public static String phoneList(String owner) { return list(owner).replace("apps.txt", "phone.txt"); }

    /** Leaves out what this stereo can't run, and any file that isn't on the same GitHub account. */
    public static List<App> read(String text, String owner, int sdk) throws IOException {
        if (!text.startsWith("PUNCHPLAY-APPS 1")) throw new IOException("Not a list of apps");
        List<App> out = new ArrayList<>();
        for (String l : text.split("\r?\n")) {
            String[] p = l.split("\t");
            if (p.length < 8) continue;
            try {
                App a = new App(p);
                if (a.minSdk <= sdk && a.url.toLowerCase(Locale.ROOT).startsWith("https://github.com/" + owner.toLowerCase(Locale.ROOT) + "/")) out.add(a);
            } catch (RuntimeException e) { /* A line for a newer PunchPlay. */ }
        }
        return out;
    }

    /** Copies a file and fails unless it is exactly the one expected. From Car Home 1.3.0 (MIT licence, see NOTICE). */
    public static void copyExactly(InputStream in, OutputStream out, int size, String sha256, IntConsumer percent) throws IOException {
        MessageDigest d;
        try { d = MessageDigest.getInstance("SHA-256"); } catch (NoSuchAlgorithmException e) { throw new IOException(e); }
        byte[] b = new byte[65536];
        int all = 0, last = 0;
        for (int n; (n = in.read(b)) > 0; ) {
            all += n;
            if (all > size) break;
            d.update(b, 0, n);
            out.write(b, 0, n);
            int now = (int) (all * 100L / size);
            if (now != last) percent.accept(last = now);
        }
        if (all != size || !String.format(Locale.ROOT, "%064x", new BigInteger(1, d.digest())).equals(sha256)) throw new IOException("Not the expected file");
    }
}
