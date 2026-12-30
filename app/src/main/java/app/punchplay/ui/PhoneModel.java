package app.punchplay.ui;

import app.punchplay.data.Book;
import java.time.LocalDateTime;

/** What the phone app shows and what its buttons ask for. */
public abstract class PhoneModel {
    public Book book = new Book();
    public boolean night;
    public String version = "";
    /** The paired car, or null. */
    public String car;
    public LocalDateTime synced;
    public boolean syncing;
    /** Typed here and not yet on the stereo. */
    public int waiting;
    /** Short news about syncing or pairing. */
    public String note = "";
    // Pairing
    public boolean looking;
    public volatile String digits, digitsFrom = "";
    /** Our digits are confirmed, now the stereo's button. */
    public boolean confirmed;
    // Updates
    public String newer;
    public int percent = -1;
    public boolean reminders;

    /** SAVED: petrol or papers were changed. SET: a setting was. */
    public enum Do { SYNC, LOOK, SAME, NOT_SAME, FORGET, SAVED, SET, REMINDERS, SAVE_BACKUP, OPEN_BACKUP, FIND_UPDATE, UPDATE }
    public abstract void go(Do what);
    public abstract LocalDateTime now();

    private String said;
    private long saidAt;
    public synchronized void say(String s) { said = s; saidAt = System.nanoTime(); }
    public synchronized String said() { return said != null && System.nanoTime() - saidAt < 4_500_000_000L ? said : null; }
}
