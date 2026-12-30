package app.punchplay.phone;

import android.annotation.SuppressLint;
import android.graphics.Canvas;
import android.graphics.Insets;
import android.os.Build;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;
import app.punchplay.common.CanvasPen;
import app.punchplay.ui.PhoneScreens;
import app.punchplay.ui.Theme;

/** The whole window as one drawing, 720 wide. On a tablet it stays in the middle. */
@SuppressLint("ViewConstructor")
final class PhoneView extends View {
    private static final float LEAST = 1180;
    private final MainActivity window;
    private final CanvasPen pen;
    private final PhoneScreens screens;
    private final Runnable again = this::invalidate;
    private int top, bottom;
    private boolean night;

    PhoneView(MainActivity a, PhoneScreens s) { super(a); window = a; pen = new CanvasPen(a); screens = s; night = s.night(); setFocusable(true); }

    private float scale() { return Math.min(getWidth() / PhoneScreens.W, getHeight() / LEAST); }
    private float left() { return (getWidth() - PhoneScreens.W * scale()) / 2; }

    @SuppressWarnings("deprecation")
    @Override public WindowInsets onApplyWindowInsets(WindowInsets w) {
        if (Build.VERSION.SDK_INT >= 30) { Insets i = w.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout()); top = i.top; bottom = i.bottom; } else { top = w.getSystemWindowInsetTop(); bottom = w.getSystemWindowInsetBottom(); }
        invalidate();
        return w;
    }

    @Override protected void onDraw(Canvas c) {
        removeCallbacks(again);
        c.drawColor(screens.night() ? Theme.NIGHT.bg : Theme.DAY.bg);
        if (night != screens.night()) { night = screens.night(); post(window::bars); }
        float k = scale();
        if (k <= 0) return;
        c.save();
        c.translate(left(), 0);
        c.scale(k, k);
        boolean rolling = screens.ui.roll();
        pen.on = c;
        screens.draw(pen, getHeight() / k, top / k, bottom / k);
        c.restore();
        if (rolling) postInvalidateOnAnimation(); else postDelayed(again, screens.every());
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override public boolean onTouchEvent(MotionEvent e) {
        float k = scale(), x = (e.getX() - left()) / k, y = e.getY() / k;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: screens.ui.down(x, y); invalidate(); break;
            case MotionEvent.ACTION_MOVE: if (screens.ui.move(x, y)) invalidate(); break;
            case MotionEvent.ACTION_UP: screens.ui.up(x, y); playSoundEffect(android.view.SoundEffectConstants.CLICK); invalidate(); break;
            default: screens.ui.cancel(); invalidate();
        }
        return true;
    }
}
