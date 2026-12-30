package app.punchplay.stereo;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.view.WindowManager;

/** The one window of PunchPlay. It is the stereo's home screen as well as an ordinary app. */
public final class HomeActivity extends Activity {
    private Live live;
    private ScreenView view;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        live = PunchApp.live();
        view = new ScreenView(this, live.screens);
        setContentView(view);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        live.begin();
    }

    @Override protected void onResume() {
        super.onResume();
        full();
        live.front(this, view);
    }
    @Override protected void onPause() { live.hidden(this); super.onPause(); }

    /** The home button: back to the first page. */
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); if (i.hasCategory(Intent.CATEGORY_HOME) && live.isFront(this)) live.screens.home(); view.invalidate(); }

    @Override public void onWindowFocusChanged(boolean on) { super.onWindowFocusChanged(on); if (on) full(); }

    private void full() {
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
            | View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
    }

    /** As the home screen there is nothing to go back to. */
    @Override public void onBackPressed() { if (!live.screens.back() && !live.home) super.onBackPressed(); view.invalidate(); }

    @Override public void onRequestPermissionsResult(int code, String[] what, int[] answers) {
        // Refused for good: Android doesn't ask any more, so open the page where it can be allowed.
        if (what.length > 0 && checkSelfPermission(what[0]) != android.content.pm.PackageManager.PERMISSION_GRANTED && !shouldShowRequestPermissionRationale(what[0]))
            live.show(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())), "Open Android's settings, Apps, PunchPlay, Permissions");
        live.allowed();
    }
}
