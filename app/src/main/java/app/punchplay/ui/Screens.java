package app.punchplay.ui;

import app.punchplay.data.Book;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;

/** The screens: which one is open, and what every one of them shares. */
public final class Screens {
    public static abstract class Page {
        abstract void draw();
        /** How often it changes by itself, in milliseconds. */
        int every() { return 1000; }
        /** Costs and trips stay closed on the road. */
        boolean parkedOnly() { return true; }
        /** Music and shortcuts stay on the right. Only pages for typing need the whole screen. */
        boolean side() { return true; }
    }

    static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEE, d MMM", Locale.ENGLISH), LONG_DAY = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH), SHORT = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH), MONTH = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH);
    /** Pages with the side panel end here. The panel is as wide for its height as the one in Car Home. */
    static final float LEFT = 24, WIDE = 810, END = LEFT + WIDE, MIDDLE = LEFT + WIDE / 2;
    public final Ui ui = new Ui();
    public final Model m;
    private final Deque<Page> open = new ArrayDeque<>();
    /** Drawn above the page: a break reminder, a question, or the welcome. */
    Page over;
    final Home home;
    final MyPunch mine;
    final Engine engine;
    final Setup setup;
    boolean unlocked;

    public Screens(Model m) {
        this.m = m;
        home = new Home(this);
        mine = new MyPunch(this);
        engine = new Engine(this);
        setup = new Setup(this);
        open.push(home);
    }

    // ---- Moving about ----
    void open(Page p) { open.push(p); ui.newPage(); }
    /** Puts a page in the place of this one, as the tabs do. */
    void swap(Page p) { if (open.size() > 1) open.pop(); open.push(p); ui.newPage(); }
    /** False on the home screen. */
    public boolean back() {
        if (over != null) { over = null; return true; }
        if (open.size() == 1) return false;
        open.pop();
        ui.newPage();
        return true;
    }
    public void home() { over = null; while (open.size() > 1) open.pop(); ui.newPage(); }
    public Page page() { return open.peek(); }
    public boolean atHome() { return open.size() == 1 && over == null; }
    /** The line under the last hello, which the voice says as well. */
    public String hello;
    public void welcome() {
        hello = Hello.pick(m, new java.util.Random(), m.book.get("hello", ""));
        m.book.set("hello", hello);
        over = home.new Welcome(hello);
    }
    public void takeBreak(long hours) { over = home.new Break(hours); }
    public void takePhone() { over = home.new Phone(); }
    public void setup() { home(); open(setup.new First()); }
    /** For a button that has no app yet. */
    public void chooseApp(int slot) { open(home.new Apps(slot)); }
    public void autoPage() { open(setup.new Auto()); }
    /** A figure for the graph of petrol use. */
    public void note(double litresPerHour) { engine.note(litresPerHour); }
    /** A question with a yes and a no. */
    public void ask(String title, String text, String yes, Runnable go) { ask(title, text, yes, go, "Cancel", null); }
    /** The same with something else to do instead. */
    public void ask(String title, String text, String yes, Runnable go, String no, Runnable other) { over = new Inputs.Question(this, title, text, yes, go, no, other); }

    public boolean night() { String t = m.book.get("theme", "auto"); return t.equals("night") || t.equals("auto") && m.night; }

    // ---- Drawing ----
    public void draw(Pen p) {
        if (m.driving && open.peek().parkedOnly()) home();
        if (m.driving && over instanceof Inputs.Question) over = null;
        ui.begin(p, night() ? Theme.NIGHT : Theme.DAY);
        open.peek().draw();
        if (open.peek().side()) home.panel();
        if (over != null) { ui.cover(); over.draw(); }
        String s = m.said();
        if (s != null) {
            float w = Math.min(1180, p.width(s, 30, true) + 64);
            p.box((Ui.W - w) / 2, 646, w, 80, 12, ui.c.night ? 0xFFF3E9D8 : 0xFF1A1C1E);
            ui.line(s, Ui.W / 2, 646, 30, 80, true, Pen.CENTRE, ui.c.night ? 0xFF14110F : 0xFFFFFFFF, w - 40);
        }
        ui.end();
    }

    /** Milliseconds until the picture has to be drawn again without a touch. */
    public int every() { return Math.min(m.said() != null ? 500 : 60000, over != null ? over.every() : open.peek().every()); }

    // ---- Shared pieces ----
    /** Rupees with Indian commas: 1,23,456. */
    static String group(double v) {
        long n = Math.round(Math.abs(v));
        String s = String.valueOf(n);
        if (s.length() > 3) {
            String tail = s.substring(s.length() - 3), head = s.substring(0, s.length() - 3);
            StringBuilder b = new StringBuilder();
            for (int i = 0; i < head.length(); i++) { if (i > 0 && (head.length() - i) % 2 == 0) b.append(','); b.append(head.charAt(i)); }
            s = b + "," + tail;
        }
        return (v < 0 && n > 0 ? "-" : "") + s;
    }
    static String rupees(double v) { return Double.isNaN(v) || Double.isInfinite(v) ? "–" : "₹" + group(v); }
    static String one(double v, String unit) { return Double.isNaN(v) || Double.isInfinite(v) ? "–" : String.format(Locale.ROOT, "%.1f%s", v, unit); }
    static String whole(double v, String unit) { return Double.isNaN(v) || Double.isInfinite(v) ? "–" : group(v) + unit; }
    static String time(double minutes) { long n = Math.round(minutes); return n < 60 ? n + " min" : n / 60 + " h " + n % 60 + " min"; }
    static String clock(LocalDateTime t) { int h = t.getHour() % 12; return (h == 0 ? 12 : h) + String.format(Locale.ROOT, ":%02d", t.getMinute()); }
    public static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("d MMM, h:mm a", Locale.ENGLISH);
    static String moment(LocalDateTime t, LocalDateTime now) {
        long d = java.time.temporal.ChronoUnit.DAYS.between(t.toLocalDate(), now.toLocalDate());
        String day = d == 0 ? "Today" : d == 1 ? "Yesterday" : d > 1 && d < 7 ? t.getDayOfWeek().getDisplayName(java.time.format.TextStyle.FULL, Locale.ENGLISH) : t.format(SHORT);
        return day + ", " + clock(t) + (t.getHour() < 12 ? " am" : " pm");
    }

    /** The back button and the title of a page. */
    void head(String title, float x, float room) {
        ui.tile(x, 24, 92, 76);
        ui.icon("back", x + 24, 40, 44, 2.6f, ui.c.ink);
        ui.hit(x, 24, 92, 76, "Back", this::back);
        ui.line(title, x + 112, 24, 46, 76, true, Pen.LEFT, ui.c.ink, room);
    }

    void dial(float x, float y, float size, double share, String[] majors, int minor, int colour, double limit) { ui.dial(x, y, size, share, majors, minor, colour, limit); }
    static final String[] PLAIN = {"", "", "", "", ""};

    /** A figure with its name under it. */
    void figure(float x, float y, float w, float h, String a, String b) {
        ui.tile(x, y, w, h);
        ui.line(a, x + 18, y + (h - 78) / 2, 34, 46, true, Pen.LEFT, ui.c.ink, w - 26);
        ui.line(b, x + 18, y + (h - 78) / 2 + 46, 24, 32, false, Pen.LEFT, ui.c.soft, w - 24);
    }

    Book book() { return m.book; }
    void saved() { m.go(Model.Do.SAVED); }
    /** Saves after a refuel was added, changed or deleted, and leaves its page. */
    void refuelled(boolean deleted) { book().refuels.sort(java.util.Comparator.comparing(r -> r.when)); m.go(Model.Do.SAVED, "refuel"); back(); if (deleted) m.say("Refuel deleted"); }
}
