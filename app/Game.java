package com.flyingpengz.saturnvalley;

import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.*;
import android.os.Build;
import android.os.Bundle;
import android.hardware.input.InputManager;
import android.media.*;
import android.view.*;
import android.widget.*;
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
    /** "strength ms", with the strength out of 100. */
    public void rumble(boolean on, String text) {
        android.os.Vibrator motor = getSystemService(android.os.Vibrator.class);
        if (motor == null || !motor.hasVibrator()) return;
        String[] parts = text.split(" ");
        int strength = Integer.parseInt(parts[0]), ms = Integer.parseInt(parts[1]);
        motor.vibrate(android.os.VibrationEffect.createOneShot(ms, motor.hasAmplitudeControl()
            ? Math.max(1, strength * 255 / 100) : android.os.VibrationEffect.DEFAULT_AMPLITUDE));
    }
    public void companionMenu(boolean back, String menu) {
        if (companion != null) companion.updateMenu(back, menu);
    }
    public void companionArt(int[] sizes, int[] pixels) {
        if (companion != null) companion.updateArt(sizes, pixels);
    }
    void syncControls() {
        if (pad != null) pad.showControls(!inMenu && activeController < 0 && !companion.active());
    }
    @Override protected void onResume() {
        super.onResume();
        resumed = true;
        holdAudio(true);
        if (companion != null) companion.resume();
    }

    // These are called by android_call() on the SDL thread.
    // Setup, from F1 or because Redux was chosen before its data was made.
    public void openSetup(boolean redux, String unused) {
        startActivity(new Intent(this, Setup.class).putExtra("repair", true).putExtra("redux", redux));
    }
    // Another game or the main menu. The activity finishes right after this.
    public void relaunch(boolean select, String game) {
        startActivity(new Intent(this, Setup.class).putExtra("relaunch", true)
            .putExtra("select", select).putExtra("game", game));
    }
    // The main menu and F1 are touched directly. Hide the game's buttons, which
    // also gives a menu the whole of a nearly square screen.
    private volatile boolean inMenu;
    public void menuShown(boolean on, String unused) {
        inMenu = on;
        runOnUiThread(this::syncControls);
    }

    // The randomizer's spoiler file, which no other app can open.
    public void showText(boolean unused, String path) {
        runOnUiThread(() -> {
            try {
                TextView text = new TextView(this);
                text.setText(new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(path)), "UTF-8"));
                text.setTypeface(Typeface.MONOSPACE);
                text.setTextIsSelectable(true);
                int edge = Math.round(16 * getResources().getDisplayMetrics().density);
                text.setPadding(edge, edge, edge, edge);
                ScrollView scroll = new ScrollView(this);
                scroll.addView(text);
                new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                    .setTitle("Spoilers").setView(scroll).setPositiveButton("Close", null).show();
            } catch (java.io.IOException e) {
                Toast.makeText(this, "Could not open the spoiler file", Toast.LENGTH_LONG).show();
            }
        });
    }

    // Moving a save to or from another device. The game reads and writes
    // transfer.srm. The answers are PICK_ in android_companion.c.
    private static final int EXPORT = 71, IMPORT = 72;
    private native void savePicked(int answer);
    public void pickSave(boolean export, String name) {
        runOnUiThread(() -> {
            Intent pick = new Intent(export ? Intent.ACTION_CREATE_DOCUMENT : Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE).setType(export ? "application/octet-stream" : "*/*");
            if (export) pick.putExtra(Intent.EXTRA_TITLE, name);
            try {
                startActivityForResult(pick, export ? EXPORT : IMPORT);
            } catch (android.content.ActivityNotFoundException e) {
                savePicked(export ? 2 : 4);
            }
        });
    }
    @Override protected void onActivityResult(int request, int result, Intent intent) {
        super.onActivityResult(request, result, intent);
        if ((request != EXPORT && request != IMPORT) || result != RESULT_OK || intent == null || intent.getData() == null) return;
        boolean export = request == EXPORT;
        android.net.Uri picked = intent.getData();
        java.io.File ours = new java.io.File(getFilesDir(), "transfer.srm");
        new Thread(() -> {
            boolean ok = false;
            try (java.io.InputStream in = export ? new java.io.FileInputStream(ours) : getContentResolver().openInputStream(picked);
                 java.io.OutputStream out = export ? getContentResolver().openOutputStream(picked, "wt") : new java.io.FileOutputStream(ours)) {
                // A save is 8 KB. Anything longer is refused by the game.
                byte[] data = new byte[65536];
                int size = 0, n;
                while (size < data.length && (n = in.read(data, size, data.length - size)) > 0) size += n;
                out.write(data, 0, size);
                ok = size > 0;
            } catch (Exception e) {
                android.util.Log.w("SaturnValley", "Could not copy the save", e);
            }
            savePicked(export ? ok ? 1 : 2 : ok ? 3 : 4);
        }).start();
    }

    // The achievements' web requests (sdl2_achievements_net.c), each on a thread
    // of the game's. The status in two bytes and then the body, or null.
    public byte[] web(String url, byte[] post, String agent) {
        java.net.HttpURLConnection web = null;
        try {
            web = (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
            web.setConnectTimeout(10000);
            web.setReadTimeout(15000);
            web.setRequestProperty("User-Agent", agent);
            if (post != null) {
                web.setDoOutput(true);
                web.setFixedLengthStreamingMode(post.length);
                web.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
                try (java.io.OutputStream out = web.getOutputStream()) {
                    out.write(post);
                }
            }
            int status = web.getResponseCode();
            java.io.ByteArrayOutputStream answer = new java.io.ByteArrayOutputStream();
            answer.write(status >> 8);
            answer.write(status);
            try (java.io.InputStream in = status >= 400 ? web.getErrorStream() : web.getInputStream()) {
                byte[] part = new byte[16384];
                for (int n; in != null && (n = in.read(part)) > 0; ) {
                    answer.write(part, 0, n);
                    if (answer.size() > 8 << 20) return null;
                }
            }
            return answer.toByteArray();
        } catch (java.io.IOException e) {
            return null;
        } finally {
            if (post != null) java.util.Arrays.fill(post, (byte) 0); // it can hold a password
            if (web != null) web.disconnect();
        }
    }

    // Settings that Android carries out. Set on the UI thread.
    private boolean redux, pauseOthers, rewind;
    private int touchSize = 1, touchOpacity = 1, shade;
    private AudioFocusRequest focus;
    public void options(boolean reduxRuns, String text) {
        String[] v = text.split(",");
        runOnUiThread(() -> {
            redux = reduxRuns;
            touchSize = Integer.parseInt(v[0]);
            touchOpacity = Integer.parseInt(v[1]);
            shade = Integer.parseInt(v[2]);
            pauseOthers = v[4].equals("1");
            rewind = v[5].equals("1");
            WindowManager.LayoutParams window = getWindow().getAttributes();
            float rate = v[3].equals("1") ? 60 : 0; // 0 leaves it to Android
            if (window.preferredRefreshRate != rate) {
                window.preferredRefreshRate = rate;
                getWindow().setAttributes(window);
            }
            if (pad != null) pad.optionsChanged();
            if (companion != null) companion.applyOptions();
            holdAudio(resumed);
        });
    }
    // Redux runs while Y is held. EarthBound has the Run button option.
    int runKey() { return redux ? KEYCODE_V : KEYCODE_SHIFT_LEFT; }
    int secondScreenShade() { return shade == 0 ? 0 : shade == 1 ? 0x73000000 : 0xb3000000; }

    private boolean resumed;
    private void holdAudio(boolean on) {
        AudioManager audio = getSystemService(AudioManager.class);
        if (on && pauseOthers && focus == null) {
            focus = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).build()).build();
            audio.requestAudioFocus(focus);
        } else if (focus != null && !(on && pauseOthers)) {
            audio.abandonAudioFocusRequest(focus);
            focus = null;
        }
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
        org.libsdl.app.PrivateText.install(this);
        // The game reads these when SDL starts it, after this method.
        String game = getIntent().getStringExtra("game");
        if (game != null && !game.isEmpty()) nativeSetenv("SATURNVALLEY_ACTIVE", game);
        if (getIntent().getBooleanExtra("select", false)) nativeSetenv("SATURNVALLEY_SELECT_ONCE", "1");
        String device = (Build.MANUFACTURER + " " + Build.MODEL + " " + Build.DEVICE).toLowerCase(java.util.Locale.ROOT);
        if (device.contains("ayn") && device.contains("thor")) nativeSetenv("SATURNVALLEY_TWO_SCREENS", "1");
        // A 120 Hz screen can then drop to 60 and save battery.
        if (Build.VERSION.SDK_INT >= 30) mSurface.getHolder().addCallback(new SurfaceHolder.Callback() {
            @Override public void surfaceCreated(SurfaceHolder holder) {}
            @Override public void surfaceDestroyed(SurfaceHolder holder) {}
            @Override public void surfaceChanged(SurfaceHolder holder, int format, int w, int h) {
                holder.getSurface().setFrameRate(60, Surface.FRAME_RATE_COMPATIBILITY_DEFAULT);
            }
        });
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
        resumed = false;
        holdAudio(false);
        if (companion != null) companion.pause();
        if (pad != null) pad.release();
        super.onPause();
    }

    final class Pad extends View {
        private final boolean secondary;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int[] keys = {KEYCODE_DPAD_LEFT,KEYCODE_DPAD_RIGHT,KEYCODE_DPAD_UP,KEYCODE_DPAD_DOWN,
            KEYCODE_X,KEYCODE_Z,KEYCODE_C,KEYCODE_V,KEYCODE_Q,KEYCODE_E,KEYCODE_ENTER,KEYCODE_SHIFT_RIGHT,KEYCODE_F1,KEYCODE_SHIFT_LEFT,KEYCODE_TAB,KEYCODE_R};
        private final String[] labels = {"","","","","A","B","X","Y","L","R","Start","Select","Menu","Run","FF","Rewind"};
        // Centre and half size of each button in pixels. The D-pad's four share one centre.
        private final float[] cx = new float[keys.length], cy = new float[keys.length],
                              rx = new float[keys.length], ry = new float[keys.length];
        // Rewind, the last one, is there while it is on in the menu.
        private int shown() { return keys.length - (rewind ? 0 : 1); }
        private final RectF rect = new RectF();
        private final Path arrow = new Path();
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
        void optionsChanged() {
            update(0);
            keys[13] = runKey();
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
            // Normal already fills the panel below the game.
            if (deck()) return Math.min(getWidth()/11.5f, (getHeight()-gameHeight)/3.9f) * (touchSize == 0 ? .84f : 1);
            return Math.min(getWidth()/10f, getHeight()/6.7f) * (touchSize == 0 ? .84f : touchSize == 1 ? 1 : 1.14f);
        }
        private void put(int i, float x, float y, float halfWidth, float halfHeight) {
            cx[i] = x;
            cy[i] = y;
            rx[i] = halfWidth*unit();
            ry[i] = halfHeight*unit();
        }
        private void placeButtons() {
            float u = unit(), w = getWidth(), h = getHeight(), mid = w/2;
            boolean deck = deck();
            // Below the game: one block under each thumb, shoulders above them
            // and the rest between. Over the game: the corners.
            float top = gameHeight + (h - gameHeight - 3.9f*u)/2;
            float side = deck ? 1.95f*u : 2*u, thumb = deck ? top + 2.35f*u : h - 2*u, gap = deck ? .86f*u : u;
            for (int i=0; i<4; ++i) put(i, side, thumb, .44f, 1.3f);
            put(4, w-side+gap, thumb, .48f, .48f);
            put(5, w-side, thumb+gap, .48f, .48f);
            put(6, w-side, thumb-gap, .48f, .48f);
            put(7, w-side-gap, thumb, .48f, .48f);
            if (deck) {
                float row = top + .55f*u;
                put(8, side, row, .95f, .29f);
                put(9, w-side, row, .95f, .29f);
                put(10, mid+.98f*u, thumb, .85f, .27f);
                put(11, mid-.98f*u, thumb, .85f, .27f);
                float step = rewind ? 1.24f*u : 1.3f*u, first = mid - step*(rewind ? 1.5f : 1);
                put(13, first, row, .56f, .29f);
                put(14, first+step, row, .56f, .29f);
                put(15, first+2*step, row, .56f, .29f);
                put(12, first+(rewind ? 3 : 2)*step, row, .56f, .29f);
            } else {
                put(8, u, .8f*u, .55f, .29f);
                put(9, w-u, .8f*u, .55f, .29f);
                put(10, w-4*u, h-.5f*u, .62f, .25f);
                put(11, 4*u, h-.5f*u, .62f, .25f);
                put(12, w-2.3f*u, .8f*u, .55f, .29f);
                put(13, 2.3f*u, .8f*u, .55f, .29f);
                put(14, 3.6f*u, .8f*u, .55f, .29f);
                put(15, w-3.6f*u, .8f*u, .55f, .29f);
            }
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
        private void shape(Canvas c, float x, float y, float halfWidth, float halfHeight, float corner, float inset, int color) {
            paint.setColor(color);
            rect.set(x-halfWidth+inset, y-halfHeight+inset, x+halfWidth-inset, y+halfHeight-inset);
            c.drawRoundRect(rect, corner-inset, corner-inset, paint);
        }
        @Override protected void onDraw(Canvas c) {
            float u = unit();
            if (!visible || u <= 0) return;
            placeButtons();
            boolean deck = deck();
            final int cream = 0xffffeac3, face = 0xff382c64, down = 0xffa75a38;
            paint.setStyle(Paint.Style.FILL);
            if (deck) {
                paint.setColor(0xff17132e);
                if (!secondary) c.drawRect(0, gameHeight, getWidth(), getHeight(), paint);
            }
            // Over the game the whole set is see-through.
            else c.saveLayerAlpha(0, 0, getWidth(), getHeight(), touchOpacity == 0 ? 80 : touchOpacity == 1 ? 140 : 225);
            float line = Math.max(2, u*.025f), arm = ry[0], half = rx[0], corner = .16f*u;
            shape(c, cx[0], cy[0], arm, half, corner, 0, cream);
            shape(c, cx[0], cy[0], half, arm, corner, 0, cream);
            shape(c, cx[0], cy[0], arm, half, corner, line, face);
            shape(c, cx[0], cy[0], half, arm, corner, line, face);
            for (int i=0; i<4; ++i) {
                float dx = i==0 ? -1 : i==1 ? 1 : 0, dy = i==2 ? -1 : i==3 ? 1 : 0;
                float x = cx[i] + dx*arm*.68f, y = cy[i] + dy*arm*.68f, r = .17f*u;
                paint.setColor((held & (1<<i)) != 0 ? 0xffff9d5c : cream);
                arrow.reset();
                arrow.moveTo(x+dx*r, y+dy*r);
                arrow.lineTo(x-dx*r*.6f+dy*r, y-dy*r*.6f+dx*r);
                arrow.lineTo(x-dx*r*.6f-dy*r, y-dy*r*.6f-dx*r);
                arrow.close();
                c.drawPath(arrow, paint);
            }
            for (int i=4; i<shown(); ++i) {
                int color = (held & (1<<i)) != 0 ? down : i < 6 ? 0xff7a3f86 : i < 8 ? 0xff6a62ad : face;
                shape(c, cx[i], cy[i], rx[i], ry[i], ry[i], 0, cream);
                shape(c, cx[i], cy[i], rx[i], ry[i], ry[i], line, color);
                paint.setColor(0xfffff5de);
                paint.setTextSize(u*(i<8 ? .42f : i<10 ? .34f : .26f));
                Companion.Art art = secondary && companion != null ? companion.art : null;
                if (art != null) { // in the game's letters
                    int scale = Math.max(1, Math.round(paint.getTextSize()/11));
                    art.text(c, labels[i], cx[i]-art.width(labels[i])*scale/2f, cy[i]-8*scale, scale, 0xfffff5de);
                } else c.drawText(labels[i], cx[i], cy[i]-(paint.ascent()+paint.descent())/2, paint);
            }
            if (!deck) c.restore();
        }
        private int hit(float px, float py) {
            placeButtons();
            float u = unit(), dx=(px-cx[0])/u, dy=(py-cy[0])/u;
            for (int i=4; i<8; ++i)
                if (Math.hypot(px-cx[i], py-cy[i]) < .6*u) return 1<<i;
            for (int i=8; i<shown(); ++i)
                if (Math.abs(px-cx[i]) < rx[i]+.08*u && Math.abs(py-cy[i]) < ry[i]+.14*u) return 1<<i;
            if (Math.abs(dx)<1.55 && Math.abs(dy)<1.55) {
                int mask=0;
                if (Math.abs(dx)>.27 && Math.abs(dx)>.45*Math.abs(dy)) mask |= dx<0 ? 1 : 2;
                if (Math.abs(dy)>.27 && Math.abs(dy)>.45*Math.abs(dx)) mask |= dy<0 ? 4 : 8;
                return mask;
            }
            return 0;
        }
        @Override public boolean onTouchEvent(MotionEvent event) {
            int action = event.getActionMasked();
            if (!secondary && (inMenu || companion.active())) return false;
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
