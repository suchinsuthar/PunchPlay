package app.punchplay.stereo;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Opens PunchPlay when the stereo has started, also where another app is still the home screen. */
public final class Boot extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        Live l = PunchApp.live();
        l.begin();
        if (!l.book.is("boot", true)) return;
        // Android 10 and newer may refuse this unless PunchPlay is the home screen. Then it opens by itself anyway.
        try { c.startActivity(new Intent(c, HomeActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (RuntimeException e) { /* As above. */ }
    }
}
