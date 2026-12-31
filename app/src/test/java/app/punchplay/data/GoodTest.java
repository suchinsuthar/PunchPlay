package app.punchplay.data;

import static org.junit.Assert.*;
import org.junit.Test;

public class GoodTest {
    /** File names as they were in the releases of 30 December 2026. */
    private static final String[] FILES = {"PipePipe_5.7.1-arm64-v8a-release.apk", "PipePipe_5.7.1-armeabi-v7a-release.apk", "PipePipe_5.7.1-x86-release.apk", "PipePipe_5.7.1-x86_64-release.apk", "Metrolist-foss.apk", "Metrolist.apk", "Metrolist.ipa", "metrolist-desktop-linux-x64-14.2.1.AppImage", "Auxio_v4.1.5.apk", "AMARadio_1.62_foss.apk", "AMARadio_1.62_play.apk", "com.andrerinas.headunitrevived_4.2.3.apk", "com.andrerinas.headunitrevived_4.2.3_debug.apk"};
    private static final String SUM = "sha256:" + new String(new char[64]).replace('\0', 'a');

    @Test public void picksOneFileForEachApp() {
        String[] want = {"PipePipe_5.7.1-armeabi-v7a-release.apk", "Metrolist.apk", "Auxio_v4.1.5.apk", "AMARadio_1.62_foss.apk", "com.andrerinas.headunitrevived_4.2.3.apk"};
        for (Good g : Good.values()) {
            int n = 0;
            for (String f : FILES) if (g.isFile(f, "armeabi-v7a")) { n++; assertEquals(want[g.ordinal()], f); }
            assertEquals(g.title, 1, n);
            assertTrue(g.signer.matches("[0-9a-f]{64}"));
            assertSame(g, Good.of(g.id));
        }
        assertNull(Good.of("com.someone.else"));
        assertTrue("the right one for another processor", Good.PIPEPIPE.isFile("PipePipe_5.7.1-arm64-v8a-release.apk", "arm64-v8a"));
        assertFalse(Good.PIPEPIPE.isFile("PipePipe_5.7.1-x86_64-release.apk", "x86"));
    }

    @Test public void knowsANewerVersion() {
        assertTrue(Good.newer("v5.7.2", "5.7.1"));
        assertTrue(Good.newer("v.4.10.0", "4.9.3"));
        assertTrue(Good.newer("6.0", "5.7.1"));
        assertFalse(Good.newer("v5.7.1", "5.7.1"));
        assertFalse(Good.newer("v5.7", "5.7.0"));
        assertFalse(Good.newer("v5.6.2", "5.7.1"));
        assertFalse("14.2.1-foss is the same", Good.newer("v14.2.1", "14.2.1-foss"));
        assertFalse(Good.newer("nightly", "5.7.1"));
        assertFalse(Good.newer("v5.7.1", null));
    }

    @Test public void onlyFromTheMakersProjectAndOnlyWithASum() throws Exception {
        String url = "https://github.com/OxygenCobalt/Auxio/releases/download/v4.1.5/Auxio_v4.1.5.apk";
        assertEquals("org.oxycblt.auxio", Good.AUXIO.release(url, 11149659, SUM).id);
        refuse(url.replace("OxygenCobalt", "someone"), 11149659, SUM);
        refuse(url.replace("https", "http"), 11149659, SUM);
        refuse(url, 11149659, "");
        refuse(url, 11149659, null);
        refuse(url, 0, SUM);
        refuse(url, 900_000_000, SUM);
    }
    private static void refuse(String url, long size, String sum) { try { Good.AUXIO.release(url, size, sum); fail(url + size + sum); } catch (java.io.IOException e) { /* As it should. */ } }
}
