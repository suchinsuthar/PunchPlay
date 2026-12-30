package app.punchplay.common;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import app.punchplay.ui.Pen;
import app.punchplay.ui.Svg;
import java.util.HashMap;
import java.util.Map;

/** Draws on an Android screen. */
public class CanvasPen implements Pen {
    public Canvas on;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), draw = new Paint(Paint.ANTI_ALIAS_FLAG), semi = new Paint(Paint.ANTI_ALIAS_FLAG), bold = new Paint(Paint.ANTI_ALIAS_FLAG), picture = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private final Map<String, Path> icons = new HashMap<>();

    public CanvasPen(Context c) {
        draw.setStyle(Paint.Style.STROKE);
        semi.setTypeface(font(c, "sans-600.ttf", Typeface.NORMAL));
        bold.setTypeface(font(c, "sans-700.ttf", Typeface.BOLD));
    }
    private static Typeface font(Context c, String file, int style) { try { return Typeface.createFromAsset(c.getAssets(), file); } catch (RuntimeException e) { return Typeface.create("sans-serif-condensed", style); } }

    private Paint pen(float thick, boolean round, int colour) {
        draw.setStrokeWidth(thick);
        draw.setColor(colour);
        draw.setStrokeCap(round ? Paint.Cap.ROUND : Paint.Cap.BUTT);
        draw.setStrokeJoin(round ? Paint.Join.ROUND : Paint.Join.MITER);
        return draw;
    }
    @Override public void box(float x, float y, float w, float h, float round, int colour) { fill.setColor(colour); if (round == 0) on.drawRect(x, y, x + w, y + h, fill); else on.drawRoundRect(x, y, x + w, y + h, round, round, fill); }
    @Override public void frame(float x, float y, float w, float h, float round, float thick, int colour) { on.drawRoundRect(x, y, x + w, y + h, round, round, pen(thick, false, colour)); }
    @Override public void circle(float x, float y, float r, int colour) { fill.setColor(colour); on.drawCircle(x, y, r, fill); }
    @Override public void ring(float x, float y, float r, float thick, int colour) { on.drawCircle(x, y, r, pen(thick, false, colour)); }
    @Override public void arc(float x, float y, float r, float from, float sweep, float thick, int colour) { box.set(x - r, y - r, x + r, y + r); on.drawArc(box, from, sweep, false, pen(thick, false, colour)); }
    @Override public void line(float x1, float y1, float x2, float y2, float thick, boolean roundEnds, int colour) { on.drawLine(x1, y1, x2, y2, pen(thick, roundEnds, colour)); }

    @Override public void icon(String path, float x, float y, float size, float thick, int colour) {
        Path p = icons.get(path);
        if (p == null) {
            Path n = new Path();
            Svg.draw(path, new Svg.Sink() {
                @Override public void move(double x, double y) { n.moveTo((float) x, (float) y); }
                @Override public void line(double x, double y) { n.lineTo((float) x, (float) y); }
                @Override public void curve(double a, double b, double c, double d, double x, double y) { n.cubicTo((float) a, (float) b, (float) c, (float) d, (float) x, (float) y); }
                @Override public void close() { n.close(); }
            });
            icons.put(path, p = n);
        }
        on.save();
        on.translate(x, y);
        on.scale(size / 24, size / 24);
        if (thick == 0) { fill.setColor(colour); on.drawPath(p, fill); } else on.drawPath(p, pen(thick, true, colour));
        on.restore();
    }

    @Override public void track(float[] f, float thick, int colour) {
        Path p = new Path();
        p.moveTo(f[0], f[1]);
        for (int i = 2; i < f.length; i += 2) p.lineTo(f[i], f[i + 1]);
        on.drawPath(p, pen(thick, true, colour));
    }

    @Override public void text(String s, float x, float y, float size, boolean b, int align, int colour) {
        Paint p = b ? bold : semi;
        p.setTextSize(size);
        p.setColor(colour);
        p.setTextAlign(align == LEFT ? Paint.Align.LEFT : align == CENTRE ? Paint.Align.CENTER : Paint.Align.RIGHT);
        on.drawText(s, x, y, p);
    }
    @Override public float width(String s, float size, boolean b) { Paint p = b ? bold : semi; p.setTextSize(size); return p.measureText(s); }

    /** The car's photo, and an app's icon. None here. */
    protected Bitmap carPicture() { return null; }
    protected Bitmap icon(String id) { return null; }
    @Override public boolean car(float x, float y, float w, float h) {
        Bitmap b = carPicture();
        if (b == null) return false;
        fit(b, x, y, w, h);
        return true;
    }
    @Override public void app(String id, float x, float y, float size) { Bitmap b = icon(id); if (b != null) fit(b, x, y, size, size); }
    private void fit(Bitmap b, float x, float y, float w, float h) {
        float k = Math.min(w / b.getWidth(), h / b.getHeight()), bw = b.getWidth() * k, bh = b.getHeight() * k;
        box.set(x + (w - bw) / 2, y + (h - bh) / 2, x + (w + bw) / 2, y + (h + bh) / 2);
        on.drawBitmap(b, null, box, picture);
    }
    @Override public void clip(float x, float y, float w, float h) { on.save(); on.clipRect(x, y, x + w, y + h); }
    @Override public void unclip() { on.restore(); }
}
