package app.punchplay.stereo;

import android.app.Activity;
import android.app.role.RoleManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Build;
import android.provider.Settings;

/** Makes PunchPlay the stereo's home screen. Android always asks itself. From Car Home 1.3.0 (MIT licence, see NOTICE). */
final class HomeRole {
    private HomeRole() {}
    private static Intent home() { return new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME); }
    private static ResolveInfo now(Context c) { return c.getPackageManager().resolveActivity(home(), PackageManager.MATCH_DEFAULT_ONLY); }

    static boolean on(Context c) { ResolveInfo r = now(c); return r != null && r.activityInfo.packageName.equals(c.getPackageName()); }

    static boolean ask(Activity a) {
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                RoleManager m = a.getSystemService(RoleManager.class);
                if (m != null && m.isRoleAvailable(RoleManager.ROLE_HOME)) { a.startActivityForResult(m.createRequestRoleIntent(RoleManager.ROLE_HOME), 9); return true; }
            } else {
                // With no choice made yet, Android 8 and 9 show their own list with "Always".
                ResolveInfo r = now(a);
                boolean chosen = r == null;
                for (ResolveInfo i : a.getPackageManager().queryIntentActivities(home(), PackageManager.MATCH_DEFAULT_ONLY)) if (r != null && i.activityInfo.packageName.equals(r.activityInfo.packageName)) chosen = true;
                if (!chosen) { a.startActivity(home().addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return true; }
            }
        } catch (RuntimeException e) { /* Left out by the maker: use the page. */ }
        for (String s : new String[] {Settings.ACTION_HOME_SETTINGS, Settings.ACTION_SETTINGS}) try { a.startActivity(new Intent(s)); return true; } catch (RuntimeException e) { /* Try the next. */ }
        return false;
    }
}
