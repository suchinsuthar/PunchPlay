package app.punchplay.data;

import java.io.IOException;
import java.util.regex.Pattern;

/**
 * Free, open-source apps that suit a car stereo. PunchPlay fetches the newest release from the maker's own GitHub project.
 * A file is only installed if it is signed with the key written here, read from the makers' releases on 30 December 2026.
 */
public enum Good {
    NEWPIPE("org.schabi.newpipe", "NewPipe", "Plays YouTube videos, without an account", 17, "TeamNewPipe/NewPipe", "NewPipe_v[\\d.]+\\.apk", "cb84069bd68116bafae5ee4ee5b08a567aa6d898404e7cb12f9e756df5cf5cab"),
    METROLIST("com.metrolist.music", "Metrolist", "Plays songs from YouTube Music", 17, "MetrolistGroup/Metrolist", "Metrolist\\.apk", "e32c4f2efd7ee9548faee22e45a60425f7728a55a610fd5e8ab9364f74b7bcc9"),
    AUXIO("org.oxycblt.auxio", "Auxio", "Plays songs saved on the stereo", 11, "OxygenCobalt/Auxio", "Auxio_v[\\d.]+\\.apk", "da84e2534c1acc0b6e4f57dedb640d4dc893f5bf4137a2e1ecba87adf825ba44"),
    AMARADIO("com.ounben.amaradio", "AMARadio", "Internet radio, over 700 Indian stations", 19, "ounben/AMARadio", "AMARadio_[\\d.]+_foss\\.apk", "11f88adfee8f90872d6b580a05a9eecea9e6fe6419374c00be4ada476fdc7162"),
    HEADUNIT("com.andrerinas.headunitrevived", "Open Headunit", "Android Auto from an Android phone", 23, "andreknieriem/open-headunit", "com\\.andrerinas\\.headunitrevived_[\\d.]+\\.apk", "615bc3c7a74839918d01517e49397f503a5473f89266af55a26d485c1e86155d");

    public final String id, title, what, repo, signer;
    public final int mb;
    private final Pattern file;

    Good(String id, String title, String what, int mb, String repo, String file, String signer) { this.id = id; this.title = title; this.what = what; this.mb = mb; this.repo = repo; this.file = Pattern.compile(file); this.signer = signer; }

    /** GitHub's own answer about the newest release. */
    public String latest() { return "https://api.github.com/repos/" + repo + "/releases/latest"; }
    public boolean isFile(String name) { return file.matcher(name).matches(); }

    /** digest: as GitHub gives it, "sha256:" and the sum. */
    public Updates.App release(String url, long size, String digest) throws IOException {
        if (!url.startsWith("https://github.com/" + repo + "/releases/download/")) throw new IOException("Not from the maker's project");
        if (digest == null || !digest.matches("sha256:[0-9a-f]{64}") || size <= 0 || size > 200_000_000) throw new IOException("No sum to check the file with");
        return new Updates.App(new String[] {id, title, "1", "", "1", url, String.valueOf(size), digest.substring(7)});
    }

    public static Good of(String id) { for (Good g : values()) if (g.id.equals(id)) return g; return null; }
}
