package app.punchplay.common;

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
public final class Installer {
    private Installer() {}

    public static int number(Context c, String pkg) { try { return c.getPackageManager().getPackageInfo(pkg, 0).versionCode; } catch (PackageManager.NameNotFoundException e) { return 0; } }
    public static String version(Context c, String pkg) { try { return c.getPackageManager().getPackageInfo(pkg, 0).versionName; } catch (PackageManager.NameNotFoundException e) { return null; } }

    /** signer: the SHA-256 of the maker's certificate, or null for our own apps. answer: who hears what Android says. Not for the main thread. */
    public static void install(Context c, Updates.App a, String signer, Class<? extends BroadcastReceiver> answer, IntConsumer percent) throws IOException {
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
                s.commit(PendingIntent.getBroadcast(c, 0, new Intent(c, answer).setAction("installed"), flags).getIntentSender());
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

    /** What Android's answer means, in words, or null if the driver said no. */
    public static String said(int status, String device) {
        return status == PackageInstaller.STATUS_SUCCESS ? "Installed" : status == PackageInstaller.STATUS_FAILURE_STORAGE ? "Not enough free space on the " + device : status == PackageInstaller.STATUS_FAILURE_INCOMPATIBLE ? "This app doesn't run on this " + device
            : status == PackageInstaller.STATUS_FAILURE_ABORTED ? null : "Android didn't install it. Try again";
    }
}
