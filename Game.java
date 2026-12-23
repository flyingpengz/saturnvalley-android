package com.flyingpengz.saturnvalley;

import android.content.Intent;
import android.graphics.*;
import android.os.Build;
import android.os.Bundle;
import android.hardware.input.InputManager;
import android.view.*;
import org.libsdl.app.SDLActivity;
import static android.view.KeyEvent.*;

public final class Game extends SDLActivity implements InputManager.InputDeviceListener {
    private Pad pad;
    private Companion companion;

    // Called by the native renderer on its SDL thread.
    public int companionPoll(boolean enabled) {
        return companion == null ? -1 : companion.poll(enabled);
    }
    public void companionUpdate(int[] status, int[] map) {
        if (companion != null) companion.update(status, map);
    }
    void syncControls() {
        if (pad != null) pad.showControls(!selector && activeController < 0 && !companion.active());
    }
    @Override protected void onResume() {
        super.onResume();
        if (companion != null) companion.resume();
    }

    // These three are called by android_call() on the SDL thread.
    // Setup, from F1 or because Redux was chosen before its data was made.
    public void openSetup(boolean redux, String unused) {
        startActivity(new Intent(this, Setup.class).putExtra("repair", true).putExtra("redux", redux));
    }
    // Another game or the main menu. The activity finishes right after this.
    public void relaunch(boolean select, String game) {
        startActivity(new Intent(this, Setup.class).putExtra("relaunch", true)
            .putExtra("select", select).putExtra("game", game));
    }
    // The main menu is touched directly, so the game's buttons stay hidden.
    private volatile boolean selector;
    public void selector(boolean on, String unused) {
        selector = on;
        runOnUiThread(this::syncControls);
    }
    @Override protected String[] getArguments() {
        return new String[]{"--fullscreen"};
    }
    @Override public void setOrientationBis(int w, int h, boolean resizable, String hint) {
        super.setOrientationBis(w, h, false, "LandscapeLeft LandscapeRight");
    }
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (mLayout == null) return;
        // The game reads these when SDL starts it, after this method.
        String game = getIntent().getStringExtra("game");
        if (game != null && !game.isEmpty()) nativeSetenv("SATURNVALLEY_ACTIVE", game);
        if (getIntent().getBooleanExtra("select", false)) nativeSetenv("SATURNVALLEY_SELECT_ONCE", "1");
        String device = (Build.MANUFACTURER + " " + Build.MODEL + " " + Build.DEVICE).toLowerCase(java.util.Locale.ROOT);
        if (device.contains("ayn") && device.contains("thor")) nativeSetenv("SATURNVALLEY_TWO_SCREENS", "1");
        companion = new Companion(this);
        pad = new Pad(this, false);
        getSystemService(InputManager.class).registerInputDeviceListener(this, null);
        mLayout.addView(pad, new ViewGroup.LayoutParams(-1, -1));
    }
    private int activeController = -1;

    // Android routes paired Bluetooth and USB controllers through SDL.
    // Change only the overlay here, leaving all input and remapping to SDL.
    private void controllerUsed(InputEvent event) {
        if (pad == null || event.getDeviceId() < 0) return;
        activeController = event.getDeviceId();
        pad.showControls(false);
    }
    // Android's Back would close the game and lose progress. Treat it as Esc:
    // it leaves a menu page and never quits a running game.
    @Override public void onBackPressed() {
        onNativeKeyDown(KEYCODE_ESCAPE);
        getWindow().getDecorView().postDelayed(() -> onNativeKeyUp(KEYCODE_ESCAPE), 50);
    }
    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        if (e.getKeyCode() == KEYCODE_BACK && !e.isFromSource(InputDevice.SOURCE_GAMEPAD)) {
            if (e.getAction() == KeyEvent.ACTION_UP && !e.isCanceled()) onBackPressed();
            return true;
        }
        if (e.getAction() == KeyEvent.ACTION_DOWN && e.isFromSource(InputDevice.SOURCE_GAMEPAD))
            controllerUsed(e);
        return super.dispatchKeyEvent(e);
    }
    @Override public boolean dispatchGenericMotionEvent(MotionEvent e) {
        if (e.isFromSource(InputDevice.SOURCE_JOYSTICK) &&
            (Math.abs(e.getX()) > .35 || Math.abs(e.getY()) > .35 ||
             Math.abs(e.getAxisValue(MotionEvent.AXIS_HAT_X)) > .5 ||
             Math.abs(e.getAxisValue(MotionEvent.AXIS_HAT_Y)) > .5)) controllerUsed(e);
        return super.dispatchGenericMotionEvent(e);
    }
    @Override public void onInputDeviceAdded(int id) {}
    @Override public void onInputDeviceChanged(int id) {}
    @Override public void onInputDeviceRemoved(int id) {
        if (pad != null && id == activeController) {
            activeController = -1;
            syncControls();
        }
    }
    @Override protected void onDestroy() {
        getSystemService(InputManager.class).unregisterInputDeviceListener(this);
        super.onDestroy();
        // Game is the only activity in the dedicated :game process. SDL and
        // the game keep process-wide state that must not survive a relaunch.
        // The setup activity lives in the main process and stays open.
        if (isFinishing()) System.exit(0);
    }
    @Override protected void onPause() {
        if (companion != null) companion.pause();
        if (pad != null) pad.release();
        super.onPause();
    }

    final class Pad extends View {
        private final boolean secondary;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int[] keys = {KEYCODE_DPAD_LEFT,KEYCODE_DPAD_RIGHT,KEYCODE_DPAD_UP,KEYCODE_DPAD_DOWN,
            KEYCODE_X,KEYCODE_Z,KEYCODE_C,KEYCODE_V,KEYCODE_Q,KEYCODE_E,KEYCODE_ENTER,KEYCODE_SHIFT_RIGHT,KEYCODE_F1,KEYCODE_SHIFT_LEFT,KEYCODE_TAB};
        private final String[] labels = {"◀","▶","▲","▼","A","B","X","Y","L","R","START","SELECT","F1","RUN","FF"};
        private final float[] xs = {1,3,2,2,-1,-2,-2,-3,1,-1,-3.6f,3.6f,-2.3f,2.3f,3.55f};
        private final float[] ys = {-2,-2,-3,-1,-2,-1,-3,-2,0.8f,1.25f,-0.55f,-0.55f,1.25f,0.8f,0.8f};
        private int held;
        private final long[] pressedAt = new long[keys.length];
        Pad(android.content.Context context, boolean secondary) {
            super(context);
            this.secondary = secondary;
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTypeface(Typeface.DEFAULT_BOLD);
        }
        void release() {
            for (int i=0; i<keys.length; ++i)
                if ((held & (1<<i))!=0) onNativeKeyUp(keys[i]);
            held = 0;
            invalidate();
        }
        private boolean visible = true;
        private int gameHeight;
        private boolean deck() { return secondary || (visible && getHeight() > getWidth() * .78f); }

        void showControls(boolean show) {
            if (show == visible) return;
            update(0);
            visible = show;
            layoutGame();
            invalidate();
        }
        @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) {
            update(0);
            post(this::layoutGame);
        }
        private void layoutGame() {
            if (secondary || mSurface == null || getHeight() == 0) return;
            // On near-square displays give the controls their own area below
            // a 16:9 surface. SDL keeps the selected game aspect within it.
            gameHeight = deck() ? Math.round(getWidth() * 9f / 16f) : getHeight();
            ViewGroup.LayoutParams params = mSurface.getLayoutParams();
            int target = deck() ? gameHeight : ViewGroup.LayoutParams.MATCH_PARENT;
            if (params.height != target) {
                params.height = target;
                mSurface.setLayoutParams(params);
            }
        }
        float unit() {
            if (deck()) return Math.min(getWidth()/11.5f, (getHeight()-gameHeight)/3.9f);
            return Math.min(getWidth()/10f, getHeight()/6.7f);
        }
        private final float[] positions = {1.25f,3.25f,2.25f,2.25f,-1.25f,-2.25f,-2.25f,-3.25f,
                                     4.45f,-4.45f,-4.45f,4.45f,-4.45f,4.45f};
        float x(int i) {
            if (deck() && keys[i] == KEYCODE_TAB) return getWidth()/2f;
            if (deck()) {
                return (positions[i] < 0 ? getWidth() : 0) + positions[i]*unit();
            }
            return (xs[i]<0 ? getWidth() : 0) + xs[i]*unit();
        }
        float y(int i) {
            if (deck()) {
                float row = i < 8 ? ys[i]+2 : i < 10 ? -1 : i < 12 ? 1 : 0;
                return (getHeight()+gameHeight)/2f + row*unit();
            }
            return (ys[i]<0 ? getHeight() : 0) + ys[i]*unit();
        }
        void update(int value) {
            if (value == held) return;
            for (int i=0; i<keys.length; ++i) {
                int bit = 1 << i;
                if (((held ^ value) & bit) == 0) continue;
                int code = keys[i];
                long now = android.os.SystemClock.uptimeMillis();
                if ((value & bit) != 0) {
                    pressedAt[i] = now;
                    onNativeKeyDown(code);
                } else if (i >= 4 && now - pressedAt[i] < 50) {
                    // The game samples held keys once per frame. Retain very short taps.
                    Game.this.getWindow().getDecorView().postDelayed(() -> {
                        if ((held & bit) == 0) onNativeKeyUp(code);
                    }, 50 - (now - pressedAt[i]));
                } else onNativeKeyUp(code);
            }
            held = value;
            invalidate();
        }
        @Override protected void onDraw(Canvas c) {
            if (!visible || unit() <= 0) return;
            if (deck()) {
                paint.setColor(0xff201940);
                paint.setStyle(Paint.Style.FILL);
                c.drawRect(0, gameHeight, getWidth(), getHeight(), paint);
            }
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
                paint.setTextSize(unit()*(i==10 || i==11 || i==13 ? .16f : .32f));
                c.drawText(labels[i],x(i),y(i)-(paint.ascent()+paint.descent())/2,paint);
            }
        }
        private int hit(float px, float py) {
            float dx=(px-x(2))/unit(), dy=(py-y(0))/unit();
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
            if (!secondary && (selector || companion.active())) return false;
            if (!visible) {
                showControls(true);
                return true;
            }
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
