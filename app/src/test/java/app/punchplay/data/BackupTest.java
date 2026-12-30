package app.punchplay.data;

import static org.junit.Assert.*;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDate;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class BackupTest {
    @Rule public final TemporaryFolder t = new TemporaryFolder();
    private final LocalDate day = LocalDate.of(2026, 12, 30);
    private File folder() { return new File(t.getRoot(), "PunchPlay/Backup"); }

    @Test public void onceADayAndBackAgain() throws IOException {
        Backup b = new Backup(folder());
        assertTrue(b.due(day));
        b.save("{\"name\":\"Sachin ₹\"}", day);
        assertFalse(b.due(day));
        assertTrue(b.due(day.plusDays(1)));
        b.save("{\"later\":1}", day); // After a refuel: the same day's file is brought up to date.
        assertEquals(1, b.days().size());
        assertEquals("{\"later\":1}", new Backup(folder()).newest()); // As after installing again.
    }

    @Test public void keepsAWeekAndTheFirstOfEachMonth() throws IOException {
        Backup b = new Backup(folder());
        for (LocalDate d = LocalDate.of(2025, 10, 5); !d.isAfter(day); d = d.plusDays(1)) b.save("day " + d, d);
        assertEquals(day, b.days().get(0));
        assertEquals(LocalDate.of(2026, 12, 24), b.days().get(6));
        assertEquals(LocalDate.of(2026, 12, 1), b.days().get(7));
        assertEquals(LocalDate.of(2026, 11, 1), b.days().get(8));
        assertEquals(7 + 12, b.days().size());
        assertEquals("day 2026-11-01", b.load(LocalDate.of(2026, 11, 1)));
    }

    @Test public void powerCutWhileSaving() throws IOException {
        Backup b = new Backup(folder());
        b.save("yesterday", day.minusDays(1));
        Files.write(new File(folder(), "unfinished").toPath(), "PUNCHPLAY-BACKUP 1 ab".getBytes(StandardCharsets.UTF_8));
        assertEquals("yesterday", b.newest());
        assertTrue(b.due(day));
        File today = b.save("today", day);
        byte[] cut = Files.readAllBytes(today.toPath());
        Files.write(today.toPath(), java.util.Arrays.copyOf(cut, cut.length - 2)); // Damaged storage.
        assertNull(b.load(day));
        assertEquals("yesterday", b.newest());
    }
}
