package app.punchplay.phone;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import app.punchplay.common.Installer;

/** What Android says about an update. */
public final class Installed extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        int s = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        if (s == PackageInstaller.STATUS_PENDING_USER_ACTION) { Intent ask = i.getParcelableExtra(Intent.EXTRA_INTENT); if (ask != null) PhoneApp.phone().show(ask); return; }
        String t = Installer.said(s, "phone");
        if (t != null) PhoneApp.phone().say(t);
    }
}
