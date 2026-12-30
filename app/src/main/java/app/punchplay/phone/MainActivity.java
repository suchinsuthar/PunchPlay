package app.punchplay.phone;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.view.WindowInsetsController;

/** The one window of the phone app. */
public final class MainActivity extends Activity {
    static final String ADD = "app.punchplay.phone.ADD";
    private Phone phone;
    private PhoneView view;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        phone = PhoneApp.phone();
        view = new PhoneView(this, phone.screens);
        setContentView(view);
        if (b == null && ADD.equals(getIntent().getAction())) phone.screens.add();
    }
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); if (ADD.equals(i.getAction())) phone.screens.add(); view.invalidate(); }
    @Override protected void onResume() { super.onResume(); phone.look(getResources().getConfiguration()); bars(); phone.front(this, view); }
    @Override protected void onPause() { phone.hidden(this); super.onPause(); }
    @Override public void onConfigurationChanged(Configuration k) { super.onConfigurationChanged(k); phone.look(k); bars(); }
    @Override public void onBackPressed() { if (!phone.screens.back()) super.onBackPressed(); view.invalidate(); }
    @Override protected void onActivityResult(int what, int ok, Intent i) { super.onActivityResult(what, ok, i); Uri u = i == null ? null : i.getData(); if (ok == RESULT_OK && u != null) phone.chosen(what, u); }

    /** Our drawing goes behind Android's bars, which are clear. Their signs are dark by day and light at night. */
    @SuppressWarnings("deprecation")
    void bars() {
        boolean day = !phone.screens.night();
        View d = getWindow().getDecorView();
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            WindowInsetsController k = d.getWindowInsetsController();
            int both = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            if (k != null) k.setSystemBarsAppearance(day ? both : 0, both);
        } else d.setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | (day ? View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR : 0));
    }

    void askNotices() { if (Build.VERSION.SDK_INT >= 33) requestPermissions(new String[] {Manifest.permission.POST_NOTIFICATIONS}, Phone.NOTICES); }
    @Override public void onRequestPermissionsResult(int code, String[] what, int[] answers) {
        // Refused for good: Android doesn't ask any more, so open the page where it can be allowed.
        if (Build.VERSION.SDK_INT >= 33 && what.length > 0 && checkSelfPermission(what[0]) != android.content.pm.PackageManager.PERMISSION_GRANTED && !shouldShowRequestPermissionRationale(what[0]))
            phone.show(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()));
        phone.notices();
    }
}
