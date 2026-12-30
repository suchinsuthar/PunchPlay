package app.punchplay.stereo;

import android.annotation.SuppressLint;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.os.Build;
import app.punchplay.data.Good;
import app.punchplay.data.Updates;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Arrays;
import java.util.HashSet;
import java.util.function.IntConsumer;

/**
 * Fetches our own apps and hands them to Android, which asks before it installs. A file is only used if its size and sum are
 * the ones in the list, and only if it is signed with the same key as PunchPlay. How it talks to Android's installer comes
 * from Car Home 1.3.0 by Tanmay Pandey (MIT licence, see NOTICE).
 */
final class Updater {
    private Updater() {}

    static int number(Context c, String pkg) { try { return c.getPackageManager().getPackageInfo(pkg, 0).versionCode; } catch (PackageManager.NameNotFoundException e) { return 0; } }
    static String version(Context c, String pkg) { try { return c.getPackageManager().getPackageInfo(pkg, 0).versionName; } catch (PackageManager.NameNotFoundException e) { return null; } }

    /** The newest release of a recommended app, as its maker's project on GitHub lists it. Not for the main thread. */
    static Updates.App newest(Good g) throws IOException {
        try {
            org.json.JSONArray files = new org.json.JSONObject(WeatherFetch.get(g.latest(), 2000000)).getJSONArray("assets");
            for (int i = 0; i < files.length(); i++) {
                org.json.JSONObject f = files.getJSONObject(i);
                if (g.isFile(f.getString("name"))) return g.release(f.getString("browser_download_url"), f.getLong("size"), f.optString("digest"));
            }
        } catch (org.json.JSONException e) { throw new IOException(e); }
        throw new IOException("No file for Android in the newest release");
    }

    /** signer: the SHA-256 of the maker's certificate, or null for our own apps. Not for the main thread. */
    static void install(Context c, Updates.App a, String signer, IntConsumer percent) throws IOException {
        File f = new File(c.getCacheDir(), "new.apk");
        try {
            HttpURLConnection h = (HttpURLConnection) new URL(a.url).openConnection();
            h.setConnectTimeout(20000);
            h.setReadTimeout(20000);
            h.setRequestProperty("User-Agent", "PunchPlay");
            try (InputStream in = h.getInputStream(); OutputStream out = new FileOutputStream(f)) { Updates.copyExactly(in, out, a.size, a.sha256, percent); } finally { h.disconnect(); }
            if (signer == null ? !ours(c, f, a.id) : !by(c, f, a.id, signer)) throw new IOException("Signed by someone else");
            PackageInstaller p = c.getPackageManager().getPackageInstaller();
            for (PackageInstaller.SessionInfo old : p.getMySessions()) try { p.abandonSession(old.getSessionId()); } catch (RuntimeException e) { /* Already gone. */ }
            PackageInstaller.SessionParams how = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
            how.setAppPackageName(a.id);
            how.setSize(a.size);
            // From Android 12 on an app may update itself without a question.
            if (Build.VERSION.SDK_INT >= 31) how.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED);
            int id = p.createSession(how);
            try (PackageInstaller.Session s = p.openSession(id)) {
                try (InputStream in = new FileInputStream(f); OutputStream out = s.openWrite("app", 0, a.size)) { byte[] b = new byte[65536]; for (int n; (n = in.read(b)) > 0; ) out.write(b, 0, n); s.fsync(out); }
                int flags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0);
                s.commit(PendingIntent.getBroadcast(c, 0, new Intent(c, Answer.class).setAction("installed"), flags).getIntentSender());
            }
        } finally { f.delete(); }
    }

    /** Signed with exactly this one certificate. */
    @SuppressWarnings("deprecation")
    @SuppressLint("PackageManagerGetSignatures")
    private static boolean by(Context c, File f, String pkg, String signer) {
        PackageInfo there = c.getPackageManager().getPackageArchiveInfo(f.getPath(), PackageManager.GET_SIGNATURES);
        if (there == null || !pkg.equals(there.packageName) || there.signatures == null || there.signatures.length != 1) return false;
        try { return String.format(java.util.Locale.ROOT, "%064x", new java.math.BigInteger(1, java.security.MessageDigest.getInstance("SHA-256").digest(there.signatures[0].toByteArray()))).equals(signer); } catch (java.security.NoSuchAlgorithmException e) { return false; }
    }

    @SuppressWarnings("deprecation")
    @SuppressLint("PackageManagerGetSignatures")
    private static boolean ours(Context c, File f, String pkg) {
        PackageManager pm = c.getPackageManager();
        PackageInfo there = pm.getPackageArchiveInfo(f.getPath(), PackageManager.GET_SIGNATURES), here;
        try { here = pm.getPackageInfo(c.getPackageName(), PackageManager.GET_SIGNATURES); } catch (PackageManager.NameNotFoundException e) { return false; }
        if (there == null || !pkg.equals(there.packageName) || there.signatures == null || here.signatures == null || here.signatures.length == 0) return false;
        return new HashSet<Signature>(Arrays.asList(there.signatures)).equals(new HashSet<>(Arrays.asList(here.signatures)));
    }

    /** Android's answers, and its notice that PunchPlay itself was updated. */
    public static final class Answer extends BroadcastReceiver {
        @Override public void onReceive(Context c, Intent i) {
            Live l = PunchApp.live();
            if (Intent.ACTION_MY_PACKAGE_REPLACED.equals(i.getAction())) {
                l.begin();
                l.say("PunchPlay is now version " + l.version);
                try { c.startActivity(new Intent(c, HomeActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (RuntimeException e) { /* Newer Android opens it itself if it is the home screen. */ }
                return;
            }
            int s = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
            if (s == PackageInstaller.STATUS_PENDING_USER_ACTION) { Intent ask = i.getParcelableExtra(Intent.EXTRA_INTENT); if (ask != null) l.show(ask.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), "Android didn't open its installer"); return; }
            if (s == PackageInstaller.STATUS_SUCCESS) l.say("Installed");
            else if (s == PackageInstaller.STATUS_FAILURE_STORAGE) l.say("Not enough free space on the stereo");
            else if (s == PackageInstaller.STATUS_FAILURE_INCOMPATIBLE) l.say("This app doesn't run on this stereo");
            else if (s != PackageInstaller.STATUS_FAILURE_ABORTED) l.say("Android didn't install it. Try again, or use a USB stick");
            l.countUpdates();
        }
    }
}
