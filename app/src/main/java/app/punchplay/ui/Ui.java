package app.punchplay.ui;

import java.util.ArrayList;
import java.util.List;

/** Draws tiles, words and buttons, remembers where the buttons are, and turns touches into taps and scrolling. */
public final class Ui {
    public static final float W = 1280, H = 750;
    /** How far the letters of our font reach above and below their line, for a size of 1. */
    private static final float UP = 1.135f, DOWN = .439f, ROUND = 12;
    /** A finger that moves further than this scrolls and doesn't tap. */
    private static final float SLIP = 18;

    static final class Hit {
        final float x, y, w, h;
        final String name;
        final Runnable go;
        Hit(float x, float y, float w, float h, String name, Runnable go) { this.x = x; this.y = y; this.w = w; this.h = h; this.name = name; this.go = go; }
        boolean at(float px, float py) { return px >= x && px < x + w && py >= y && py < y + h; }
    }

    public Pen p;
    public Theme c;
    /** Words that didn't fit, for the tests. */
    public final List<String> cut = new ArrayList<>();
    private List<Hit> hits = new ArrayList<>(), next = new ArrayList<>();
    private float downX, downY, startScroll, fling;
    private boolean down, moved;
    private String pressed;

    /** The one part of a page that scrolls. */
    private float listX, listY, listW, listH, listLong, scroll;
    private boolean inList;

    // ---- One picture ----
    void begin(Pen pen, Theme theme) { begin(pen, theme, W, H); }
    void begin(Pen pen, Theme theme, float w, float h) { p = pen; c = theme; next = new ArrayList<>(); listH = 0; p.box(0, 0, w, h, 0, c.bg); }
    void end() { hits = next; }
    /** Forgets the buttons below a popup. */
    void cover() { next.clear(); listH = 0; }
    void newPage() { scroll = 0; fling = 0; down = false; pressed = null; }

    // ---- Touch ----
    public void down(float x, float y) {
        down = true; moved = false; fling = 0; downX = x; downY = y; startScroll = scroll; pressed = null;
        for (Hit h : hits) if (h.at(x, y)) pressed = h.name;
    }

    /** True if the picture changed. */
    public boolean move(float x, float y) {
        if (!down) return false;
        if (!moved && Math.hypot(x - downX, y - downY) > SLIP) { moved = true; pressed = null; }
        if (!moved || !overList(downX, downY)) return moved;
        float to = limit(startScroll + downY - y);
        fling = to - scroll;
        scroll = to;
        return true;
    }

    public void up(float x, float y) {
        if (!down) return;
        down = false;
        pressed = null;
        if (moved) return;
        fling = 0;
        Hit on = null;
        for (Hit h : hits) if (h.at(downX, downY) && h.at(x, y)) on = h;
        if (on != null) on.go.run();
    }

    public void cancel() { down = false; pressed = null; }

    /** Lets a list roll on after a push. True while it still moves. */
    public boolean roll() {
        if (down || Math.abs(fling) < 1) return false;
        scroll = limit(scroll + fling);
        fling *= .92f;
        return true;
    }

    private boolean overList(float x, float y) { return listH > 0 && x >= listX && x < listX + listW && y >= listY && y < listY + listH; }
    private float limit(float s) { return Math.max(0, Math.min(s, Math.max(0, listLong - listH))); }

    /** For the tests: taps the button with this name. */
    public void tap(String name) {
        for (Hit h : hits) if (h.name.equals(name)) { h.go.run(); return; }
        StringBuilder s = new StringBuilder();
        for (Hit h : hits) s.append(h.name).append(", ");
        throw new IllegalStateException("No button " + name + " among " + s);
    }
    public List<String> buttons() { List<String> l = new ArrayList<>(); for (Hit h : hits) l.add(h.name); return l; }

    // ---- Pieces ----
    void hit(float x, float y, float w, float h, String name, Runnable go) { hit(x, y, w, h, name, go, true); }
    /** shade: whether it goes darker under the finger. */
    void hit(float x, float y, float w, float h, String name, Runnable go, boolean shade) {
        if (go == null) return;
        if (inList) {
            float top = Math.max(y, listY), bottom = Math.min(y + h, listY + listH);
            if (bottom - top < 8) return;
            y = top; h = bottom - top;
        }
        next.add(new Hit(x, y, w, h, name, go));
        if (shade && name.equals(pressed)) p.box(x, y, w, h, ROUND, c.night ? 0x30FFFFFF : 0x22000000);
    }

    void tile(float x, float y, float w, float h) { p.box(x, y, w, h, ROUND, c.panel); }

    /** One line of words in a line box, as in the design: the letters sit in the middle of its height. */
    float line(String s, float x, float top, float size, float height, boolean bold, int align, int colour, float room) {
        String t = s;
        if (p.width(t, size, bold) > room) {
            cut.add(s);
            while (t.length() > 1 && p.width(t + "…", size, bold) > room) t = t.substring(0, t.length() - 1);
            t = t.trim() + "…";
        }
        p.text(t, x, top + (height - (UP + DOWN) * size) / 2 + UP * size, size, bold, align, colour);
        return p.width(t, size, bold);
    }

    /** For words that come from elsewhere, such as song titles, and may be any length. */
    float outside(String s, float x, float top, float size, float height, boolean bold, int align, int colour, float room) {
        int n = cut.size();
        float w = line(s, x, top, size, height, bold, align, colour, room);
        while (cut.size() > n) cut.remove(cut.size() - 1);
        return w;
    }

    private List<String> broken(String s, float size, boolean bold, float room) {
        List<String> l = new ArrayList<>();
        String now = "";
        for (String w : s.split(" ")) {
            String more = now.isEmpty() ? w : now + " " + w;
            if (!now.isEmpty() && p.width(more, size, bold) > room) { l.add(now); now = w; } else now = more;
        }
        l.add(now);
        return l;
    }
    int count(String s, float size, boolean bold, float room) { return broken(s, size, bold, room).size(); }

    /** Several lines, broken between words. Returns the lines used. */
    int words(String s, float x, float top, float size, float height, boolean bold, int align, int colour, float room, int most) {
        List<String> l = broken(s, size, bold, room);
        while (l.size() > most) { String last = l.remove(l.size() - 1); l.set(l.size() - 1, l.get(l.size() - 1) + " " + last); }
        for (int i = 0; i < l.size(); i++) line(l.get(i), x, top + i * height, size, height, bold, align, colour, room);
        return l.size();
    }

    void button(String t, float x, float y, float w, float h, float size, int back, int ink, Runnable go) { button(t, t, x, y, w, h, size, back, ink, go); }
    void button(String name, String t, float x, float y, float w, float h, float size, int back, int ink, Runnable go) {
        p.box(x, y, w, h, ROUND, back);
        line(t, x + w / 2, y, size, h, true, Pen.CENTRE, ink, w - 12);
        hit(x, y, w, h, name, go);
    }

    void icon(String name, float x, float y, float size, float thick, int colour) { p.icon(Icons.of(name), x, y, size, thick, colour); }

    /** A dial of 240 degrees. x, y: its middle. share: how much of it is lit. */
    void dial(float x, float y, float size, double share, String[] majors, int minor, int colour, double limit) {
        float k = size / 600;
        p.circle(x, y, 297 * k, c.face);
        p.ring(x, y, 297 * k, 4 * k, c.rim);
        gauge(x, y, size, share, majors, minor, colour, limit);
    }
    /** The same without the round plate behind it. */
    void gauge(float x, float y, float size, double share, String[] majors, int minor, int colour, double limit) {
        float k = size / 600, words = Math.max(26, 32 * k);
        p.arc(x, y, 280 * k, 150, 240, 22 * k, c.track);
        if (share > 0) p.arc(x, y, 280 * k, 150, (float) (240 * Math.min(1, share)), 22 * k, colour);
        int n = majors.length - 1;
        for (int i = 0; i <= n * minor; i++) {
            boolean big = i % minor == 0;
            spoke(x, y, k, (double) i / (n * minor), 262, big ? 236 : 250, big ? 6 : 3, big ? c.ink : c.minor);
        }
        if (limit > 0 && limit < 1) spoke(x, y, k, limit, 293, 236, 10, c.alert);
        for (int i = 0; i <= n; i++) {
            if (majors[i].isEmpty()) continue;
            double a = Math.toRadians(150 + 240.0 * i / n);
            p.text(majors[i], (float) (x + 206 * k * Math.cos(a)), (float) (y + 206 * k * Math.sin(a) + .34f * words), words, false, Pen.CENTRE, c.ink);
        }
    }
    private void spoke(float x, float y, float k, double t, float r1, float r2, float thick, int colour) {
        double a = Math.toRadians(150 + 240 * t), cos = Math.cos(a), sin = Math.sin(a);
        p.line((float) (x + r1 * k * cos), (float) (y + r1 * k * sin), (float) (x + r2 * k * cos), (float) (y + r2 * k * sin), thick * k, false, colour);
    }

    // ---- A list that scrolls ----
    /** Returns where its first row goes. */
    float list(float x, float y, float w, float h, float length) {
        listX = x; listY = y; listW = w; listH = h; listLong = length;
        scroll = limit(scroll);
        inList = true;
        p.clip(x, y, w, h);
        return y - scroll;
    }

    void endList() {
        inList = false;
        p.unclip();
        if (listLong > listH + 1) { // A slim bar shows that there is more.
            float s = listH * listH / listLong;
            p.box(listX + listW + 5, listY + (listH - s) * scroll / (listLong - listH), 6, s, 3, c.minor);
        }
    }
    boolean shows(float y, float h) { return y + h > listY && y < listY + listH; }
}
