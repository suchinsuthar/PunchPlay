package app.punchplay.stereo;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Environment;
import android.os.storage.StorageManager;
import android.os.storage.StorageVolume;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Where things are kept: the stereo's own storage, and a USB stick if there is one. */
final class Files {
    private Files() {}

    static boolean allowed(Context c) { return c.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED; }

    /** Stays when PunchPlay is removed, so the backups can be found again. */
    @SuppressWarnings("deprecation")
    static File shared() { return new File(Environment.getExternalStorageDirectory(), "PunchPlay"); }
    static File backups() { return new File(shared(), "Backups"); }

    /** A new file only takes the old one's place once it is complete: a car cuts the power without warning. */
    static void write(File f, String text) throws IOException {
        File part = new File(f.getPath() + ".part");
        try (FileOutputStream out = new FileOutputStream(part)) { out.write(text.getBytes(StandardCharsets.UTF_8)); out.getFD().sync(); }
        if (!part.renameTo(f)) throw new IOException("Can't replace " + f.getName());
    }
    static String read(File f) { try { return new String(java.nio.file.Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8); } catch (IOException e) { return null; } }

    static void copy(InputStream in, File to) throws IOException {
        File part = new File(to.getPath() + ".part");
        try (InputStream i = in; OutputStream out = new FileOutputStream(part)) { byte[] b = new byte[65536]; for (int n; (n = i.read(b)) > 0; ) out.write(b, 0, n); }
        if (!part.renameTo(to)) throw new IOException("Can't replace " + to.getName());
    }

    /** Every USB stick or card that can be written to. Stereos put them in many places. */
    @SuppressWarnings("deprecation")
    @SuppressLint("DiscouragedPrivateApi")
    private static List<File> sticks(Context c) {
        Set<File> maybe = new LinkedHashSet<>();
        for (StorageVolume v : c.getSystemService(StorageManager.class).getStorageVolumes()) {
            if (v.isPrimary() || !Environment.MEDIA_MOUNTED.equals(v.getState())) continue;
            try { maybe.add(new File((String) StorageVolume.class.getMethod("getPath").invoke(v))); } catch (ReflectiveOperationException | RuntimeException e) { /* Then by its place, below. */ }
        }
        for (String dir : new String[] {"/storage", "/mnt", "/mnt/media_rw", "/mnt/usb"}) {
            File[] in = new File(dir).listFiles();
            if (in != null) for (File f : in) if (f.isDirectory() && (dir.equals("/storage") ? !f.getName().matches("emulated|self") : f.getName().toLowerCase(java.util.Locale.ROOT).contains("usb") || dir.length() > 5)) maybe.add(f);
        }
        // Newer Android lets an app write only into a folder of its own on the stick.
        for (File f : c.getExternalFilesDirs(null)) if (f != null && !f.getPath().startsWith(Environment.getExternalStorageDirectory().getPath())) maybe.add(f);
        List<File> out = new ArrayList<>();
        for (File f : maybe) if (f.isDirectory() && f.canRead()) out.add(f);
        return out;
    }

    /** Copies the backup and the tables. Returns false if there is no stick. */
    static boolean toUsb(Context c, String backup, String refuels, String trips, String day) throws IOException {
        for (File s : sticks(c)) {
            File to = new File(s, "PunchPlay");
            if (!to.isDirectory() && !to.mkdirs()) continue;
            try {
                write(new File(to, "punchplay-" + day + ".txt"), backup);
                write(new File(to, "refuels.csv"), refuels);
                write(new File(to, "trips.csv"), trips);
                return true;
            } catch (IOException e) { /* Read only: try the next. */ }
        }
        return false;
    }

    static File carPhoto(Context c) { return new File(c.getFilesDir(), "car.png"); }
    /** Looks for car.png or punch.png in the PunchPlay folder and on a USB stick. */
    static boolean loadCar(Context c) {
        List<File> where = new ArrayList<>();
        where.add(shared());
        for (File s : sticks(c)) { where.add(s); where.add(new File(s, "PunchPlay")); }
        for (File d : where) for (String n : new String[] {"car.png", "punch.png", "Car.png", "Punch.png"}) {
            File f = new File(d, n);
            if (!f.isFile() || !f.canRead()) continue;
            try { copy(new FileInputStream(f), carPhoto(c)); return true; } catch (IOException e) { /* Try the next. */ }
        }
        return false;
    }
}
