package app.punchplay.ui;

import app.punchplay.data.Book;
import app.punchplay.data.Updates;
import app.punchplay.obd.Car;
import app.punchplay.obd.Health;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** What the screens show and what their buttons ask for. The stereo fills it in one way, the tests in another. */
public abstract class Model {
    public static final int PHONE = 0, RADIO = 1, VIDEOS = 2, MUSIC = 3, MAPS = 4, AUTO = 5;
    public static final String[] SLOTS = {"Phone", "Radio", "Videos", "Music", "Map", "Android Auto"};

    public static final class AppItem { public String id, name; public AppItem(String id, String name) { this.id = id; this.name = name; } }
    public static final class Hour { public final String time, icon, temp, note; public Hour(String time, String icon, String temp, String note) { this.time = time; this.icon = icon; this.temp = temp; this.note = note; } }
    public static final class Update { public String name, version, now; public int percent = -1; public boolean newer; public Updates.App app; }

    public Book book = new Book();
    /** km/h, NaN without a signal. */
    public double kmh = Double.NaN;
    public boolean driving, night;
    public String version = "";

    // Music
    public String song = "", player = "";
    public boolean playing, muted;
    /** False in the version without song names, which Google Play Protect lets through. The buttons work all the same. */
    public boolean canSongs = true;
    // Weather
    public String temp = "", sky = "", air = "", skyIcon = "cloud";
    public final List<Hour> hours = new ArrayList<>();
    // The phone, null when none is connected
    public String phone;
    /** The app that shows the phone's Android Auto, null if there is none on this stereo. */
    public String auto;
    /** Open Headunit says that a phone is connected. */
    public boolean autoLive;
    /** Packages that are installed. */
    public volatile java.util.Set<String> have = new java.util.HashSet<>();
    /** Recommended apps with a newer version than the one here. */
    public volatile java.util.Set<String> old = new java.util.HashSet<>();
    /** Percent of each recommended app that is being fetched now. */
    public final java.util.Map<String, Integer> getting = new java.util.concurrent.ConcurrentHashMap<>();
    // PunchPlay on a phone
    /** Id, name, and when it last synced. */
    public volatile List<String[]> phones = new ArrayList<>();
    public boolean pairing;
    /** The six digits to compare, and the name of the phone. */
    public volatile String digits, pairName = "";
    // What Android still has to allow
    public boolean location, storage, music, home;

    // The OBD plug
    public static final int NO_PLUG = 0, CONNECTING = 1, PLUG_ONLY = 2, READY = 3;
    public int plug = NO_PLUG;
    public String plugName = "", plugNote = "";
    /** Null until the car answers. */
    public volatile Car car;
    public volatile Health health;
    public LocalDateTime healthAt;
    public boolean checking;
    /** Address and name of paired Bluetooth devices. */
    public final List<String[]> paired = new ArrayList<>();

    public volatile List<AppItem> apps = new ArrayList<>();
    public volatile List<LocalDate> backups = new ArrayList<>();
    public LocalDateTime backedUp;
    public volatile List<Update> updates = new ArrayList<>();
    public String updateNote = "";

    public abstract LocalDateTime now();

    // ---- Buttons ----
    public enum Do { MAP, SEARCH, OPEN, LAUNCH, PREVIOUS, PLAY, NEXT, MUTE, BLUETOOTH, WEATHER, ALLOW_LOCATION, ALLOW_STORAGE, ALLOW_MUSIC, SET_HOME, PLUG, UNPLUG, PLUG_AGAIN, CHECK, LIST_PAIRED, BT_SETTINGS, BACKUP, RESTORE, USB, FIND_UPDATES, UPDATE, SETTINGS, SPEAK, CAR_PHOTO, GET, FIND_GOOD, OPEN_APP, PAIR, STOP_PAIRING, SAME, NOT_SAME, FORGET_PHONE, SAVED }
    /** with: what it is about, such as the words to search for or the app to open. */
    public abstract void go(Do what, String with);
    public final void go(Do what) { go(what, ""); }

    /** Short news at the bottom of the screen. */
    private String said;
    private long saidAt;
    public synchronized void say(String s) { said = s; saidAt = System.nanoTime(); }
    public synchronized String said() { return said != null && System.nanoTime() - saidAt < 4_500_000_000L ? said : null; }

    public boolean autoButton() { return auto != null && book.is("auto button", true); }
    public String driver() { return book.get("driver", "Sachin"); }
    /** From here on it is an alarm, not a hint: 100 km/h, or the driver's own limit if that is higher. */
    public int danger() { return Math.max(100, limit()); }
    /** already: whether the alarm is on, so that it doesn't flicker on and off at 100. */
    public boolean tooFast(boolean already) { return kmh >= danger() - (already ? 3 : 0); }
    public int limit() { return book.number("limit", 80); }
}
