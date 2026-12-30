package app.punchplay.stereo;

import android.content.ComponentName;
import android.content.Context;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSession;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.text.TextUtils;
import android.view.KeyEvent;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Follows whichever app is playing, and controls that app. From Car Home 1.3.0 by Tanmay Pandey (MIT licence, see NOTICE),
 * changed so that next and previous also work with Bluetooth players that don't say what they can do.
 */
final class Media {
    private final Context c;
    private final Runnable onChange;
    private final List<MediaController> watched = new ArrayList<>();
    private final Map<MediaController, MediaController.Callback> callbacks = new HashMap<>();
    private MediaSession.Token newest;
    private String last = "";
    private boolean listening;
    boolean allowed;

    Media(Context c, Runnable onChange) { this.c = c; this.onChange = onChange; }

    private final MediaSessionManager.OnActiveSessionsChangedListener changed = this::watch;

    void start() {
        MediaSessionManager m = c.getSystemService(MediaSessionManager.class);
        ComponentName me = new ComponentName(c, MediaAccess.class);
        try {
            if (!listening) m.addOnActiveSessionsChangedListener(changed, me);
            listening = allowed = true;
            watch(m.getActiveSessions(me));
        } catch (SecurityException e) {
            listening = allowed = false;
        }
    }

    private void watch(List<MediaController> now) {
        for (Map.Entry<MediaController, MediaController.Callback> e : callbacks.entrySet()) e.getKey().unregisterCallback(e.getValue());
        watched.clear();
        callbacks.clear();
        if (now != null) for (MediaController m : now) {
            if (m.getPackageName().equals("com.android.server.telecom")) continue; // The headset button, not music.
            MediaController.Callback k = new MediaController.Callback() {
                private boolean was = playing(m);
                @Override public void onPlaybackStateChanged(PlaybackState s) { boolean is = playing(m); if (is && !was) newest = m.getSessionToken(); was = is; onChange.run(); }
                @Override public void onMetadataChanged(MediaMetadata d) { onChange.run(); }
            };
            watched.add(m);
            callbacks.put(m, k);
            m.registerCallback(k);
        }
        onChange.run();
    }

    static boolean playing(MediaController m) {
        PlaybackState s = m == null ? null : m.getPlaybackState();
        return s != null && (s.getState() == PlaybackState.STATE_PLAYING || s.getState() == PlaybackState.STATE_BUFFERING);
    }

    /** The newest app playing, else the one that played last, else null. */
    MediaController current() {
        MediaController first = null, paused = null;
        for (MediaController m : watched) {
            if (playing(m)) {
                if (m.getSessionToken().equals(newest)) { last = m.getPackageName(); return m; }
                if (first == null) first = m;
            } else if (paused == null && m.getPackageName().equals(last)) paused = m;
        }
        if (first != null) last = first.getPackageName();
        return first != null ? first : paused;
    }

    static String title(MediaController m) {
        MediaMetadata d = m == null ? null : m.getMetadata();
        if (d == null) return "";
        CharSequence t = d.getText(MediaMetadata.METADATA_KEY_DISPLAY_TITLE);
        if (TextUtils.isEmpty(t)) t = d.getText(MediaMetadata.METADATA_KEY_TITLE);
        return TextUtils.isEmpty(t) ? "" : t.toString();
    }

    private static boolean can(MediaController m, long action) { return m.getPlaybackState() != null && (m.getPlaybackState().getActions() & action) != 0; }

    /** False if there was nothing to control. */
    boolean press(int key) {
        MediaController m = allowed ? current() : null;
        if (m == null) {
            AudioManager a = c.getSystemService(AudioManager.class);
            boolean active = a.isMusicActive();
            a.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, key));
            a.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, key));
            return active;
        }
        MediaController.TransportControls t = m.getTransportControls();
        if (key == KeyEvent.KEYCODE_MEDIA_NEXT && can(m, PlaybackState.ACTION_SKIP_TO_NEXT)) t.skipToNext();
        else if (key == KeyEvent.KEYCODE_MEDIA_PREVIOUS && can(m, PlaybackState.ACTION_SKIP_TO_PREVIOUS)) t.skipToPrevious();
        else if (key == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE && playing(m) && can(m, PlaybackState.ACTION_PAUSE)) t.pause();
        else if (key == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE && !playing(m) && can(m, PlaybackState.ACTION_PLAY)) t.play();
        else {
            m.dispatchMediaButtonEvent(new KeyEvent(KeyEvent.ACTION_DOWN, key));
            m.dispatchMediaButtonEvent(new KeyEvent(KeyEvent.ACTION_UP, key));
        }
        return true;
    }
}
