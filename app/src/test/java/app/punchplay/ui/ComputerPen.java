package app.punchplay.ui;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayDeque;
import java.util.Deque;

/** Draws the real screens on a computer, at the size of the stereo. */
final class ComputerPen implements Pen {
    final BufferedImage picture;
    private Graphics2D g;
    private final Font semi, bold;
    private final BufferedImage car;
    private final Deque<Shape> clips = new ArrayDeque<>();

    ComputerPen(int w, int h) throws Exception { this(w, h, 1280, 750); }
    ComputerPen(int w, int h, double uw, double uh) throws Exception {
        picture = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        g = picture.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        double k = Math.min(w / uw, h / uh);
        g.translate((w - uw * k) / 2, (h - uh * k) / 2);
        g.scale(k, k);
        semi = Font.createFont(Font.TRUETYPE_FONT, new File("assets/sans-600.ttf"));
        bold = Font.createFont(Font.TRUETYPE_FONT, new File("assets/sans-700.ttf"));
        File f = new File("private/punch.png");
        car = f.isFile() && !Boolean.getBoolean("nocar") ? javax.imageio.ImageIO.read(f) : null;
    }

    private void c(int colour) { g.setColor(new Color(colour, true)); }
    private void s(float t, boolean round) { g.setStroke(new BasicStroke(t, round ? BasicStroke.CAP_ROUND : BasicStroke.CAP_BUTT, round ? BasicStroke.JOIN_ROUND : BasicStroke.JOIN_MITER)); }
    @Override public void box(float x, float y, float w, float h, float r, int k) { c(k); g.fill(new RoundRectangle2D.Float(x, y, w, h, 2 * r, 2 * r)); }
    @Override public void frame(float x, float y, float w, float h, float r, float t, int k) { c(k); s(t, false); g.draw(new RoundRectangle2D.Float(x, y, w, h, 2 * r, 2 * r)); }
    @Override public void circle(float x, float y, float r, int k) { c(k); g.fill(new Ellipse2D.Float(x - r, y - r, 2 * r, 2 * r)); }
    @Override public void ring(float x, float y, float r, float t, int k) { c(k); s(t, false); g.draw(new Ellipse2D.Float(x - r, y - r, 2 * r, 2 * r)); }
    @Override public void arc(float x, float y, float r, float from, float sweep, float t, int k) { c(k); s(t, false); g.draw(new Arc2D.Float(x - r, y - r, 2 * r, 2 * r, -from, -sweep, Arc2D.OPEN)); }
    @Override public void line(float a, float b, float d, float e, float t, boolean round, int k) { c(k); s(t, round); g.draw(new Line2D.Float(a, b, d, e)); }
    @Override public void icon(String path, float x, float y, float size, float t, int k) {
        Path2D.Double p = new Path2D.Double();
        Svg.draw(path, new Svg.Sink() {
            @Override public void move(double x, double y) { p.moveTo(x, y); }
            @Override public void line(double x, double y) { p.lineTo(x, y); }
            @Override public void curve(double a, double b, double c, double d, double x, double y) { p.curveTo(a, b, c, d, x, y); }
            @Override public void close() { p.closePath(); }
        });
        AffineTransform was = g.getTransform();
        g.translate(x, y);
        g.scale(size / 24, size / 24);
        c(k);
        if (t == 0) g.fill(p); else { s(t, true); g.draw(p); }
        g.setTransform(was);
    }
    @Override public void track(float[] f, float t, int k) {
        Path2D.Float p = new Path2D.Float();
        for (int i = 0; i < f.length; i += 2) if (i == 0) p.moveTo(f[0], f[1]); else p.lineTo(f[i], f[i + 1]);
        c(k); s(t, true); g.draw(p);
    }
    @Override public void text(String t, float x, float y, float size, boolean b, int align, int k) {
        Font f = (b ? bold : semi).deriveFont(size);
        int no = f.canDisplayUpTo(t);
        if (no >= 0 && t.charAt(no) != '•') throw new IllegalStateException("The font has no " + t.charAt(no) + " for " + t);
        g.setFont(f);
        float w = width(t, size, b);
        c(k);
        g.drawString(t, align == LEFT ? x : align == CENTRE ? x - w / 2 : x - w, y);
    }
    @Override public float width(String t, float size, boolean b) { return (float) (b ? bold : semi).deriveFont(size).getStringBounds(t, g.getFontRenderContext()).getWidth(); }
    @Override public boolean car(float x, float y, float w, float h) {
        if (car == null) return false;
        double k = Math.min(w / car.getWidth(), h / car.getHeight());
        AffineTransform a = AffineTransform.getTranslateInstance(x + (w - car.getWidth() * k) / 2, y + (h - car.getHeight() * k) / 2);
        a.scale(k, k);
        g.drawImage(car, a, null);
        return true;
    }
    @Override public void app(String id, float x, float y, float size) { box(x, y, size, size, size * .22f, 0xFF000000 | Math.abs(id.hashCode() * 7919) % 0xFFFFFF); }
    @Override public void clip(float x, float y, float w, float h) { clips.push(g.getClip() == null ? new Rectangle2D.Float(-9999, -9999, 99999, 99999) : g.getClip()); g.clip(new Rectangle2D.Float(x, y, w, h)); }
    @Override public void unclip() { g.setClip(clips.pop()); }
}
