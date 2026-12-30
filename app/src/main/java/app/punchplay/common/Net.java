package app.punchplay.common;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** The internet, for small texts. */
public final class Net {
    private Net() {}
    @SuppressWarnings("deprecation")
    public static boolean on(Context c) { NetworkInfo n = c.getSystemService(ConnectivityManager.class).getActiveNetworkInfo(); return n != null && n.isConnected(); }

    /** Not for the main thread. */
    public static String get(String url, int most) throws IOException {
        HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
        h.setConnectTimeout(12000);
        h.setReadTimeout(12000);
        h.setRequestProperty("User-Agent", "PunchPlay"); // Else Android sends the stereo's model.
        try (InputStream in = h.getInputStream()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] b = new byte[8192];
            for (int n; (n = in.read(b)) > 0; ) { out.write(b, 0, n); if (out.size() > most) throw new IOException("Too long"); }
            return out.toString("UTF-8");
        } finally { h.disconnect(); }
    }
}
