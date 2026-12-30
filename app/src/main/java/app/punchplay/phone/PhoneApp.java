package app.punchplay.phone;

import android.app.Application;

public final class PhoneApp extends Application {
    private static Phone phone;
    @Override public void onCreate() { super.onCreate(); phone = new Phone(this); }
    static Phone phone() { return phone; }
}
