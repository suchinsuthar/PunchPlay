package app.punchplay.stereo;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothClass;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothProfile;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.location.Location;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.media.session.MediaController;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.speech.tts.TextToSpeech;
import android.view.KeyEvent;
import android.view.View;
import app.punchplay.common.Installer;
import app.punchplay.common.Net;
import app.punchplay.data.Backup;
import app.punchplay.data.Book;
import app.punchplay.data.Good;
import app.punchplay.data.Sky;
import app.punchplay.data.Updates;
import app.punchplay.drive.BreakTimer;
import app.punchplay.drive.Distance;
import app.punchplay.drive.Guard;
import app.punchplay.drive.TripLog;
import app.punchplay.fuel.Refuel;
import app.punchplay.obd.Car;
import app.punchplay.obd.Health;
import app.punchplay.obd.Pid;
import app.punchplay.ui.Model;
import app.punchplay.ui.Screens;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Everything that goes on in the car, once a second, whether the screen shows PunchPlay or a map. All of it on the main thread. */
final class Live extends Model {
    /** Before this no stereo clock can be right: it is when this version was made. */
    static final long MADE = 1_798_600_000_000L;
    private static final long AWAY = 10 * 60000L;
    private final Context c;
    final Finder finder;
    final Screens screens;
    private final Media media;
    private final PhoneLink phoneLink;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService disk = Executors.newSingleThreadExecutor(), net = Executors.newSingleThreadExecutor();
    private final SharedPreferences prefs;
    private final File file;
    private TripLog trips;
    private final Guard guard = new Guard();
    private final BreakTimer pause = new BreakTimer();
    private Activity top;
    private View view;
    private boolean begun, ticking, service, fresh;

    Live(Context c) {
        this.c = c;
        prefs = c.getSharedPreferences("punch", Context.MODE_PRIVATE);
        Refuel.clock = this::millis;
        file = new File(c.getFilesDir(), "book.txt");
        Book b = Book.load(Files.read(file));
        if (b != null) book = b;
        else if (file.isFile()) file.renameTo(new File(c.getFilesDir(), "unreadable-" + System.currentTimeMillis() + ".txt")); // Never thrown away.
        version = String.valueOf(Installer.version(c, c.getPackageName()));
        finder = new Finder(c);
        try { c.getPackageManager().getServiceInfo(new android.content.ComponentName(c, MediaAccess.class), 0); } catch (PackageManager.NameNotFoundException e) { canSongs = false; }
        media = new Media(c, this::heard);
        screens = new Screens(this);
        phoneLink = new PhoneLink(c, this, prefs);
        trips = new TripLog(book);
        fresh = millis() - prefs.getLong("alive", 0) >= AWAY || !clockSet();
    }

    // ---- A clock that can be trusted: many stereos forget the time at every start ----
    private long gps;
    long millis() { return gps != 0 ? gps + SystemClock.elapsedRealtime() : System.currentTimeMillis(); }
    /** GPS is always right. The stereo's own clock may be behind, or was once ahead: then it can't be compared with itself. */
    private boolean clockSet() { return gps != 0 || System.currentTimeMillis() >= Math.max(MADE, prefs.getLong("alive", 0) - 60000); }
    @Override public LocalDateTime now() { return LocalDateTime.ofInstant(Instant.ofEpochMilli(millis()), ZoneId.systemDefault()); }

    // ---- Starting ----
    /** Safe to call again and again. */
    void begin() {
        DriveService.start(c);
        if (begun) return;
        begun = true;
        allowed();
        listen();
        plugIn();
        if (prefs.getBoolean("muted", false)) sound(true); // Switched off while it was muted: the sound is back at the next start.
        phoneLink.start();
        weather(prefs.getString("weather", ""));
        disk.execute(() -> { firstCar(); findApps(); });
        run();
    }

    void service(boolean on) { service = on; run(); }
    void front(Activity a, View v) {
        top = a; view = v;
        begin();
        allowed();
        if (!book.is("ready", false)) screens.setup(); else if (fresh) welcome();
        fresh = false;
        run();
        changed();
    }
    void hidden(Activity a) { if (top == a) { top = null; view = null; } save(); }
    boolean isFront(Activity a) { return top == a; }
    private void welcome() { screens.home(); screens.welcome(); if (book.is("voice", true)) speak(false); }

    /** Looks again at what Android allows. */
    void allowed() {
        location = c.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
        boolean had = storage;
        storage = Files.allowed(c);
        home = HomeRole.on(c);
        media.start();
        music = media.allowed;
        if (location) DriveService.start(c);
        if (storage && !had) disk.execute(this::findBackups);
        heard();
    }

    /** After PunchPlay was removed and installed again, the old backups are still there. */
    private void findBackups() {
        Backup b = new Backup(Files.backups());
        List<LocalDate> d = b.days();
        String newest = b.newest();
        main.post(() -> {
            backups = d;
            Book old = newest == null ? null : Book.load(newest);
            if (old != null && !(old.refuels.isEmpty() && old.trips.isEmpty()) && book.refuels.isEmpty() && book.trips.isEmpty())
                screens.ask("Your old data is still here", "A backup with " + old.refuels.size() + " refuels and " + old.trips.size() + " trips was found on this stereo.", "Bring it back", () -> use(old));
            if (!d.isEmpty()) { try { backedUp = d.get(0).atTime(LocalDateTime.ofInstant(Instant.ofEpochMilli(new File(Files.backups(), "punchplay-" + d.get(0) + ".backup").lastModified()), ZoneId.systemDefault()).toLocalTime()); } catch (RuntimeException e) { backedUp = d.get(0).atStartOfDay(); } }
            changed();
        });
    }

    private void use(Book b) { b.set("ready", true); book = b; trips = new TripLog(book); save(); plugIn(); say("Your data is back"); changed(); }

    void changed() { if (view != null) view.postInvalidate(); }
    @Override public void say(String s) { super.say(s); main.post(this::changed); }

    // ---- Once a second ----
    private void run() { if (!ticking && (service || top != null)) { ticking = true; main.post(tick); } }
    private final Runnable tick = new Runnable() { @Override public void run() { ticking = service || top != null; if (ticking) { second(); main.postDelayed(this, 1000); } } };

    private Location last, anchor;
    private double gpsKmh = Double.NaN, gpsKm, waitKm, waitLitres;
    private long fixAt = -99999, tickAt = -1, saveAt, weatherAt = -9999999, updateAt = -9999999, beepAt, pairAt;
    private boolean tooFast, alarm;

    void fix(Location l) {
        if (l.getTime() > MADE) gps = l.getTime() - SystemClock.elapsedRealtime();
        double s = last == null ? 0 : (l.getElapsedRealtimeNanos() - last.getElapsedRealtimeNanos()) / 1e9, m = last == null ? 0 : last.distanceTo(l);
        // A stereo whose GPS gives no speed: from the last position that counted.
        Location from = l.hasSpeed() || anchor == null ? last : anchor;
        if (from != null) {
            double fs = (l.getElapsedRealtimeNanos() - from.getElapsedRealtimeNanos()) / 1e9, km = Distance.km(fs, from.distanceTo(l), l.hasSpeed(), l.getSpeed(), l.getAccuracy());
            gpsKm += km;
            if (l.hasSpeed() || km > 0 || fs > Distance.PATIENCE) anchor = l;
        } else anchor = l;
        double v = Distance.kmh(s, m, l.hasSpeed(), l.getSpeed(), l.getAccuracy());
        if (!Double.isNaN(v)) gpsKmh = v;
        last = l;
        fixAt = SystemClock.elapsedRealtime();
        if (Math.abs(l.getLatitude() - prefs.getFloat("lat", 99)) > .02 || Math.abs(l.getLongitude() - prefs.getFloat("lon", 999)) > .02) prefs.edit().putFloat("lat", (float) l.getLatitude()).putFloat("lon", (float) l.getLongitude()).apply();
    }

    private void second() {
        long t = SystemClock.elapsedRealtime();
        long passed = tickAt < 0 ? 1000 : t - tickAt;
        tickAt = t;
        if (passed > AWAY && top != null) welcome(); // The stereo slept while the car was off.
        // Speed and distance: from the car itself if the plug tells, else from GPS
        Car obd = car;
        double own = obd == null ? Double.NaN : obd.now(Pid.SPEED), km = gpsKm;
        gpsKm = 0;
        if (!Double.isNaN(own)) { kmh = own; km = own * Math.min(passed, 5000) / 3600000.0; } else kmh = t - fixAt < 5000 ? gpsKmh : Double.NaN;
        double l = link == null ? Double.NaN : link.take();
        if (obd != null) screens.note(obd.litresPerHour());
        driving = guard.tick(t, kmh);
        if (clockSet()) {
            if (trips.tick(now(), t, kmh, km + waitKm, Double.isNaN(l) && waitLitres > 0 ? waitLitres : l + waitLitres)) { save(); backup(false); } // The day's backup then has this trip as well.
            waitKm = waitLitres = 0;
            if (t - saveAt > (driving ? 20000 : 60000)) { save(); daily(); }
        } else { waitKm += km; if (!Double.isNaN(l)) waitLitres += l; }
        if (pairing && digits == null && t - pairAt > 300000) pairing = false; // Not open for ever.
        // Too fast, a break, day or night
        int limit = limit();
        boolean over = limit > 0 && kmh > limit;
        boolean now100 = tooFast(alarm);
        if (limit > 0 && now100 && (!alarm || t - beepAt > 6000)) {
            beepAt = t;
            alarm();
            if (!alarm && top == null) notice(3, "speed", "Speed warning", "Slow down", "You are driving at " + Math.round(kmh) + " km/h", 8000);
        } else if (over && (!tooFast || t - beepAt > 15000)) { beepAt = t; beep(); }
        tooFast = over;
        alarm = now100;
        if (pause.tick(t, kmh >= 3) && book.is("break", true)) takeBreak(pause.minutes() / 60);
        double lat = prefs.getFloat("lat", 99), lon = prefs.getFloat("lon", 999);
        int hour = now().getHour();
        night = lat > 90 ? hour < 7 || hour >= 18 : !Sky.isDay(millis(), lat, lon);
        AudioManager a = c.getSystemService(AudioManager.class);
        muted = a.isStreamMute(AudioManager.STREAM_MUSIC);
        if (!media.allowed && a.isMusicActive() != playing) heard(); // Nobody tells us when the music starts or stops.
        // The internet, now and then
        if (t - weatherAt > 30 * 60000 && lat < 90 && online()) { weatherAt = t; fetchWeather(lat, lon, false); }
        if (t - updateAt > 60 * 60000 && online() && clockSet() && millis() - prefs.getLong("looked", 0) > 86400000L) { updateAt = t; findUpdates(false); findGood(); }
        if (screens.atHome()) changed();
    }

    private void takeBreak(long hours) {
        if (top != null) { screens.takeBreak(hours); beep(); changed(); return; }
        // A map is in front: a short notice above it, and the map stays.
        notice(2, "break", "Break reminder", "Time for a break", "You have been driving for " + hours + " hours", 60000);
    }

    private void notice(int id, String channel, String name, String title, String text, long shown) {
        NotificationManager n = c.getSystemService(NotificationManager.class);
        n.createNotificationChannel(new NotificationChannel(channel, name, NotificationManager.IMPORTANCE_HIGH));
        n.notify(id, new Notification.Builder(c, channel).setSmallIcon(R.drawable.ic_note).setContentTitle(title).setContentText(text).setTimeoutAfter(shown).setAutoCancel(true).build());
    }

    private void beep() { sound(ToneGenerator.TONE_PROP_BEEP2, 400, 80); }
    /** Three beeps, louder than the usual one. */
    private void alarm() { sound(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 800, 100); }
    private void sound(int tone, int length, int loud) {
        disk.execute(() -> {
            try { ToneGenerator g = new ToneGenerator(AudioManager.STREAM_MUSIC, loud); g.startTone(tone, length); SystemClock.sleep(length + 100); g.release(); } catch (RuntimeException e) { /* No free sound channel. */ }
        });
    }

    // ---- Keeping ----
    private void save() {
        saveAt = SystemClock.elapsedRealtime();
        trips.keep(now());
        String s = book.save();
        long alive = clockSet() ? millis() : 0;
        disk.execute(() -> {
            try { Files.write(file, s); } catch (IOException e) { say("The stereo's storage is full"); }
            if (alive > 0) prefs.edit().putLong("alive", alive).apply();
        });
    }

    private void daily() {
        LocalDate d = now().toLocalDate();
        if (storage && !d.equals(backedUp == null ? null : backedUp.toLocalDate())) backup(false);
    }

    private void backup(boolean asked) {
        if (!storage) { if (asked) go(Do.ALLOW_STORAGE); return; }
        if (!clockSet()) { if (asked) say("The stereo's clock isn't set yet"); return; }
        trips.keep(now());
        String s = book.save();
        LocalDateTime at = now();
        disk.execute(() -> {
            Backup b = new Backup(Files.backups());
            try {
                b.save(s, at.toLocalDate());
                List<LocalDate> d = b.days();
                main.post(() -> { backups = d; backedUp = at; if (asked) say("Backed up"); changed(); });
            } catch (IOException e) { say("The backup failed. Is the storage full?"); }
        });
    }

    private void restore(String day) {
        String mine = book.save();
        disk.execute(() -> {
            String s = new Backup(Files.backups()).load(LocalDate.parse(day));
            Book b = Book.load(s);
            if (b == null) { say("This backup is damaged. Nothing was changed"); return; }
            try { Files.write(new File(Files.backups(), "before-restore.txt"), mine); } catch (IOException e) { say("No space to save what you have now. Nothing was changed"); return; }
            main.post(() -> use(b));
        });
    }

    private void usb() {
        String b = book.save(), r = book.refuelsTable(), t = book.tripsTable(), d = now().toLocalDate().toString();
        if (!storage) { go(Do.ALLOW_STORAGE); return; }
        disk.execute(() -> { try { say(Files.toUsb(c, b, r, t, d) ? "Copied to the USB stick, folder PunchPlay" : "No USB stick found that can be written to"); } catch (IOException e) { say("Couldn't copy to the USB stick"); } });
    }

    // ---- The car's picture ----
    private volatile Bitmap car1;
    Bitmap car() { return car1; }
    private void firstCar() {
        File f = Files.carPhoto(c);
        if (!f.isFile()) try (InputStream in = c.getAssets().open("car.png")) { Files.copy(in, f); } catch (IOException e) { /* The public version comes without a picture. */ }
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(f.getPath(), o);
        o.inSampleSize = Math.max(1, Math.max(o.outWidth, o.outHeight) / 960);
        o.inJustDecodeBounds = false;
        car1 = f.isFile() ? BitmapFactory.decodeFile(f.getPath(), o) : null;
        main.post(this::changed);
    }

    // ---- Apps ----
    private void findApps() {
        List<AppItem> l = finder.list();
        java.util.Set<String> p = finder.packages();
        main.post(() -> { apps = l; have = p; findAuto(); countUpdates(); });
    }
    /** Which app shows the phone's Android Auto, if any. */
    private void findAuto() {
        String id = finder.slot(AUTO, book.get("app " + AUTO, ""));
        auto = null;
        for (AppItem a : apps) if (a.id.equals(id)) auto = a.name;
        changed();
    }

    /** Fetches a recommended app from its maker and lets Android install it. */
    /** The newest version of each recommended app, as its maker names it on GitHub. */
    private final java.util.Map<String, String> tags = new java.util.concurrent.ConcurrentHashMap<>();
    private long goodAt = -9999999;
    private void findGood() {
        if (!online() || SystemClock.elapsedRealtime() - goodAt < 3600000) return;
        goodAt = SystemClock.elapsedRealtime();
        java.util.Set<String> here = have;
        net.execute(() -> {
            for (Good g : Good.values()) if (here.contains(g.id)) try { tags.put(g.id, Updater.tag(g)); } catch (IOException | RuntimeException e) { /* Next time. */ }
            main.post(this::countUpdates);
        });
    }
    private void get(Good g) {
        if (getting.containsKey(g.id)) return;
        if (!online()) { say("This needs internet, for example your phone's hotspot"); return; }
        getting.put(g.id, 0);
        net.execute(() -> {
            try { Installer.install(c, Updater.newest(g), g.signer, Updater.Answer.class, n -> { getting.put(g.id, Math.min(99, n)); main.post(this::changed); }); }
            catch (IOException | RuntimeException e) { say("Signed by someone else".equals(e.getMessage()) ? "This file isn't from the maker, so it wasn't installed" : g.title + " couldn't be fetched. Try again later"); }
            getting.remove(g.id);
            main.post(this::changed);
        });
    }

    // ---- Music ----
    private void heard() {
        MediaController m = media.allowed ? media.current() : null;
        song = Media.title(m);
        playing = m != null ? Media.playing(m) : c.getSystemService(AudioManager.class).isMusicActive();
        String from = m == null ? "" : finder.name(m.getPackageName());
        player = m != null && m.getPackageName().toLowerCase(Locale.ROOT).contains("bluetooth") && phone != null ? phone : from;
        changed();
    }

    private void sound(boolean on) {
        AudioManager a = c.getSystemService(AudioManager.class);
        a.adjustStreamVolume(AudioManager.STREAM_MUSIC, on ? AudioManager.ADJUST_UNMUTE : AudioManager.ADJUST_MUTE, 0);
        muted = a.isStreamMute(AudioManager.STREAM_MUSIC);
        prefs.edit().putBoolean("muted", muted).apply();
    }

    // ---- PunchPlay on the phone ----
    /** Runs it on the main thread, where the book is, and waits for it. */
    <T> T onMain(java.util.concurrent.Callable<T> what) throws IOException {
        java.util.concurrent.FutureTask<T> f = new java.util.concurrent.FutureTask<>(what);
        main.post(f);
        try { return f.get(20, java.util.concurrent.TimeUnit.SECONDS); } catch (Exception e) { throw new IOException(e); }
    }
    /** Takes in what the phone has and gives back everything. */
    String merge(String text) throws IOException {
        Book b = Book.load(text);
        if (b == null) throw new IOException("Not a book");
        int news = book.merge(b, trips.now());
        save();
        if (news > 0) { backup(false); say(news == 1 ? "1 change from your phone" : news + " changes from your phone"); }
        changed();
        return book.share();
    }

    // ---- The phone's Bluetooth ----
    @SuppressLint("MissingPermission")
    private void listen() {
        IntentFilter f = new IntentFilter(BluetoothDevice.ACTION_ACL_CONNECTED);
        f.addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED);
        f.addAction(Intent.ACTION_SHUTDOWN);
        f.addAction(Intent.ACTION_POWER_DISCONNECTED);
        c.registerReceiver(new BroadcastReceiver() {
            @Override public void onReceive(Context x, Intent i) {
                String a = String.valueOf(i.getAction());
                if (a.equals(Intent.ACTION_SHUTDOWN) || a.equals(Intent.ACTION_POWER_DISCONNECTED)) { save(); takePhone(); return; }
                BluetoothDevice d = i.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
                if (d == null || !isPhone(d)) return;
                if (a.equals(BluetoothDevice.ACTION_ACL_CONNECTED)) phone = name(d); else if (name(d).equals(phone)) phone = null;
                heard();
            }
        }, f);
        IntentFilter p = new IntentFilter(Intent.ACTION_PACKAGE_ADDED);
        p.addAction(Intent.ACTION_PACKAGE_REMOVED);
        p.addDataScheme("package");
        c.registerReceiver(new BroadcastReceiver() { @Override public void onReceive(Context x, Intent i) { disk.execute(Live.this::findApps); } }, p);
        // Open Headunit tells every app when a phone connects. Another app could pretend to be it, so this only lights the button.
        // The idea and the names come from Car Home 1.3.0 (MIT licence, see NOTICE).
        BroadcastReceiver phoneAuto = new BroadcastReceiver() { @Override public void onReceive(Context x, Intent i) { String t = null; try { t = i.getStringExtra("state"); } catch (RuntimeException e) { /* Not from it. */ } autoLive = "connected".equals(t) || "projecting".equals(t); changed(); } };
        IntentFilter a = new IntentFilter(Good.HEADUNIT.id + ".SESSION_STATE");
        if (Build.VERSION.SDK_INT >= 33) c.registerReceiver(phoneAuto, a, Context.RECEIVER_EXPORTED); else c.registerReceiver(phoneAuto, a);
        BluetoothAdapter b = BluetoothAdapter.getDefaultAdapter();
        if (b == null) return;
        BluetoothProfile.ServiceListener s = new BluetoothProfile.ServiceListener() {
            @Override public void onServiceConnected(int k, BluetoothProfile q) {
                try { for (BluetoothDevice d : q.getConnectedDevices()) if (isPhone(d)) phone = name(d); } catch (RuntimeException e) { /* Not allowed. */ }
                b.closeProfileProxy(k, q);
                main.post(Live.this::heard);
            }
            @Override public void onServiceDisconnected(int k) {}
        };
        // Music from a phone, and calls: numbers Android has always used, though it doesn't name them for apps.
        for (int k : new int[] {11, 16}) try { b.getProfileProxy(c, s, k); } catch (RuntimeException e) { /* This stereo has its own way. */ }
    }

    @SuppressLint("MissingPermission")
    private static String name(BluetoothDevice d) { String n = null; try { n = d.getName(); } catch (RuntimeException e) { /* Not allowed. */ } return n == null || n.isEmpty() ? "Phone" : n; }
    @SuppressLint("MissingPermission")
    private boolean isPhone(BluetoothDevice d) {
        if (d.getAddress().equals(book.get("plug", ""))) return false;
        try { BluetoothClass k = d.getBluetoothClass(); return k == null || k.getMajorDeviceClass() == BluetoothClass.Device.Major.PHONE; } catch (RuntimeException e) { return true; }
    }

    private void takePhone() { if (phone != null && top != null && !driving && book.is("take phone", true)) { screens.takePhone(); beep(); changed(); } }

    // ---- The OBD plug ----
    private ObdLink link;
    private void plugIn() {
        if (link != null) link.end();
        link = null;
        car = null;
        plug = NO_PLUG;
        plugName = book.get("plug name", "");
        String address = book.get("plug", "");
        if (address.isEmpty()) { changed(); return; }
        plug = CONNECTING;
        ObdLink[] me = new ObdLink[1];
        me[0] = link = new ObdLink(address, new ObdLink.News() {
            private void on(Runnable r) { main.post(() -> { if (link == me[0]) { r.run(); Live.this.changed(); } }); }
            @Override public void changed(int state, String note, Car k) { on(() -> { plug = state; plugNote = note; car = k; if (state != READY) checking = false; }); }
            @Override public void checked(Health h) {
                on(() -> {
                    checking = false;
                    if (h == null) { say("The car didn't answer. Try again"); return; }
                    health = h;
                    healthAt = now();
                    book.checkups.put(healthAt.withNano(0), h.toLookAt() == 0 ? "All good" : h.toLookAt() + " to look at: " + String.join(", ", h.codes) + (h.codes.isEmpty() ? h.lines.get(0).title : ""));
                    while (book.checkups.size() > 200) book.checkups.pollFirstEntry();
                    save();
                });
            }
            @Override public void ignitionOff() { on(() -> { save(); takePhone(); }); }
        });
        link.start();
        changed();
    }

    @SuppressLint("MissingPermission")
    private void listPaired() {
        paired.clear();
        BluetoothAdapter b = BluetoothAdapter.getDefaultAdapter();
        try { if (b != null && b.isEnabled()) for (BluetoothDevice d : b.getBondedDevices()) paired.add(new String[] {d.getAddress(), name(d)}); } catch (RuntimeException e) { /* Not allowed. */ }
        // Plugs first.
        paired.sort((x, y) -> Boolean.compare(!looksLikePlug(x[1]), !looksLikePlug(y[1])));
    }
    private static boolean looksLikePlug(String n) { return n.toLowerCase(Locale.ROOT).matches(".*(obd|elm|vlink|v-link|icar|viecar|car ?scan).*"); }

    // ---- The internet ----
    private boolean online() { return Net.on(c); }

    private void weather(String s) {
        if (s.isEmpty()) return;
        try { WeatherFetch w = WeatherFetch.read(s); temp = w.temp; sky = w.sky; air = w.air; skyIcon = w.icon; hours.clear(); hours.addAll(w.hours); } catch (org.json.JSONException | RuntimeException e) { /* Fetched again soon. */ }
        changed();
    }
    private void fetchWeather(double lat, double lon, boolean asked) {
        net.execute(() -> {
            try { String s = WeatherFetch.fetch(lat, lon); prefs.edit().putString("weather", s).apply(); main.post(() -> weather(s)); }
            catch (IOException | org.json.JSONException | RuntimeException e) { main.post(() -> weatherAt = SystemClock.elapsedRealtime() - 27 * 60000); if (asked) say("Couldn't get the weather. Is the internet working?"); }
        });
    }

    private List<Updates.App> known = new ArrayList<>();
    private void findUpdates(boolean asked) {
        String owner = book.get("github", "suchinsuthar");
        if (asked) { updateNote = "Looking"; changed(); }
        net.execute(() -> {
            try {
                List<Updates.App> l = Updates.read(Net.get(Updates.list(owner), 100000), owner, Build.VERSION.SDK_INT);
                prefs.edit().putLong("looked", millis()).apply();
                main.post(() -> { known = l; updateNote = l.isEmpty() ? "No apps in the list yet" : ""; countUpdates(); });
            } catch (java.io.FileNotFoundException e) { main.post(() -> { updateNote = "Nothing has been published on GitHub yet"; changed(); });
            } catch (IOException | RuntimeException e) { main.post(() -> { updateNote = "No internet. Turn on the hotspot of your phone and try again"; changed(); }); }
        });
    }
    void countUpdates() {
        java.util.Set<String> behind = new java.util.HashSet<>();
        for (Good g : Good.values()) { String tag = tags.get(g.id); if (tag != null && Good.newer(tag, Installer.version(c, g.id))) behind.add(g.id); }
        old = behind;
        List<Update> out = new ArrayList<>();
        for (Updates.App a : known) {
            Update u = new Update();
            int have = Installer.number(c, a.id);
            u.app = a; u.name = a.name; u.version = a.version;
            u.now = have == 0 ? null : Installer.version(c, a.id);
            u.newer = have > 0 && a.number > have;
            out.add(u);
        }
        updates = out;
        changed();
    }
    private void update(String id) {
        for (Update u : updates) {
            if (!u.app.id.equals(id) || u.percent >= 0) continue;
            u.percent = 0;
            save();
            net.execute(() -> {
                try { Installer.install(c, u.app, null, Updater.Answer.class, n -> { u.percent = Math.min(99, n); main.post(this::changed); }); }
                catch (IOException | RuntimeException e) { say("Signed by someone else".equals(e.getMessage()) ? "This file isn't signed with your key, so it wasn't installed" : "The download failed. Try again"); }
                u.percent = -1;
                main.post(this::changed);
            });
        }
    }

    // ---- The voice ----
    private TextToSpeech voice;
    private void speak(boolean asked) {
        int h = now().getHour();
        String s = "Hi " + driver() + ". " + (h < 4 ? "Drive safely." : h < 12 ? "Good morning." : h < 17 ? "Good afternoon." : "Good evening.") + (screens.hello == null ? "" : " " + screens.hello + (screens.hello.matches(".*[.?!]") ? "" : "."));
        if (voice != null) { voice.speak(s, TextToSpeech.QUEUE_FLUSH, null, "hi"); return; }
        voice = new TextToSpeech(c, ok -> main.post(() -> {
            if (ok != TextToSpeech.SUCCESS || voice == null) { voice = null; if (asked) say("This stereo has no voice installed"); return; }
            // An Indian voice if there is one, else any English one, else whatever the stereo speaks.
            for (Locale l : new Locale[] {new Locale("en", "IN"), Locale.UK, Locale.US}) if (voice.setLanguage(l) >= TextToSpeech.LANG_AVAILABLE) break;
            if (voice.speak(s, TextToSpeech.QUEUE_FLUSH, null, "hi") != TextToSpeech.SUCCESS && asked) say("The stereo's voice doesn't work");
        }));
    }

    // ---- What the buttons do ----
    void show(Intent i, String otherwise) {
        try { if (top != null && (i.getFlags() & Intent.FLAG_ACTIVITY_NEW_TASK) == 0) top.startActivity(i); else c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (RuntimeException e) { say(otherwise); }
    }
    private void open(int slot) {
        // The radio button is for AMARadio. Until that is here it is offered, and the stereo's own radio still works.
        if (slot == RADIO && !driving && !have.contains(Good.AMARADIO.id) && !getting.containsKey(Good.AMARADIO.id) && book.get("app " + RADIO, "").isEmpty() && !book.is("own radio", false)) {
            screens.ask("Get AMARadio for this button?", "Free internet radio with over 700 Indian stations and no ads, 19 MB. The stereo's own FM radio needs no internet.", "Install", () -> go(Do.GET, Good.AMARADIO.id), "Use own radio", () -> { book.set("own radio", true); save(); open(RADIO); });
            return;
        }
        String id = finder.slot(slot, book.get("app " + slot, ""));
        if (id != null) show(Finder.intent(id), "This app doesn't open");
        else if (driving) say("No app chosen yet. Do it when you stop");
        else if (slot == AUTO) screens.autoPage();
        else screens.chooseApp(slot);
    }

    @Override public void go(Do what, String with) {
        switch (what) {
            case MAP: open(MAPS); break;
            case SEARCH: show(finder.search(with, book.get("app " + MAPS, "")), "No maps app found. Install one or choose it in Settings"); break;
            case OPEN: open(Integer.parseInt(with)); break;
            case LAUNCH: show(Finder.intent(with), "This app doesn't open"); break;
            case PREVIOUS: media.press(KeyEvent.KEYCODE_MEDIA_PREVIOUS); break;
            case PLAY: if (!media.press(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) && !music) main.postDelayed(() -> { if (!c.getSystemService(AudioManager.class).isMusicActive()) open(MUSIC); }, 1500); break;
            case NEXT: media.press(KeyEvent.KEYCODE_MEDIA_NEXT); break;
            case MUTE: sound(c.getSystemService(AudioManager.class).isStreamMute(AudioManager.STREAM_MUSIC)); break;
            case BLUETOOTH: { String id = finder.bluetooth(); show(id != null ? Finder.intent(id) : new Intent(Settings.ACTION_BLUETOOTH_SETTINGS), "This stereo hides its Bluetooth page"); break; }
            case WEATHER: {
                double lat = prefs.getFloat("lat", 99);
                if (!location) go(Do.ALLOW_LOCATION); else if (lat > 90) say("Waiting for the first GPS signal"); else if (!online()) say("The weather needs internet, for example your phone's hotspot"); else { say("Getting the weather"); fetchWeather(lat, prefs.getFloat("lon", 0), true); }
                break;
            }
            case ALLOW_LOCATION: if (top != null) top.requestPermissions(new String[] {Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, 1); break;
            case ALLOW_STORAGE: if (top != null) top.requestPermissions(new String[] {Manifest.permission.WRITE_EXTERNAL_STORAGE, Manifest.permission.READ_EXTERNAL_STORAGE}, 2); break;
            case ALLOW_MUSIC: show(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS), "This stereo hides the page for it. The buttons still work"); break;
            case SET_HOME: if (top == null || !HomeRole.ask(top)) say("Choose the home app in Android's settings"); break;
            case PLUG: { String[] p = with.split("\t"); book.set("plug", p[0]); book.set("plug name", p[1]); save(); plugIn(); break; }
            case UNPLUG: book.set("plug", (String) null); book.set("plug name", (String) null); save(); plugIn(); break;
            case PLUG_AGAIN: plugIn(); break;
            case CHECK: if (link != null && car != null) { checking = true; link.check(); } break;
            case LIST_PAIRED: listPaired(); break;
            case BT_SETTINGS: show(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS), "Pair it in the stereo's own Bluetooth page"); break;
            case BACKUP: backup(true); break;
            case RESTORE: restore(with); break;
            case USB: usb(); break;
            case FIND_UPDATES: if (online()) findUpdates(true); else { updateNote = "No internet. Turn on the hotspot of your phone and try again"; changed(); } break;
            case UPDATE: update(with); break;
            case SETTINGS: show(new Intent(Settings.ACTION_SETTINGS), "Android's settings don't open"); break;
            case SPEAK: if (book.is("voice", true)) speak(true); break;
            case CAR_PHOTO: if (!storage) { go(Do.ALLOW_STORAGE); break; } disk.execute(() -> { if (Files.loadCar(c)) { firstCar(); say("New car photo"); } else say("No car.png found on USB or in the folder PunchPlay"); }); break;
            case FIND_GOOD: findGood(); break;
            case GET: { Good g = Good.of(with); if (g == Good.AMARADIO) book.set("app " + RADIO, (String) null); if (g != null) get(g); break; }
            case OPEN_APP: { Intent i = finder.launch(with); if (i != null) show(i, "This app doesn't open"); break; }
            case PAIR: pairing = true; pairAt = SystemClock.elapsedRealtime(); phoneLink.listen(); break;
            case STOP_PAIRING: pairing = false; phoneLink.answer(false); break;
            case SAME: phoneLink.answer(true); break;
            case NOT_SAME: phoneLink.answer(false); break;
            case FORGET_PHONE: phoneLink.forget(with); break;
            case SAVED: save(); findAuto(); if (with.equals("refuel")) backup(false); break;
        }
        changed();
    }
}
