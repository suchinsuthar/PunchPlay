package app.punchplay.ui;

import java.time.LocalDate;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;

/** Typing with big keys of our own: numbers, dates and words. */
final class Inputs {
    private Inputs() {}
    static final char[] KEYS = "123456789.0x".toCharArray();

    static void keys(Ui u, float x, float y, float w, float h, float gap, boolean point, Consumer<Character> go) {
        float kw = (w - 2 * gap) / 3, kh = (h - 3 * gap) / 4;
        for (int i = 0; i < 12; i++) {
            char k = KEYS[i];
            if (k == '.' && !point) continue;
            float kx = x + i % 3 * (kw + gap), ky = y + i / 3 * (kh + gap);
            u.tile(kx, ky, kw, kh);
            if (k == 'x') u.icon("del", kx + kw / 2 - 26, ky + kh / 2 - 26, 52, 2.2f, u.c.ink); else u.line(String.valueOf(k), kx + kw / 2, ky, 48, kh, true, Pen.CENTRE, u.c.ink, kw);
            u.hit(kx, ky, kw, kh, k == 'x' ? "Delete" : k == '.' ? "Point" : String.valueOf(k), () -> go.accept(k));
        }
    }

    /** One number. */
    static final class Number extends Screens.Page {
        private final Screens s;
        private final String title, unit, help;
        private final int most;
        private final boolean secret, point;
        private final DoubleConsumer done;
        private String v;
        private boolean fresh = true;
        Number(Screens s, String title, String unit, String help, String start, int most, boolean point, boolean secret, DoubleConsumer done) { this.s = s; this.title = title; this.unit = unit; this.help = help; this.v = start; this.most = most; this.point = point; this.secret = secret; this.done = done; }
        @Override boolean side() { return false; }
        @Override void draw() {
            Ui u = s.ui;
            s.head(title, 24, 1000);
            u.tile(24, 114, 640, 200);
            u.p.frame(26, 116, 636, 196, 12, 5, Theme.ACCENT);
            String t = secret ? v.replaceAll(".", "•") : v.isEmpty() ? "0" : v.contains(".") ? v : Screens.group(Double.parseDouble(v));
            float w = u.line(t, 60, 114, 100, 200, true, Pen.LEFT, u.c.ink, 440);
            u.line(unit, 80 + w, 134, 40, 200, false, Pen.LEFT, u.c.soft, 150);
            u.words(help, 30, 340, 30, 40, false, Pen.LEFT, u.c.soft, 620, 4);
            keys(u, 688, 24, 568, 584, 12, point, k -> {
                String old = fresh && k != 'x' ? "" : v;
                fresh = false;
                if (k == 'x') v = old.isEmpty() ? "" : old.substring(0, old.length() - 1);
                else if (k == '.' ? !old.contains(".") : old.replace(".", "").length() < most) v = (k == '.' && old.isEmpty() ? "0" : old.equals("0") && k != '.' ? "" : old) + k;
            });
            u.button("Save", 688, 622, 568, 104, 42, Theme.ACCENT, Theme.ON_ACCENT, () -> { double n; try { n = Double.parseDouble(v); } catch (NumberFormatException e) { n = 0; } s.back(); done.accept(secret && v.length() < 4 ? -1 : n); });
        }
    }

    /** A day, month by month and day by day. */
    static final class Day extends Screens.Page {
        private final Screens s;
        private final String title, help;
        private final Consumer<LocalDate> done;
        private LocalDate d;
        Day(Screens s, String title, String help, LocalDate start, Consumer<LocalDate> done) { this.s = s; this.title = title; this.help = help; this.d = start; this.done = done; }
        @Override boolean side() { return false; }
        @Override void draw() {
            Ui u = s.ui;
            s.head(title, 24, 1000);
            column(24, "Day", String.valueOf(d.getDayOfMonth()), () -> d = d.plusDays(1), () -> d = d.minusDays(1));
            column(441, "Month", d.getMonth().getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.ENGLISH), () -> d = d.plusMonths(1), () -> d = d.minusMonths(1));
            column(858, "Year", String.valueOf(d.getYear()), () -> d = d.plusYears(1), () -> d = d.minusYears(1));
            u.line(help, 30, 622, 30, 104, false, Pen.LEFT, u.c.soft, 700);
            u.button("Save", 858, 622, 398, 104, 42, Theme.ACCENT, Theme.ON_ACCENT, () -> { s.back(); done.accept(d); });
        }
        private void column(float x, String name, String v, Runnable up, Runnable down) {
            Ui u = s.ui;
            u.button(name + " up", "+", x, 114, 398, 130, 64, u.c.panel, u.c.ink, up);
            u.line(name, x + 199, 256, 28, 34, false, Pen.CENTRE, u.c.soft, 380);
            u.line(v, x + 199, 290, 110, 170, true, Pen.CENTRE, u.c.ink, 390);
            u.button(name + " down", "–", x, 474, 398, 130, 64, u.c.panel, u.c.ink, down);
        }
    }

    /** A short word, such as a name. */
    static final class Word extends Screens.Page {
        private static final String[] ROWS = {"1234567890", "QWERTYUIOP", "ASDFGHJKL-", "ZXCVBNM. "};
        private final Screens s;
        private final String title;
        private final int most;
        private final boolean names;
        private final Consumer<String> done;
        private String v;
        /** names: begins with a capital and goes on with small letters. */
        Word(Screens s, String title, String start, int most, boolean names, Consumer<String> done) { this.s = s; this.title = title; this.v = start; this.most = most; this.names = names; this.done = done; }
        @Override boolean side() { return false; }
        @Override void draw() {
            Ui u = s.ui;
            s.head(title, 24, 1000);
            u.tile(24, 114, 960, 110);
            u.p.frame(26, 116, 956, 106, 12, 5, Theme.ACCENT);
            u.outside(v, 54, 114, 60, 110, true, Pen.LEFT, u.c.ink, 900);
            u.button("Save", 998, 114, 258, 110, 42, Theme.ACCENT, Theme.ON_ACCENT, () -> { s.back(); done.accept(v.trim()); });
            float w = (1232 - 9 * 12) / 10f, h = (Ui.H - 24 - 238 - 36) / 4;
            for (int r = 0; r < 4; r++) for (int i = 0; i < ROWS[r].length(); i++) {
                char k = ROWS[r].charAt(i);
                float x = 24 + i * (w + 12), y = 238 + r * (h + 12);
                boolean space = k == ' ';
                char k2 = !names || v.isEmpty() || v.endsWith(" ") ? k : Character.toLowerCase(k);
                char key = names ? k2 : Character.toLowerCase(k);
                u.button(space ? "Space" : String.valueOf(k), space ? "Space" : String.valueOf(key), x, y, w, h, space ? 28 : 46, u.c.panel, u.c.ink, () -> { if (v.length() < most) v += key; });
            }
            float x = 24 + 9 * (w + 12), y = 238 + 3 * (h + 12);
            u.tile(x, y, w, h);
            u.icon("del", x + w / 2 - 26, y + h / 2 - 26, 52, 2.2f, u.c.ink);
            u.hit(x, y, w, h, "Delete", () -> { if (!v.isEmpty()) v = v.substring(0, v.length() - 1); });
        }
    }

    static final class Question extends Screens.Page {
        private final Screens s;
        private final String title, text, yes, no;
        private final Runnable go, other;
        Question(Screens s, String title, String text, String yes, Runnable go, String no, Runnable other) { this.s = s; this.title = title; this.text = text; this.yes = yes; this.go = go; this.no = no; this.other = other; }
        @Override void draw() {
            Ui u = s.ui;
            u.p.box(0, 0, Ui.W, Ui.H, 0, 0x9E14110F);
            u.p.box(240, 185, 800, 380, 12, u.c.panel);
            u.line(title, 280, 217, 50, 60, true, Pen.LEFT, u.c.ink, 720);
            u.words(text, 280, 287, 30, 40, false, Pen.LEFT, u.c.soft, 720, 3);
            float yw = other == null ? 464 : 352;
            u.button(yes, 280, 429, yw, 104, 36, Theme.ACCENT, Theme.ON_ACCENT, () -> { s.over = null; go.run(); });
            u.button(no, 296 + yw, 429, 704 - yw, 104, other == null ? 36 : 32, u.c.bg, u.c.ink, () -> { s.over = null; if (other != null) other.run(); });
        }
    }
}
