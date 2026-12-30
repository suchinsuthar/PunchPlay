package app.punchplay.stereo;

import android.app.Application;

public final class PunchApp extends Application {
    private static Live live;
    @Override public void onCreate() { super.onCreate(); live = new Live(this); }
    static Live live() { return live; }
}
