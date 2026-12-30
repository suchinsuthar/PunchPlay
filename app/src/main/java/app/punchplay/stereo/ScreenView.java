package app.punchplay.stereo;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.view.MotionEvent;
import android.view.View;
import app.punchplay.ui.Screens;
import app.punchplay.ui.Theme;
import app.punchplay.ui.Ui;

/** The whole screen as one drawing. It is only drawn again when something changes, to spare a slow stereo. */
@SuppressLint("ViewConstructor")
final class ScreenView extends View {
    private final StereoPen pen;
    private final Screens screens;
    private final Runnable again = this::invalidate;

    ScreenView(Context c, Screens s) { super(c); pen = new StereoPen(c); screens = s; setFocusable(true); }

    private float scale() { return Math.min(getWidth() / Ui.W, getHeight() / Ui.H); }
    private float x(float px) { return (px - (getWidth() - Ui.W * scale()) / 2) / scale(); }
    private float y(float py) { return (py - (getHeight() - Ui.H * scale()) / 2) / scale(); }

    @Override protected void onDraw(Canvas c) {
        removeCallbacks(again);
        c.drawColor(screens.night() ? Theme.NIGHT.bg : Theme.DAY.bg);
        float k = scale();
        c.save();
        c.translate((getWidth() - Ui.W * k) / 2, (getHeight() - Ui.H * k) / 2);
        c.scale(k, k);
        boolean rolling = screens.ui.roll();
        pen.on = c;
        screens.draw(pen);
        c.restore();
        if (rolling) postInvalidateOnAnimation(); else postDelayed(again, screens.every());
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override public boolean onTouchEvent(MotionEvent e) {
        float x = x(e.getX()), y = y(e.getY());
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: screens.ui.down(x, y); invalidate(); break;
            case MotionEvent.ACTION_MOVE: if (screens.ui.move(x, y)) invalidate(); break;
            case MotionEvent.ACTION_UP: screens.ui.up(x, y); playSoundEffect(android.view.SoundEffectConstants.CLICK); invalidate(); break;
            default: screens.ui.cancel(); invalidate();
        }
        return true;
    }
}
