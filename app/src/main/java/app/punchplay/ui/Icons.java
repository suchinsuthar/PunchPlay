package app.punchplay.ui;

import java.util.HashMap;
import java.util.Map;

/** Line icons in a square of 24. Most come from Car Home 1.3.0 (MIT licence, see NOTICE). */
public final class Icons {
    private static final Map<String, String> ALL = new HashMap<>();
    private static final String CLOUD = "M7 15a4.5 4.5 0 0 1 .4-9A6 6 0 0 1 19 8a3.6 3.6 0 0 1-.6 7z";
    private static void add(String... k) { for (int i = 0; i < k.length; i += 2) ALL.put(k[i], k[i + 1]); }
    static {
        add("pump", "M5 21V5a2 2 0 0 1 2-2h6a2 2 0 0 1 2 2v16M3 21h14M8 7h4v4H8zM15 11h2a2 2 0 0 1 2 2v3a1.5 1.5 0 0 0 3 0V9l-3-3",
            "nav", "M12 2l8.5 19.5L12 17l-8.5 4.5z", "prev", "M20 4v16L8 12zM4 4h3v16H4z", "next", "M4 4v16l12-8zM17 4h3v16h-3z", "pause", "M6 4h4v16H6zM14 4h4v16h-4z", "play", "M6 3l15 9-15 9z",
            "back", "M19 12H5M12 5l-7 7 7 7", "phone", "M6 3h4l1.5 5-2.5 2a12 12 0 0 0 5 5l2-2.5 5 1.5v4a2 2 0 0 1-2 2A16 16 0 0 1 4 5a2 2 0 0 1 2-2z",
            "apps", "M4 4h6v6H4zM14 4h6v6h-6zM4 14h6v6H4zM14 14h6v6h-6z", "radio", "M4 9h16v11H4zM6 9l11-5M8 16a1.5 1.5 0 1 0 0-3 1.5 1.5 0 0 0 0 3zM13 13h4M13 16h4",
            "video", "M3 5h18v14H3zM10 9l5 3-5 3z", "bt", "M7 7l10 10-5 4V3l5 4L7 17", "sun", "M12 16a4 4 0 1 0 0-8 4 4 0 0 0 0 8zM12 2v3M12 19v3M2 12h3M19 12h3M5 5l2 2M17 17l2 2M5 19l2-2M17 7l2-2",
            "moon", "M20 14a8.5 8.5 0 1 1-10-10 7 7 0 0 0 10 10z", "lock", "M6 11h12v9H6zM8.5 11V8a3.5 3.5 0 0 1 7 0v3", "park", "M4 4h16v16H4zM10 17V7h3a3 3 0 0 1 0 6h-3",
            "gear", "M4 7h9M17 7h3M4 17h3M11 17h9M15 9a2 2 0 1 0 0-4 2 2 0 0 0 0 4zM9 19a2 2 0 1 0 0-4 2 2 0 0 0 0 4z", "car", "M5 16v-4l2-5h10l2 5v4zM5 12h14M7 16v3M17 16v3M8 14h.01M16 14h.01",
            "paper", "M6 3h8l5 5v13H6zM14 3v5h5M9 13h7M9 17h5", "shield", "M12 3l7 3v6c0 4.5-3 7.5-7 9-4-1.5-7-4.5-7-9V6z",
            "tyre", "M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18zM12 15.5a3.5 3.5 0 1 0 0-7 3.5 3.5 0 0 0 0 7zM12 3v5.5M12 15.5V21M3 12h5.5M15.5 12H21",
            "wrench", "M14 7a4.5 4.5 0 0 1 6-3.5l-3 3 .5 2.5 2.5.5 1-1a4.500 4.500 0 0 1-6 5L8 20.500a2.100 2.100 0 0 1-3-3L12 11a4.500 4.500 0 0 1 2-4z",
            "del", "M9 5h12v14H9l-6-7zM12 9l6 6M18 9l-6 6", "tick", "M4.5 12.5l5 5 10-11", "warn", "M12 3.5L22 20.5H2zM12 10v5M12 17.5v.5",
            "cup", "M4 9h13v6a5 5 0 0 1-5 5H9a5 5 0 0 1-5-5zM17 10.5h1.5a2.5 2.500 0 0 1 0 5H17M8 3v3M12.5 3v3", "left", "M15 5l-7 7 7 7", "right", "M9 5l7 7-7 7",
            "cast", "M7 2.500h10v19H7zM10.500 18.500h3M3.500 8v8M20.500 8v8", "home", "M4 11l8-7 8 7v9h-5.500v-6h-5v6H4z", "sync", "M20 11a8 8 0 0 0-14.500-3.500L4 9M4 4.500V9h4.500M4 13a8 8 0 0 0 14.500 3.500L20 15M20 19.500V15h-4.500", "chart", "M4 4v16h16M8 15l4-5 3.500 3L20 7", "cloud", CLOUD, "rain", CLOUD + "M9 18l-1 3M13 18l-1 3M17 18l-1 3", "storm", CLOUD + "M13 14l-3 4h4l-3 4", "snow", CLOUD + "M9 18v3M13 18v3M17 18v3", "fog", "M4 6h12M7 10h13M4 14h14M8 18h11",
            "note", "M9 18V5l11-2v13M9 18a3 3 0 1 1-6 0 3 3 0 0 1 6 0zM20 16a3 3 0 1 1-6 0 3 3 0 0 1 6 0z", "speaker", "M3 9v6h4l5 5V4L7 9z", "waves", "M16 8.5a5 5 0 0 1 0 7M19 6a9 9 0 0 1 0 12", "cross", "M16 9l6 6M22 9l-6 6",
            "pin", "M12 21C12 21 19 14.8 19 9.5A7 7 0 0 0 5 9.5C5 14.8 12 21 12 21zM12 7v5M9.5 9.5h5");
    }
    private Icons() {}
    public static String of(String name) {
        String p = ALL.get(name);
        if (p == null) throw new IllegalArgumentException("No icon " + name);
        return p;
    }
    static Iterable<String> names() { return ALL.keySet(); }
}
