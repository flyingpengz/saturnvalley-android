package com.flyingpengz.saturnvalley;

import android.graphics.*;
import android.os.Bundle;
import android.view.*;
import org.libsdl.app.SDLActivity;
import static android.view.KeyEvent.*;

public final class Game extends SDLActivity {
    private Pad pad;
    @Override protected String[] getArguments() {
        return new String[]{"--game", "earthbound", "--fullscreen", "--pack", getFilesDir() + "/assets.svpack"};
    }
    @Override public void setOrientationBis(int w, int h, boolean resizable, String hint) {
        super.setOrientationBis(w, h, false, "LandscapeLeft LandscapeRight");
    }
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (mLayout == null) return;
        pad = new Pad();
        mLayout.addView(pad, new ViewGroup.LayoutParams(-1, -1));
    }
    @Override protected void onPause() {
        if (pad != null) pad.update(0);
        super.onPause();
    }

    private final class Pad extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int[] keys = {KEYCODE_DPAD_LEFT,KEYCODE_DPAD_RIGHT,KEYCODE_DPAD_UP,KEYCODE_DPAD_DOWN,
            KEYCODE_X,KEYCODE_Z,KEYCODE_C,KEYCODE_V,KEYCODE_Q,KEYCODE_E,KEYCODE_ENTER,KEYCODE_SHIFT_RIGHT,KEYCODE_F1};
        private final String[] labels = {"◀","▶","▲","▼","A","B","X","Y","L","R","START","SELECT","F1"};
        private final float[] xs = {1,3,2,2,-1,-2,-2,-3,1,-1,-3.6f,3.6f,-2.3f};
        private final float[] ys = {-2,-2,-3,-1,-2,-1,-3,-2,0.8f,0.8f,-0.55f,-0.55f,0.8f};
        private int held;
        Pad() { super(Game.this); paint.setTextAlign(Paint.Align.CENTER); paint.setTypeface(Typeface.DEFAULT_BOLD); }
        float unit() { return Math.min(getWidth()/10f, getHeight()/6.7f); }
        float x(int i) { return (xs[i]<0 ? getWidth() : 0) + xs[i]*unit(); }
        float y(int i) { return (ys[i]<0 ? getHeight() : 0) + ys[i]*unit(); }
        void update(int value) {
            if (value == held) return;
            for (int i=0; i<keys.length; ++i) {
                int bit = 1 << i;
                if (((held ^ value) & bit) == 0) continue;
                if ((value & bit) != 0) onNativeKeyDown(keys[i]);
                else onNativeKeyUp(keys[i]);
            }
            held = value;
            invalidate();
        }
        @Override protected void onDraw(Canvas c) {
            for(int i=0; i<keys.length; ++i) {
                float radius = unit() * (i==10 || i==11 ? .39f : .44f);
                boolean down = (held & (1<<i)) != 0;
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(down ? 0xcc905538 : 0x60111129);
                c.drawCircle(x(i),y(i),radius,paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(unit()*.02f);
                paint.setColor(0xaaffefd5);
                c.drawCircle(x(i),y(i),radius,paint);
                paint.setStyle(Paint.Style.FILL);
                paint.setTextSize(unit()*(i==10 || i==11 ? .16f : .32f));
                c.drawText(labels[i],x(i),y(i)-(paint.ascent()+paint.descent())/2,paint);
            }
        }
        private int hit(float px, float py) {
            float dx=px/unit()-2, dy=(py-getHeight())/unit()+2;
            if (Math.abs(dx)<1.55 && Math.abs(dy)<1.55) {
                int mask=0;
                if (Math.abs(dx)>.27 && Math.abs(dx)>.45*Math.abs(dy)) mask |= dx<0 ? 1 : 2;
                if (Math.abs(dy)>.27 && Math.abs(dy)>.45*Math.abs(dx)) mask |= dy<0 ? 4 : 8;
                return mask;
            }
            for(int i=4;i<keys.length;++i)
                if(Math.hypot(px-x(i),py-y(i)) < unit()*.57) return 1<<i;
            return 0;
        }
        @Override public boolean onTouchEvent(MotionEvent event) {
            int action = event.getActionMasked();
            int mask = 0;
            if (action != MotionEvent.ACTION_CANCEL && action != MotionEvent.ACTION_UP) {
                for(int i=0; i<event.getPointerCount(); ++i) {
                    if (action == MotionEvent.ACTION_POINTER_UP && i == event.getActionIndex()) continue;
                    mask |= hit(event.getX(i),event.getY(i));
                }
            }
            if (action == MotionEvent.ACTION_DOWN && mask == 0) return false;
            update(mask);
            return true;
        }
    }
}
