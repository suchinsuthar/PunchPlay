package app.punchplay.stereo;

import android.content.Context;
import android.graphics.Bitmap;
import app.punchplay.common.CanvasPen;

/** The stereo's pen also has the car's photo and the icons of its apps. */
final class StereoPen extends CanvasPen {
    StereoPen(Context c) { super(c); }
    @Override protected Bitmap carPicture() { return PunchApp.live().car(); }
    @Override protected Bitmap icon(String id) { return PunchApp.live().finder.icons.get(id); }
}
