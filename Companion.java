package com.flyingpengz.saturnvalley;

import android.app.Presentation;
import android.content.Context;
import android.graphics.*;
import android.hardware.display.DisplayManager;
import android.view.*;
import android.widget.FrameLayout;
import android.widget.Toast;
import java.util.concurrent.atomic.AtomicInteger;
import static android.view.KeyEvent.*;

/** One SDL surface on the main display. This presentation is Android UI only. */
final class Companion implements DisplayManager.DisplayListener {
    private final Game game;
    private final DisplayManager displays;
    private Presentation window;
    private Dashboard dashboard;
    private Game.Pad controls;
    private final AtomicInteger requests = new AtomicInteger();
    private volatile boolean enabled;
    private volatile int cachedMap = -1;
    private boolean resumed;

    Companion(Game game) {
        this.game = game;
        displays = game.getSystemService(DisplayManager.class);
    }

    // SDL calls poll and update on its game thread. Only the UI thread owns views.
    int poll(boolean want) {
        if (enabled != want) {
            enabled = want;
            game.runOnUiThread(() -> {
                refresh();
                if (enabled && resumed && window == null)
                    Toast.makeText(game, "Waiting for a compatible second display", Toast.LENGTH_SHORT).show();
            });
        }
        int id = cachedMap;
        return id < 0 ? -1 : id | requests.getAndSet(0);
    }

    void update(int[] data, int[] pixels) {
        game.runOnUiThread(() -> {
            if (dashboard == null) return;
            if (pixels != null) {
                dashboard.map = Bitmap.createBitmap(pixels, 256, 224, Bitmap.Config.ARGB_8888);
                cachedMap = data[0];
            }
            dashboard.data = data;
            dashboard.invalidate();
        });
    }

    void resume() {
        if (resumed) return;
        resumed = true;
        displays.registerDisplayListener(this, null);
        refresh();
    }

    void pause() {
        if (!resumed) return;
        resumed = false;
        displays.unregisterDisplayListener(this);
        close();
    }

    boolean active() { return window != null; }
    @Override public void onDisplayAdded(int id) { refresh(); }
    @Override public void onDisplayRemoved(int id) { refresh(); }
    @Override public void onDisplayChanged(int id) { refresh(); }

    private void close() {
        Presentation old = window;
        window = null;
        cachedMap = -1;
        requests.set(0);
        if (controls != null) controls.release();
        if (dashboard != null) dashboard.release();
        controls = null;
        dashboard = null;
        if (old != null) {
            old.setOnDismissListener(null);
            old.dismiss();
            game.syncControls();
        }
    }

    private void refresh() {
        if (!resumed || !enabled || game.isFinishing()) {
            close();
            return;
        }
        Display primary = game.getWindow().getDecorView().getDisplay();
        if (primary == null) return;
        Display[] candidates = displays.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION);
        if (window != null) {
            for (Display d : candidates)
                if (d.isValid() && d.getState() != Display.STATE_OFF &&
                    d.getDisplayId() != primary.getDisplayId() &&
                    d.getDisplayId() == window.getDisplay().getDisplayId()) return;
            close();
        }
        for (Display d : candidates) {
            if (!d.isValid() || d.getState() == Display.STATE_OFF ||
                d.getDisplayId() == primary.getDisplayId()) continue;
            try {
                Presentation next = new Presentation(game, d);
                next.getWindow().addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
                Context context = next.getContext();
                FrameLayout frame = new FrameLayout(context);
                dashboard = new Dashboard(context);
                controls = game.new Pad(context, true);
                controls.setVisibility(View.GONE);
                frame.addView(dashboard, new FrameLayout.LayoutParams(-1,-1));
                frame.addView(controls, new FrameLayout.LayoutParams(-1,-1));
                next.setContentView(frame);
                next.setOnDismissListener(dialog -> { if (window == next) close(); });
                next.show();
                window = next;
                cachedMap = 0;
                game.syncControls();
                return;
            } catch (WindowManager.InvalidDisplayException | WindowManager.BadTokenException |
                     SecurityException | IllegalArgumentException unavailable) {
                // A display can disappear or deny presentation between enumeration and show.
                close();
            }
        }
    }

    private final class Dashboard extends View {
        private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Typeface bold = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD);
        private final String[] actions = {"Goods", "States", "Run", "FF", "F1"};
        private final RectF rect = new RectF();
        private int[] data = {0,0,0,0,0};
        private Bitmap map;
        private int pressed = -1;
        private float w,h,u;
        private boolean pad, zoom, holdingRun;

        Dashboard(Context context) {
            super(context);
            ink.setTypeface(bold);
            setBackgroundColor(0xff17132e);
        }

        @Override protected void onSizeChanged(int width,int height,int oldW,int oldH) {
            w = width;
            h = height;
            u = Math.min(w/400f,h/260f);
            if (controls != null) {
                FrameLayout.LayoutParams params = (FrameLayout.LayoutParams)controls.getLayoutParams();
                params.topMargin = Math.round(44*u);
                controls.setLayoutParams(params);
            }
        }

        private void panel(float x,float y,float width,float height,int color) {
            rect.set(x,y,x+width,y+height);
            ink.setColor(0xffffeac3);
            canvas.drawRoundRect(rect,5*u,5*u,ink);
            rect.inset(1.5f*u,1.5f*u);
            ink.setColor(color);
            canvas.drawRoundRect(rect,4*u,4*u,ink);
        }

        private Canvas canvas;
        private void text(String s,float x,float y,float size,int color,boolean center) {
            ink.setColor(color);
            ink.setTextSize(size*u);
            ink.setTextAlign(center ? Paint.Align.CENTER : Paint.Align.LEFT);
            canvas.drawText(s,x,y-(ink.ascent()+ink.descent())/2,ink);
        }

        @Override protected void onDraw(Canvas c) {
            canvas = c;
            int cream = 0xffffefd2, gold = 0xffffca79, mint = 0xff91edd3;
            text("SaturnValley",12*u,22*u,18,gold,false);
            panel(w-115*u,5*u,107*u,34*u,0xff473877);
            text(pad ? "Party" : "Touch pad",w-61*u,22*u,13,cream,true);
            if (pad) { canvas=null; return; }
            float top = 46*u, body = h-104*u, left = w*.51f;
            panel(8*u,top,left-12*u,body,0xff231f43);
            float cx = left/2+2*u, cy = top+body/2;
            boolean available = data[0]>0 && data[0]==cachedMap && map!=null;
            if (!available) zoom = false;
            if (zoom) {
                c.drawColor(0xff17132e);
                left = w;
                body = h;
                cx = w/2;
                cy = h/2;
            }
            if (available) {
                float scale = Math.min((left-21*u)/256,(body-10*u)/224);
                rect.set(cx-128*scale,cy-112*scale,cx+128*scale,cy+112*scale);
                ink.setColor(Color.WHITE);
                ink.setFilterBitmap(false);
                c.drawBitmap(map,null,rect,ink);
                float x=rect.left+data[1]*scale, y=rect.top+data[2]*scale;
                float phase=(android.os.SystemClock.uptimeMillis()%1500)/1500f;
                ink.setStyle(Paint.Style.STROKE);
                ink.setStrokeWidth(1.5f*u);
                ink.setColor(Color.argb((int)(180*(1-phase)),255,255,255));
                c.drawCircle(x,y,(6+phase*6)*u,ink);
                ink.setStyle(Paint.Style.FILL);
                ink.setColor(0xff241534);
                c.drawCircle(x,y,6*u,ink);
                ink.setColor(0xffff694b);
                c.drawCircle(x,y,4.5f*u,ink);
                ink.setColor(Color.WHITE);
                c.drawCircle(x,y,2*u,ink);
            } else {
                text("Town Map",cx,cy-12*u,16,gold,true);
                text(data[0]<0 ? "Find the map first" : (data[4]&16)!=0 ? "Choose a game" :
                     data.length==5 ? "Start your adventure" :
                     "Outside map area",cx,cy+12*u,12,cream,true);
            }
            if (zoom) { canvas=null; return; }
            {
                float x=left+4*u, width=w-x-8*u;
                panel(x,top,width,body,0xff231f43);
                int members = (data.length-5)/9;
                if (members==0) text("Party",x+width/2,cy,16,gold,true);
                float row = Math.min(60*u,(body-8*u)/Math.max(1,members));
                for (int i=0;i<members;i++) {
                    int k=5+i*9;
                    StringBuilder name=new StringBuilder();
                    for (int j=0;j<5 && data[k+j]!=0;j++) name.append((char)data[k+j]);
                    float y=top+4*u+row*i;
                    text(name.toString(),x+10*u,y+row*.28f,14,gold,false);
                    text("HP "+data[k+5]+"/"+data[k+6],x+10*u,y+row*.69f,12,cream,false);
                    text("PP "+data[k+7]+"/"+data[k+8],x+width*.53f,y+row*.69f,12,mint,false);
                }
            }
            for (int i=0;i<5;i++) {
                boolean active = i==pressed || (i==2 && (data[4]&2)!=0) ||
                    (i==3 && (data[4]&1)!=0) || (i==4 && (data[4]&4)!=0);
                float step=(w-8*u)/5;
                panel(8*u+i*step,h-50*u,step-8*u,42*u,active ? 0xff995337 : 0xff382c64);
                String label = i==2 && data[3]==0 ? "Run off" : actions[i];
                boolean blocked = (data[4]&16)!=0 || (i==0 && (data[4]&8)==0) || ((i==2 || i==3) && (data[4]&4)!=0);
                text(label,4*u+(i+.5f)*step,h-29*u,13,blocked ? 0xffa5a1b8 : active ? gold : cream,true);
            }
            canvas = null;
        }

        void release() {
            if (holdingRun) Game.onNativeKeyUp(KEYCODE_SHIFT_LEFT);
            holdingRun = false;
            pressed=-1;
            invalidate();
        }

        @Override public boolean onTouchEvent(MotionEvent event) {
            int action=event.getActionMasked();
            if (action==MotionEvent.ACTION_UP || action==MotionEvent.ACTION_CANCEL) {
                release();
                return true;
            }
            if (action!=MotionEvent.ACTION_DOWN) return true;
            float x=event.getX(), y=event.getY();
            if (zoom) {
                zoom=false;
                invalidate();
                return true;
            }
            if (y<44*u && x>w-120*u) {
                pad=!pad;
                controls.release();
                controls.setVisibility(pad ? VISIBLE : GONE);
                invalidate();
                return true;
            }
            if (!pad && y>=46*u && y<h-58*u && x<w*.51f && data[0]>0) {
                zoom=!zoom;
                invalidate();
                return true;
            }
            if (pad || y<h-52*u || x<4*u || x>=w-4*u) return true;
            if ((data[4]&16)!=0) return true;
            pressed=(int)((x-4*u)*5/(w-8*u));
            switch (pressed) {
            case 0: if ((data[4]&8)!=0) requests.getAndUpdate(v -> v|512); break;
            case 1: requests.getAndUpdate(v -> v|256); break;
            case 2:
                if (data[3]==0) Toast.makeText(game,"Enable Run in F1 > Enhancements",Toast.LENGTH_SHORT).show();
                else if (data[3]==2) requests.getAndUpdate(v -> v|2048);
                else {
                    holdingRun=true;
                    Game.onNativeKeyDown(KEYCODE_SHIFT_LEFT);
                }
                break;
            case 3: requests.getAndUpdate(v -> v|1024); break;
            case 4: Game.onNativeKeyDown(KEYCODE_F1); Game.onNativeKeyUp(KEYCODE_F1); break;
            }
            invalidate();
            return true;
        }
    }
}
