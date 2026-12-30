package app.punchplay.phone;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.net.ConnectivityManager;
import android.net.LinkAddress;
import android.net.LinkProperties;
import android.net.Network;
import android.net.Uri;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;
import app.punchplay.common.Disk;
import app.punchplay.common.Installer;
import app.punchplay.common.Net;
import app.punchplay.data.Book;
import app.punchplay.data.Updates;
import app.punchplay.sync.Finder;
import app.punchplay.sync.Sync;
import app.punchplay.ui.PhoneModel;
import app.punchplay.ui.PhoneScreens;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/** What the phone app knows and does. The book is only touched on the main thread. */
final class Phone extends PhoneModel {
    static final int SAVE_TO = 1, OPEN_FROM = 2, NOTICES = 3;
    private static final String OWNER = "suchinsuthar";
    private final Context c;
    private final SharedPreferences prefs;
    private final File file;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService disk = Executors.newSingleThreadExecutor(), net = Executors.newSingleThreadExecutor(), web = Executors.newSingleThreadExecutor();
    private final BlockingQueue<Boolean> answer = new ArrayBlockingQueue<>(1);
    final PhoneScreens screens;
    private MainActivity top;
    private View view;

    Phone(Context c) {
        this.c = c;
        prefs = c.getSharedPreferences("phone", Context.MODE_PRIVATE);
        file = new File(c.getFilesDir(), "phone.txt");
        Book b = Book.load(Disk.read(file));
        if (b != null) book = b; else if (file.isFile()) file.renameTo(new File(c.getFilesDir(), "unreadable-" + System.currentTimeMillis() + ".txt")); // Never thrown away.
        version = String.valueOf(Installer.version(c, c.getPackageName()));
        if (prefs.getString("phone id", "").isEmpty()) prefs.edit().putString("phone id", Sync.newId()).apply();
        car = prefs.getString("car name", null);
        waiting = prefs.getInt("waiting", 0);
        long at = prefs.getLong("synced", 0);
        synced = at == 0 ? null : time(at);
        screens = new PhoneScreens(this);
        look(c.getResources().getConfiguration());
        plan();
    }

    private static LocalDateTime time(long t) { return LocalDateTime.ofInstant(Instant.ofEpochMilli(t), ZoneId.systemDefault()); }
    @Override public LocalDateTime now() { return LocalDateTime.now(); }
    void changed() { if (view != null) view.postInvalidate(); }
    @Override public void say(String s) { super.say(s); changed(); }
    void look(Configuration k) { night = k != null && (k.uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES; changed(); }

    void front(MainActivity a, View v) {
        top = a; view = v;
        notices();
        sync(false);
        if (System.currentTimeMillis() - prefs.getLong("looked at", 0) > 86400000L) findUpdate(false);
        changed();
    }
    void hidden(MainActivity a) { if (top == a) { top = null; view = null; looking = false; } }
    private boolean allowed() { return Build.VERSION.SDK_INT < 33 || c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED; }
    void notices() { reminders = allowed() && book.is("phone reminders", true); changed(); }

    private void save() {
        String s = book.save();
        prefs.edit().putInt("waiting", waiting).apply();
        disk.execute(() -> { try { Disk.write(file, s); } catch (IOException e) { say("The phone's storage is full"); } });
    }

    // ---- Syncing ----
    private void sync(boolean asked) {
        if (car == null || syncing) return;
        syncing = true;
        changed();
        String text = book.share();
        int sent = waiting;
        net.execute(() -> {
            String got = null, wrong = null;
            try { got = talk(text, asked ? 12000 : 9000); }
            catch (Sync.Refused e) { wrong = e.getMessage(); }
            catch (IOException | RuntimeException e) { wrong = e instanceof java.net.SocketException || e instanceof java.net.SocketTimeoutException || e instanceof java.io.EOFException ? "The line to the car broke. Try again" : e.getMessage(); }
            Book theirs = got == null ? null : Book.load(got);
            String w = wrong;
            main.post(() -> {
                syncing = false;
                if (theirs != null && car != null) {
                    book = Book.from(theirs, book);
                    waiting = Math.max(0, waiting - sent);
                    long t = System.currentTimeMillis();
                    synced = time(t);
                    prefs.edit().putLong("synced", t).apply();
                    save();
                    if (asked) say("The phone and the car are the same now");
                    if (waiting > 0) sync(false);
                } else if (asked) say(w == null ? "Couldn't find the car" : w);
                changed();
            });
        });
    }

    /** One talk with our own car. */
    private String talk(String text, int patience) throws IOException {
        String id = prefs.getString("car id", ""), last = prefs.getString("car at", "");
        byte[] secret = Sync.unhex(prefs.getString("car secret", ""));
        if (!Finder.connected()) throw new IOException("Turn on the phone's hotspot and join it on the stereo");
        // Where it was the last time, else ask around.
        if (!last.isEmpty()) try (Socket s = open(InetAddress.getByName(last), 1500)) { return Sync.sync(s.getInputStream(), s.getOutputStream(), me(), id, secret, text); } catch (Sync.Refused e) { if (!e.getMessage().contains("another car")) throw e; } catch (IOException e) { /* It has another address now. */ }
        Finder.Car k = find(patience, x -> x.id.equals(id));
        if (k == null) throw new IOException("The car isn't near, or PunchPlay isn't running in it");
        try (Socket s = open(k.at, 5000)) {
            String got = Sync.sync(s.getInputStream(), s.getOutputStream(), me(), id, secret, text);
            prefs.edit().putString("car at", k.at.getHostAddress()).apply();
            return got;
        }
    }
    private String me() { return prefs.getString("phone id", ""); }

    private Finder.Car find(int ms, java.util.function.Predicate<Finder.Car> wanted) throws IOException {
        WifiManager.MulticastLock lock = null;
        try { lock = c.getApplicationContext().getSystemService(WifiManager.class).createMulticastLock("PunchPlay"); lock.acquire(); } catch (RuntimeException e) { /* On its own hotspot it isn't needed. */ }
        try { return Finder.look(ms, wanted); } finally { if (lock != null) try { lock.release(); } catch (RuntimeException e) { /* Already gone. */ } }
    }

    /** Over the Wi-Fi where the car is, also if the phone would rather use its mobile data because that Wi-Fi has no internet. */
    @SuppressWarnings("deprecation")
    private Socket open(InetAddress to, int ms) throws IOException {
        Socket s = new Socket();
        try {
            ConnectivityManager m = c.getSystemService(ConnectivityManager.class);
            Network[] all = m.getAllNetworks();
            if (all != null) for (Network n : all) {
                LinkProperties p = m.getLinkProperties(n);
                if (p != null) for (LinkAddress a : p.getLinkAddresses()) if (near(a.getAddress().getAddress(), to.getAddress(), a.getPrefixLength())) { try { n.bindSocket(s); } catch (IOException e) { /* Then the usual way. */ } break; }
            }
            s.connect(new InetSocketAddress(to, Sync.PORT), ms);
            s.setSoTimeout(20000);
            return s;
        } catch (IOException | RuntimeException e) { s.close(); throw e; }
    }
    static boolean near(byte[] a, byte[] b, int bits) {
        if (a.length != b.length || bits < 8 || bits > 31) return false;
        for (int i = 0; i < bits; i++) if ((a[i / 8] >> (7 - i % 8) & 1) != (b[i / 8] >> (7 - i % 8) & 1)) return false;
        return true;
    }

    // ---- Pairing ----
    private void pair() {
        if (looking) return;
        if (!Finder.connected()) { note = "Turn on this phone's hotspot first, or join the Wi-Fi of the stereo"; changed(); return; }
        looking = true;
        note = "";
        net.execute(() -> {
            long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(60);
            String why = "Couldn't find the car. Has the stereo joined this phone's hotspot?";
            while (looking && System.nanoTime() < end) try {
                Finder.Car k = find(3000, x -> true);
                if (k == null) continue;
                Sync.Pairing p;
                try (Socket s = open(k.at, 5000)) {
                    s.setSoTimeout(100000);
                    p = Sync.pair(s.getInputStream(), s.getOutputStream(), me(), name(), this::compare);
                }
                prefs.edit().putString("car id", p.id).putString("car secret", Sync.hex(p.secret)).putString("car at", k.at.getHostAddress()).putString("car name", p.name).apply();
                main.post(() -> { car = p.name; note = ""; plan(); sync(false); changed(); });
                why = "";
                break;
            } catch (Sync.Refused e) {
                why = e.getMessage();
                if (!why.contains("tap Pair a phone")) break;
                // Found, but its button isn't tapped yet: say so and go on looking.
                String t = why;
                main.post(() -> { note = t; changed(); });
                try { Thread.sleep(1500); } catch (InterruptedException x) { break; }
            } catch (IOException | RuntimeException e) { why = "The line to the car broke. Try again"; }
            String t = why;
            main.post(() -> { looking = false; digits = null; confirmed = false; note = t; changed(); });
        });
    }
    private String name() { String n = null; try { n = Settings.Global.getString(c.getContentResolver(), "device_name"); } catch (RuntimeException e) { /* Hidden here. */ } return n == null || n.isEmpty() ? String.valueOf(Build.MODEL) : n; }
    private boolean compare(String from, String number) {
        answer.clear();
        digitsFrom = from;
        confirmed = false;
        digits = number;
        changed();
        try {
            boolean ok = Boolean.TRUE.equals(answer.poll(90, TimeUnit.SECONDS));
            if (ok) confirmed = true; else digits = null;
            changed();
            return ok;
        } catch (InterruptedException e) { digits = null; return false; }
    }

    // ---- Now and then, with the app closed ----
    private void plan() {
        JobScheduler j = c.getSystemService(JobScheduler.class);
        try {
            if (j.getPendingJob(1) == null) j.schedule(new JobInfo.Builder(1, new ComponentName(c, Later.class)).setPeriodic(45 * 60000L).setPersisted(true).build());
        } catch (RuntimeException e) { /* Then only while the app is open. */ }
    }
    void later(Runnable done) {
        remind();
        if (car == null || !book.is("phone background", true) || !Finder.connected()) { done.run(); return; }
        sync(false);
        net.execute(() -> main.post(done));
    }

    /** One quiet notice when papers are due: again after a week, and on the last days. */
    private void remind() {
        notices();
        if (!reminders) return;
        LocalDate today = LocalDate.now();
        List<String> due = PhoneScreens.due(book, today);
        String was = prefs.getString("reminded", "");
        boolean last = false;
        for (String s : due) last |= !s.startsWith("Tyre") && s.matches(".*(: today|: 1 day left)");
        if (due.isEmpty() || today.toString().equals(was) || !was.isEmpty() && !last && today.isBefore(LocalDate.parse(was).plusDays(7)) || now().getHour() < 8) return;
        prefs.edit().putString("reminded", today.toString()).apply();
        NotificationManager n = c.getSystemService(NotificationManager.class);
        n.createNotificationChannel(new NotificationChannel("papers", "Papers and service", NotificationManager.IMPORTANCE_DEFAULT));
        PendingIntent open = PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        String text = String.join("\n", due);
        n.notify(1, new Notification.Builder(c, "papers").setSmallIcon(R.drawable.ic_note).setContentTitle("My Punch").setContentText(text.replace("\n", ", ")).setStyle(new Notification.BigTextStyle().bigText(text)).setContentIntent(open).setAutoCancel(true).build());
    }

    // ---- Backups in a file of the driver's choice ----
    private void choose(int what) {
        if (top == null) return;
        Intent i = new Intent(what == SAVE_TO ? Intent.ACTION_CREATE_DOCUMENT : Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(what == SAVE_TO ? "text/plain" : "*/*");
        if (what == SAVE_TO) i.putExtra(Intent.EXTRA_TITLE, "punchplay-" + LocalDate.now() + ".txt");
        try { top.startActivityForResult(i, what); } catch (RuntimeException e) { say("This phone has no app to choose files"); }
    }
    void chosen(int what, Uri u) {
        String mine = book.save();
        disk.execute(() -> {
            try {
                if (what == SAVE_TO) {
                    try (OutputStream out = c.getContentResolver().openOutputStream(u, "wt")) { out.write(mine.getBytes(StandardCharsets.UTF_8)); }
                    say("Backup saved");
                    return;
                }
                StringBuilder s = new StringBuilder();
                try (InputStream in = c.getContentResolver().openInputStream(u)) { java.io.Reader r = new java.io.InputStreamReader(in, StandardCharsets.UTF_8); char[] b = new char[8192]; for (int n; (n = r.read(b)) > 0; ) { s.append(b, 0, n); if (s.length() > 9000000) throw new IOException("Too long"); } }
                String text = app.punchplay.data.Backup.inside(s.toString());
                Book b = text == null ? null : Book.load(text);
                if (b == null) { say("This isn't a PunchPlay backup"); return; }
                main.post(() -> { int n = book.merge(b, null); waiting += car == null ? 0 : n; save(); say(n == 0 ? "Nothing new in this backup" : n + (n == 1 ? " entry added" : " entries added")); sync(false); });
            } catch (IOException | RuntimeException e) { say("This file can't be used"); }
        });
    }

    // ---- Updates ----
    private Updates.App fresh;
    private void findUpdate(boolean asked) {
        if (!Net.on(c)) { if (asked) say("No internet"); return; }
        web.execute(() -> {
            try {
                List<Updates.App> l = Updates.read(Net.get(Updates.phoneList(OWNER), 100000), OWNER, Build.VERSION.SDK_INT);
                prefs.edit().putLong("looked at", System.currentTimeMillis()).apply();
                for (Updates.App a : l) if (a.id.equals(c.getPackageName())) { boolean n = a.number > Installer.number(c, a.id); fresh = n ? a : null; newer = n ? a.version : null; }
                if (asked && newer == null) say("You have the newest version");
            } catch (java.io.FileNotFoundException e) { if (asked) say("Nothing has been published yet"); } catch (IOException | RuntimeException e) { if (asked) say("Couldn't look for updates. Try again later"); }
            changed();
        });
    }
    private void update() {
        Updates.App a = fresh;
        if (a == null || percent >= 0) return;
        percent = 0;
        web.execute(() -> {
            try { Installer.install(c, a, null, Installed.class, n -> { percent = Math.min(99, n); changed(); }); }
            catch (IOException | RuntimeException e) { say("Signed by someone else".equals(e.getMessage()) ? "This file isn't from the maker of PunchPlay, so it wasn't installed" : "The download failed. Try again"); }
            percent = -1;
            changed();
        });
    }
    void show(Intent i) { try { if (top != null) top.startActivity(i); else c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (RuntimeException e) { say("Android didn't open its installer"); } }

    // ---- The buttons ----
    @Override public void go(Do what) {
        switch (what) {
            case SYNC: sync(true); break;
            case LOOK: pair(); break;
            case SAME: answer.offer(true); break;
            case NOT_SAME: answer.offer(false); break;
            case FORGET:
                prefs.edit().remove("car id").remove("car secret").remove("car at").remove("car name").remove("synced").apply();
                car = null; synced = null; waiting = 0; save();
                break;
            case SAVED: if (car != null) waiting++; save(); sync(false); break;
            case SET: save(); break;
            case REMINDERS: {
                boolean on = !reminders;
                book.set("phone reminders", on);
                save();
                if (on && !allowed() && top != null) top.askNotices();
                notices();
                break;
            }
            case SAVE_BACKUP: choose(SAVE_TO); break;
            case OPEN_BACKUP: choose(OPEN_FROM); break;
            case FIND_UPDATE: findUpdate(true); break;
            case UPDATE: update(); break;
        }
        changed();
    }
}
