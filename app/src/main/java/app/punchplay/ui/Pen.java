package app.punchplay.ui;

/**
 * What a screen can draw with. One pen draws on the stereo, another on a computer, so every screen can be looked at and
 * tested without a car. Everything is measured on a screen of 1280 by 750, whatever the real size is.
 */
public interface Pen {
    /** The whole screen, also beside our own part of it when a screen is wider or higher than the stereo's. */
    default void fill(int colour) { box(-2000, -2000, 5280, 4750, 0, colour); }
    int LEFT = 0, CENTRE = 1, RIGHT = 2;
    void box(float x, float y, float w, float h, float round, int colour);
    void frame(float x, float y, float w, float h, float round, float thick, int colour);
    void circle(float x, float y, float r, int colour);
    void ring(float x, float y, float r, float thick, int colour);
    /** Degrees, clockwise from three o'clock. */
    void arc(float x, float y, float r, float from, float sweep, float thick, int colour);
    void line(float x1, float y1, float x2, float y2, float thick, boolean roundEnds, int colour);
    /** An SVG path drawn in a square of 24, placed at x, y with this size. thick 0 fills it. */
    void icon(String path, float x, float y, float size, float thick, int colour);
    /** Pairs of x and y. */
    void track(float[] points, float thick, int colour);
    /** y is the line the letters stand on. */
    void text(String s, float x, float y, float size, boolean bold, int align, int colour);
    float width(String s, float size, boolean bold);
    /** The driver's own car, inside this box. False if there is no picture. */
    boolean car(float x, float y, float w, float h);
    /** An app's own icon. */
    void app(String id, float x, float y, float size);
    void clip(float x, float y, float w, float h);
    void unclip();
}
