package app.punchplay.stereo;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import app.punchplay.ui.Model;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * Finds the apps on this stereo. Makers name their own differently, but nearly always with one of these words.
 * The idea and most names are from Car Home 1.3.0 (MIT licence, see NOTICE).
 */
final class Finder {
    private static final String[][] FIRST = {
        {}, {"com.ounben.amaradio", "com.ryolite.rydio"}, {"InfinityLoop1309.NewPipeEnhanced", "com.google.android.youtube", "org.schabi.newpipe", "org.videolan.vlc"},
        {"com.spotify.music", "com.google.android.apps.youtube.music", "com.jio.media.jiobeats", "com.gaana", "com.metrolist.music", "org.oxycblt.auxio"},
        {"com.google.android.apps.maps", "com.google.android.apps.mapslite", "com.waze", "com.mmi.maps", "app.organicmaps", "net.osmand", "net.osmand.plus"},
        {"com.andrerinas.headunitrevived"},
    };
    private static final Pattern[] LIKE = {Pattern.compile("btphone|bt_phone|btdial|dialer|\\.phone|bluetooth|\\.bt(\\.|$)"), Pattern.compile("radio|\\.fm(\\.|$)"), Pattern.compile("video"), Pattern.compile("music"), Pattern.compile("maps|navi"), Pattern.compile("zlink|z_link|tlink|t_link|autokit|easyconn|carlink|zjinnova|phonemirror|androidauto|carplay|carbit|speedplay|headunit")};
    private static final Pattern BLUETOOTH = Pattern.compile("bluetooth|\\.bt\\.|btmusic|btset"), BT_PHONE = Pattern.compile("btphone|bt_phone");
    private final Context c;
    final Map<String, Bitmap> icons = new ConcurrentHashMap<>();
    Finder(Context c) { this.c = c; }

    private List<ResolveInfo> all() {
        List<ResolveInfo> out = new ArrayList<>(c.getPackageManager().queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0));
        out.removeIf(r -> r.activityInfo.packageName.equals(c.getPackageName()));
        return out;
    }
    private static String id(ResolveInfo r) { return new ComponentName(r.activityInfo.packageName, r.activityInfo.name).flattenToString(); }
    static Intent intent(String id) { return new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(ComponentName.unflattenFromString(id)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED); }

    /** Slow with many apps: not for the main thread. */
    List<Model.AppItem> list() {
        PackageManager pm = c.getPackageManager();
        List<Model.AppItem> out = new ArrayList<>();
        for (ResolveInfo r : all()) {
            Model.AppItem a = new Model.AppItem(id(r), String.valueOf(r.loadLabel(pm)));
            if (!icons.containsKey(a.id)) {
                try {
                    Drawable d = r.loadIcon(pm);
                    Bitmap b = Bitmap.createBitmap(144, 144, Bitmap.Config.ARGB_8888);
                    d.setBounds(0, 0, 144, 144);
                    d.draw(new Canvas(b));
                    icons.put(a.id, b);
                } catch (RuntimeException e) { /* A broken icon: the name is enough. */ }
            }
            out.add(a);
        }
        out.sort((a, b) -> a.name.compareToIgnoreCase(b.name));
        return out;
    }

    String name(String pkg) { try { return String.valueOf(c.getPackageManager().getApplicationLabel(c.getPackageManager().getApplicationInfo(pkg, 0))); } catch (PackageManager.NameNotFoundException e) { return ""; } }

    /** The driver's choice, else a likely one, else null. */
    String slot(int slot, String chosen) {
        List<ResolveInfo> all = all();
        for (ResolveInfo r : all) if (id(r).equals(chosen)) return chosen;
        for (String p : FIRST[slot]) for (ResolveInfo r : all) if (r.activityInfo.packageName.equals(p)) return id(r);
        return like(LIKE[slot], all);
    }
    private String like(Pattern p, List<ResolveInfo> all) {
        for (ResolveInfo r : all) if (p.matcher((r.activityInfo.packageName + "." + r.activityInfo.name).toLowerCase(Locale.ROOT)).find()) return id(r);
        return null;
    }
    java.util.Set<String> packages() { java.util.Set<String> s = new java.util.HashSet<>(); for (ResolveInfo r : all()) s.add(r.activityInfo.packageName); return s; }
    Intent launch(String pkg) { for (ResolveInfo r : all()) if (r.activityInfo.packageName.equals(pkg)) return intent(id(r)); return null; }
    String bluetooth() { List<ResolveInfo> all = all(); String b = like(BLUETOOTH, all); return b != null ? b : like(BT_PHONE, all); }

    Intent search(String what, String chosenMap) {
        Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(what))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        String m = slot(Model.MAPS, chosenMap);
        if (m != null) {
            i.setPackage(m.substring(0, m.indexOf('/')));
            if (c.getPackageManager().resolveActivity(i, 0) == null) i.setPackage(null);
        }
        return i;
    }
}
