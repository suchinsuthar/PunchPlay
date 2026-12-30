package app.punchplay.stereo;

import android.service.notification.NotificationListenerService;

/** Android tells what is playing only to an app with this access. No notification is ever read. */
public final class MediaAccess extends NotificationListenerService {
    @Override public void onListenerConnected() { PunchApp.live().allowed(); }
}
