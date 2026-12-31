package app.punchplay.stereo;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import app.punchplay.common.Installer;
import app.punchplay.common.Net;
import app.punchplay.data.Good;
import app.punchplay.data.Updates;
import java.io.IOException;

/** Where new versions come from, and what Android says about them. */
final class Updater {
    private Updater() {}

    /** The newest release of a recommended app, as its maker's project on GitHub lists it. Not for the main thread. */
    static String tag(Good g) throws IOException { try { return new org.json.JSONObject(Net.get(g.latest(), 2000000)).getString("tag_name"); } catch (org.json.JSONException e) { throw new IOException(e); } }
    static Updates.App newest(Good g) throws IOException {
        try {
            org.json.JSONArray files = new org.json.JSONObject(Net.get(g.latest(), 2000000)).getJSONArray("assets");
            // Some makers have a file for each kind of processor: the best one for this stereo comes first.
            for (String abi : android.os.Build.SUPPORTED_ABIS) for (int i = 0; i < files.length(); i++) {
                org.json.JSONObject f = files.getJSONObject(i);
                if (g.isFile(f.getString("name"), abi)) return g.release(f.getString("browser_download_url"), f.getLong("size"), f.optString("digest"));
            }
        } catch (org.json.JSONException e) { throw new IOException(e); }
        throw new IOException("No file for Android in the newest release");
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
            String t = Installer.said(s, "stereo");
            if (t != null) l.say(t);
            l.countUpdates();
        }
    }
}
