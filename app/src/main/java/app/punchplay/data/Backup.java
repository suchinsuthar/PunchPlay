package app.punchplay.data;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * One backup a day in the stereo's own storage, made at the first start of the day and brought up to date after each change.
 * Keeps the last 7 days and the first one of each of the last 12 months. A car cuts the power without warning, so a new file
 * only takes the old one's place once it is complete, and a damaged one is never restored.
 */
public final class Backup {
    static final int DAYS = 7, MONTHS = 12;
    private static final Pattern NAME = Pattern.compile("punchplay-(\\d{4}-\\d{2}-\\d{2})\\.backup");
    private static final String HEAD = "PUNCHPLAY-BACKUP 1 ";
    private final File folder;

    public Backup(File folder) { this.folder = folder; }

    public boolean due(LocalDate today) { return !file(today).isFile(); }

    private File file(LocalDate d) { return new File(folder, "punchplay-" + d + ".backup"); }

    /** Call it for the first start of the day and after a change. */
    public File save(String data, LocalDate today) throws IOException {
        if (!folder.isDirectory() && !folder.mkdirs()) throw new IOException("Can't make the backup folder");
        File part = new File(folder, "unfinished"), done = file(today);
        try (FileOutputStream out = new FileOutputStream(part)) {
            out.write((HEAD + sum(data) + "\n" + data).getBytes(StandardCharsets.UTF_8));
            out.getFD().sync();
        }
        if (read(part) == null) throw new IOException("The backup can't be read back");
        if (!part.renameTo(done)) { Files.deleteIfExists(done.toPath()); if (!part.renameTo(done)) throw new IOException("Can't finish the backup"); }
        tidy(today);
        return done;
    }

    /** Newest first. */
    public List<LocalDate> days() {
        List<LocalDate> out = new ArrayList<>();
        String[] names = folder.list();
        if (names != null) for (String n : names) { Matcher m = NAME.matcher(n); if (m.matches()) try { out.add(LocalDate.parse(m.group(1))); } catch (RuntimeException e) { /* Not one of ours. */ } }
        out.sort(Collections.reverseOrder());
        return out;
    }

    /** The data of that day, or null if it is damaged. */
    public String load(LocalDate day) { return read(file(day)); }

    /** The newest backup that is whole, or null. Offered after PunchPlay is installed again. */
    public String newest() {
        for (LocalDate d : days()) { String s = load(d); if (s != null) return s; }
        return null;
    }

    private void tidy(LocalDate today) {
        List<LocalDate> all = days();
        for (int i = 0; i < all.size(); i++) {
            LocalDate d = all.get(i);
            boolean firstOfMonth = i == all.size() - 1 || all.get(i + 1).getMonthValue() != d.getMonthValue() || all.get(i + 1).getYear() != d.getYear();
            if (i < DAYS || firstOfMonth && d.isAfter(today.minusMonths(MONTHS))) continue;
            file(d).delete();
        }
    }

    private static String read(File f) {
        try {
            String s = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
            return s.startsWith(HEAD) ? inside(s) : null;
        } catch (IOException e) { return null; }
    }

    /** What is in a file: one of the daily backups, or a plain copy from the USB stick. Null if it is damaged. */
    public static String inside(String s) {
        if (!s.startsWith(HEAD)) return s;
        int end = s.indexOf('\n');
        if (end < 0) return null;
        String data = s.substring(end + 1);
        return s.substring(HEAD.length(), end).equals(sum(data)) ? data : null;
    }

    private static String sum(String data) {
        try {
            StringBuilder s = new StringBuilder();
            for (byte b : MessageDigest.getInstance("SHA-256").digest(data.getBytes(StandardCharsets.UTF_8))) s.append(String.format("%02x", b));
            return s.toString();
        } catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
}
