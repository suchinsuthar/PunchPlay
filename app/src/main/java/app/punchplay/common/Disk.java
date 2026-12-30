package app.punchplay.common;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** Small files of text. */
public final class Disk {
    private Disk() {}
    /** A new file only takes the old one's place once it is complete: a car cuts the power without warning. */
    public static void write(File f, String text) throws IOException {
        File part = new File(f.getPath() + ".part");
        try (FileOutputStream out = new FileOutputStream(part)) { out.write(text.getBytes(StandardCharsets.UTF_8)); out.getFD().sync(); }
        if (!part.renameTo(f)) throw new IOException("Can't replace " + f.getName());
    }
    public static String read(File f) { try { return new String(java.nio.file.Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8); } catch (IOException e) { return null; } }
}
