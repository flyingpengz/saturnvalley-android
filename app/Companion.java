package com.flyingpengz.saturnvalley;

import android.app.Presentation;
import android.content.Context;
import android.graphics.*;
import android.hardware.display.DisplayManager;
import android.view.*;
import android.widget.FrameLayout;
import android.widget.Toast;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicInteger;
import static android.view.KeyEvent.*;

/** One SDL surface on the main display. This presentation is Android UI only. */
final class Companion implements DisplayManager.DisplayListener {
    private final Game game;
    private final DisplayManager displays;
    private Presentation window;
    private Dashboard dashboard;
    private Game.Pad controls;
    private View shade;
    private final AtomicInteger requests = new AtomicInteger();
    private volatile boolean enabled;
    private volatile int cachedMap = -1;
    private boolean resumed;
    Art art;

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
            // Only the map's marker moves by itself.
            if (pixels == null && Arrays.equals(data, dashboard.data) && !dashboard.mapReady()) return;
            if (pixels != null) {
                dashboard.map = Bitmap.createBitmap(pixels, 256, 224, Bitmap.Config.ARGB_8888);
                dashboard.border = border(pixels);
                cachedMap = data[0];
            }
            dashboard.data = data;
            dashboard.invalidate();
        });
    }

    private final Bitmap[] fights = new Bitmap[2]; // one is drawn while the game fills the other
    private int fight;
    private final java.util.concurrent.atomic.AtomicBoolean fightWaits = new java.util.concurrent.atomic.AtomicBoolean();

    /** The battle's moving background, or null when it is over. */
    void updateBattle(int[] picture) {
        if (picture == null) {
            game.runOnUiThread(() -> { if (dashboard != null) dashboard.showFight(null); });
            return;
        }
        if (window == null || !fightWaits.compareAndSet(false, true)) return;
        int next = 1-fight;
        if (fights[next] == null) fights[next] = Bitmap.createBitmap(256, 224, Bitmap.Config.ARGB_8888);
        fights[next].setPixels(picture, 0, 256, 0, 0, 256, 224);
        fight = next;
        game.runOnUiThread(() -> {
            if (dashboard != null) dashboard.showFight(fights[next]);
            fightWaits.set(false);
        });
    }

    /** The checks around a map, to carry on past its edge, or null for a map without them. */
    private static BitmapShader border(int[] map) {
        int[] tile = new int[256];
        for (int y=0;y<16;y++)
            for (int x=0;x<16;x++) tile[y*16+x] = map[(y&7)*256+(x+(y&8))%16];
        for (int y=0;y<224;y=y==7 ? 216 : y+1)
            for (int x=0;x<256;x++)
                if (map[y*256+x]!=tile[(y&15)*16+(x&15)]) return null;
        return new BitmapShader(Bitmap.createBitmap(tile,16,16,Bitmap.Config.ARGB_8888),Shader.TileMode.REPEAT,Shader.TileMode.REPEAT);
    }

    void updateArt(int[] sizes, int[] pixels) {
        game.runOnUiThread(() -> {
            art = new Art(sizes, pixels);
            if (dashboard != null) dashboard.invalidate();
            if (controls != null) controls.invalidate();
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

    void applyOptions() {
        if (shade != null) shade.setBackgroundColor(game.secondScreenShade());
        if (controls != null) controls.optionsChanged();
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
        shade = null;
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
                // Darkens everything below it and lets touches through.
                shade = new View(context);
                frame.addView(shade, new FrameLayout.LayoutParams(-1,-1));
                applyOptions();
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

    /** The game's letters, window frame and party, as android_companion.c lays them out. */
    static final class Art {
        private static final int LETTERS = 95, FRAME_Y = 96, PEOPLE_Y = 120, PEOPLE_STEP = 40;
        static final int MR_SATURN = 4;
        private final Bitmap sheet;
        private final int[] sizes;
        private final Paint plain = new Paint(), tinted = new Paint();
        private final Rect from = new Rect();
        private final RectF to = new RectF();
        private int tint;

        Art(int[] sizes, int[] pixels) {
            this.sizes = sizes;
            sheet = Bitmap.createBitmap(pixels, 256, pixels.length / 256, Bitmap.Config.ARGB_8888);
            plain.setFilterBitmap(false);
            tinted.setFilterBitmap(false);
        }

        private static int letter(char ch) { return ch >= ' ' && ch <= '~' ? ch - ' ' : '?' - ' '; }

        /** In the font's own pixels. */
        int width(String s) {
            int total = 0;
            for (int i=0; i<s.length(); i++) total += sizes[letter(s.charAt(i))] + 1;
            return Math.max(0, total - 1);
        }

        /** The letters are 16 pixels high, with p screen pixels for each. */
        void text(Canvas c, String s, float x, float y, int p, int color) {
            if (tint != color) {
                tint = color;
                tinted.setColorFilter(new PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN));
            }
            x = Math.round(x);
            y = Math.round(y);
            for (int i=0; i<s.length(); i++) {
                int n = letter(s.charAt(i)), wide = sizes[n];
                from.set(n%16*16, n/16*16, n%16*16+wide, n/16*16+16);
                to.set(x, y, x+wide*p, y+16*p);
                c.drawBitmap(sheet, from, to, tinted);
                x += (wide+1)*p;
            }
        }

        void frame(Canvas c, RectF box, int p, int alpha) {
            plain.setAlpha(alpha);
            float[] x = {box.left, box.left+8*p, box.right-8*p, box.right};
            float[] y = {box.top, box.top+8*p, box.bottom-8*p, box.bottom};
            int[] cut = {0, 8, 9, 17};
            for (int j=0; j<3; j++)
                for (int i=0; i<3; i++) {
                    from.set(cut[i], FRAME_Y+cut[j], cut[i+1], FRAME_Y+cut[j+1]);
                    to.set(x[i], y[j], x[i+1], y[j+1]);
                    c.drawBitmap(sheet, from, to, plain);
                }
        }

        /** Standing with the feet at the bottom. */
        void person(Canvas c, int place, float middle, float bottom, int p, int alpha) {
            int wide = sizes[LETTERS+2*place], high = sizes[LETTERS+2*place+1];
            plain.setAlpha(alpha);
            float left = Math.round(middle-wide*p/2f);
            from.set(place*PEOPLE_STEP, PEOPLE_Y, place*PEOPLE_STEP+wide, PEOPLE_Y+high);
            to.set(left, bottom-high*p, left+wide*p, bottom);
            c.drawBitmap(sheet, from, to, plain);
        }
    }

    private final class Dashboard extends View {
        private static final int PARTY = 7, STRIDE = 11; // as in android_companion.c
        private static final int CREAM = 0xffffefd2, GOLD = 0xffffca79, MINT = 0xff91edd3, GREY = 0xff8f8b9c, RED = 0xffff7b6b;
        private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
        // The row of buttons: the game's own pages, or what More opens.
        private static final int GOODS = 0, PSI = 1, EQUIP = 2, MORE = 3, STATES = 4, RUN = 5, FF = 6, PAD = 7, MENU = 8, CLOSE = 9;
        private final String[] names = {"Goods", "PSI", "Equip", "More", "States", "Run", "FF", "Pad", "Menu", "Close"};
        private final int[] shortcuts = {GOODS, PSI, EQUIP, MORE}, extras = {STATES, RUN, FF, PAD, MENU, CLOSE};
        private final int[] onlyMore = {MORE}, inFight = {STATES, FF, PAD, MENU}; // the ones that work there
        private final RectF rect = new RectF();
        private int[] data = new int[PARTY];
        private Bitmap map;
        private BitmapShader border;
        private final Matrix borderSize = new Matrix();
        private int pressed = -1;
        // One pixel of the letters and frames is p pixels on this display.
        private int w,h,p=1,mapScale=1;
        private boolean pad, zoom, more, holdingRun;
        private int runKey;
        private final RectF mapBox = new RectF(), rowBox = new RectF(), partyBox = new RectF(), padBox = new RectF();
        private final Paint backdrop = new Paint();
        private static final long FADE = 400;
        private final RectF fightRow = new RectF(), fightBox = new RectF();
        private Bitmap fightPicture;
        private boolean fighting;
        private long fightChanged;

        Dashboard(Context context) { super(context); }

        // Laid out for the AYN Thor's 1240x1080 at four pixels for one. Other
        // displays get the largest whole size that fits and share out the rest.
        @Override protected void onSizeChanged(int width,int height,int oldW,int oldH) {
            w = width;
            h = height;
            p = Math.max(1,Math.min(w/310,h/262));
            float gap = 2*p, row = 48*p;
            mapScale = Math.max(1,(int)Math.min((w-3*gap-(98+12)*p)/256f,(h-3*gap-row-12*p)/224f));
            float mapW = 256*mapScale+12*p, mapH = 224*mapScale+12*p;
            // Up to the edges, with taller buttons and some room around the map.
            float spare = Math.max(0,h-3*gap-row-mapH), taller = Math.min(spare,16*p);
            row += taller;
            mapH += Math.min(spare-taller,24*p);
            float high = mapH+gap+row;
            float side = Math.min(w-3*gap-mapW,150*p), left = Math.round((w-mapW-gap-side)/2), top = Math.round((h-high)/2);
            mapBox.set(left,top,left+mapW,top+mapH);
            rowBox.set(left,mapBox.bottom+gap,mapBox.right,top+high);
            high = Math.max(high,232*p);
            top = Math.round((h-high)/2);
            partyBox.set(mapBox.right+gap,top,mapBox.right+gap+side,top+high);
            fightRow.set(mapBox.left,h-gap-36*p,partyBox.right,h-gap);
            int cover = Math.max((w+255)/256,(h+223)/224);
            fightBox.set((w-256*cover)/2,(h-224*cover)/2,(w+256*cover)/2,(h+224*cover)/2);
            padBox.set(w-80*p-gap,gap,w-gap,gap+32*p);

            Bitmap tile = Bitmap.createBitmap(new int[]{0xff1d1838,0xff17132e,0xff17132e,0xff1d1838},2,2,Bitmap.Config.ARGB_8888);
            BitmapShader checks = new BitmapShader(tile,Shader.TileMode.REPEAT,Shader.TileMode.REPEAT);
            Matrix size = new Matrix();
            size.setScale(16*p,16*p);
            checks.setLocalMatrix(size);
            backdrop.setShader(checks);
            backdrop.setFilterBitmap(false);
            if (controls != null) {
                FrameLayout.LayoutParams params = (FrameLayout.LayoutParams)controls.getLayoutParams();
                params.topMargin = 38*p;
                controls.setLayoutParams(params);
            }
        }

        private Canvas canvas;
        private void left(String s,float x,float y,int color) { art.text(canvas,s,x,y,p,color); }
        private void right(String s,float x,float y,int color) { left(s,x-art.width(s)*p,y,color); }
        private void middle(String s,float x,float y,int color) { left(s,x-art.width(s)*p/2f,y,color); }
        /** A flat plate with its corners off, so that only the map and the party have frames. */
        private void plate(RectF b,int color) {
            ink.setStyle(Paint.Style.FILL);
            ink.setColor(color);
            canvas.drawRect(b.left+p,b.top,b.right-p,b.bottom,ink);
            canvas.drawRect(b.left,b.top+p,b.right,b.bottom-p,ink);
        }
        private void button(String s,RectF box,int color) {
            plate(box,0xff2c2650);
            middle(s,box.centerX(),box.centerY()-8*p,color);
        }

        void showFight(Bitmap picture) {
            if (fighting != (picture!=null)) {
                fighting = picture!=null;
                fightChanged = android.os.SystemClock.uptimeMillis();
                zoom = more = false;
            }
            if (picture!=null) fightPicture = picture;
            invalidate();
        }

        /** The battle fades over the map and party, with a row of its own. */
        private void drawFight() {
            long since = android.os.SystemClock.uptimeMillis()-fightChanged;
            int alpha = since>=FADE ? 255 : (int)(255*since/FADE);
            if (!fighting) alpha = 255-alpha;
            if (fightPicture==null || alpha==0) return;
            if (alpha<255) canvas.saveLayerAlpha(0,0,w,h,alpha);
            ink.setColor(Color.WHITE);
            ink.setFilterBitmap(false);
            canvas.drawBitmap(fightPicture,null,fightBox,ink);
            drawRow(inFight);
            if (alpha<255) {
                canvas.restore();
                invalidate();
            }
        }

        private boolean mapReady() { return data[0]>0 && data[0]==cachedMap && map!=null; }

        private void drawMap(float left,float top,int scale) {
            rect.set(left,top,left+256*scale,top+224*scale);
            ink.setColor(Color.WHITE);
            ink.setFilterBitmap(false);
            canvas.drawBitmap(map,null,rect,ink);
            float x = left+data[1]*scale, y = top+data[2]*scale, u = .8f*p;
            float phase = (android.os.SystemClock.uptimeMillis()%1500)/1500f;
            ink.setStyle(Paint.Style.STROKE);
            ink.setStrokeWidth(1.5f*u);
            ink.setColor(Color.argb((int)(180*(1-phase)),255,255,255));
            canvas.drawCircle(x,y,(6+phase*6)*u,ink);
            ink.setStyle(Paint.Style.FILL);
            ink.setColor(0xff241534);
            canvas.drawCircle(x,y,6*u,ink);
            ink.setColor(0xffff694b);
            canvas.drawCircle(x,y,4.5f*u,ink);
            ink.setColor(Color.WHITE);
            canvas.drawCircle(x,y,2*u,ink);
        }

        private void drawParty() {
            int members = Math.min(4,(data.length-PARTY)/STRIDE);
            art.frame(canvas,partyBox,p,255);
            float line = 13*p, high = 44*p, x = partyBox.left, end = partyBox.right-9*p;
            for (int i=0;i<members;i++) {
                int k = PARTY+i*STRIDE, hp = data[k+5], most = data[k+6];
                StringBuilder name = new StringBuilder();
                for (int j=0;j<5 && data[k+j]!=0;j++) name.append((char)data[k+j]);
                float first = partyBox.top+7*p+i*high;
                art.person(canvas,i,x+19*p,first+27*p,p,hp==0 ? 90 : 255);
                middle("Lv"+data[k+9],x+19*p,first+2*line,GREY);
                left(name.toString(),x+34*p,first,GOLD);
                left("HP",x+34*p,first+line,GREY);
                right(hp+"/"+most,end,first+line,hp*5<=most ? RED : CREAM);
                left("PP",x+34*p,first+2*line,GREY);
                right(data[k+7]+"/"+data[k+8],end,first+2*line,MINT);
            }
            float money = partyBox.bottom-9*p-2*line-3*p;
            left("Hand",x+9*p,money,GREY);
            right("$"+data[5],end,money,CREAM);
            left("Bank",x+9*p,money+line,GREY);
            right("$"+data[6],end,money+line,CREAM);
        }

        @Override protected void onDraw(Canvas c) {
            canvas = c;
            c.drawRect(0,0,w,h,backdrop);
            if (art==null) return; // sent with the first update
            if ((data[4]&16)!=0) { // the main menu
                art.person(c,Art.MR_SATURN,w/2f,h/2f+8*p,3*p,255);
                middle("Choose a game",w/2f,h/2f+18*p,CREAM);
                return;
            }
            if (pad) {
                left("SaturnValley",12*p,padBox.centerY()-8*p,GOLD);
                button("Party",padBox,CREAM);
                return;
            }
            if (!fighting || android.os.SystemClock.uptimeMillis()-fightChanged<FADE) drawPlaces();
            drawFight();
        }

        private void drawPlaces() {
            Canvas c = canvas;
            boolean available = mapReady();
            if (!available) zoom = false;
            if (zoom) {
                int scale = Math.max(1,Math.min(w/256,h/224));
                drawMap((w-256*scale)/2,(h-224*scale)/2,scale);
                return;
            }
            if (data.length==PARTY) { // the title screen, naming the party, or between two bosses
                rect.set(mapBox.left,mapBox.top,partyBox.right,mapBox.bottom);
                art.frame(c,rect,p,255);
                art.person(c,Art.MR_SATURN,rect.centerX(),rect.centerY()+4*p,3*p,255);
                middle((data[4]&64)!=0 ? "Boss rush" : "Start your adventure",rect.centerX(),rect.centerY()+14*p,CREAM);
                drawRow(fighting ? shortcuts : row());
                return;
            }
            art.frame(c,mapBox,p,255);
            if (available) {
                float x = mapBox.left+6*p, y = Math.round(mapBox.centerY()-112*mapScale);
                if (border!=null) {
                    borderSize.setScale(mapScale,mapScale);
                    borderSize.postTranslate(x,y);
                    border.setLocalMatrix(borderSize);
                    ink.setStyle(Paint.Style.FILL);
                    ink.setColor(Color.WHITE);
                    ink.setFilterBitmap(false);
                    ink.setShader(border);
                    c.drawRect(x,mapBox.top+6*p,x+256*mapScale,mapBox.bottom-6*p,ink);
                    ink.setShader(null);
                }
                drawMap(x,y,mapScale);
            }
            else {
                float x = mapBox.centerX(), y = mapBox.centerY();
                art.person(c,Art.MR_SATURN,x,y+4*p,2*p,255);
                middle(data[0]<0 ? "No Town Map yet" : "This place is not on the map",x,y+12*p,CREAM);
            }
            drawParty();
            drawRow(fighting ? shortcuts : row());
        }

        private int[] row() {
            return fighting ? inFight : more ? extras : data.length==PARTY ? onlyMore : shortcuts;
        }

        /** More is always in the corner. */
        private RectF buttonBox(int[] row, int i) {
            if (row==inFight) {
                float wide = (fightRow.width()+2*p)/row.length;
                rect.set(Math.round(fightRow.left+i*wide),fightRow.top,Math.round(fightRow.left+(i+1)*wide-2*p),fightRow.bottom);
                return rect;
            }
            float gap = 2*p, x = data.length==PARTY ? partyBox.right-rowBox.width() : rowBox.left, y = rowBox.top;
            if (row==extras) {
                float wide = (rowBox.width()+gap)/3, high = (rowBox.height()+gap)/2;
                rect.set(Math.round(x+i%3*wide),y+i/3*high,Math.round(x+(i%3+1)*wide-gap),y+(i/3+1)*high-gap);
                return rect;
            }
            float wide = (rowBox.width()+gap)/4;
            int at = row[i]==MORE ? 3 : i;
            rect.set(Math.round(x+at*wide),y,Math.round(x+(at+1)*wide-gap),rowBox.bottom);
            return rect;
        }

        /** Not for a menu or battle that is open: the buttons keep their look while the game goes on. */
        private boolean unavailable(int button) {
            return button==PSI ? (data[4]&32)==0 : button==RUN && data[3]==0;
        }

        private void drawRow(int[] row) {
            for (int i=0;i<row.length;i++) {
                int b = row[i];
                boolean active = b==pressed || (b==RUN && (data[4]&2)!=0) || (b==FF && (data[4]&1)!=0);
                button(names[b],buttonBox(row,i),unavailable(b) ? GREY : active ? GOLD : CREAM);
            }
        }

        private void togglePad() {
            pad=!pad;
            controls.release();
            controls.setVisibility(pad ? VISIBLE : GONE);
            invalidate();
        }

        void release() {
            if (holdingRun) Game.onNativeKeyUp(runKey);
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
            if ((data[4]&16)!=0) return true;
            float x=event.getX(), y=event.getY();
            if (zoom) {
                zoom=false;
                invalidate();
                return true;
            }
            if (pad && padBox.contains(x,y)) {
                togglePad();
                return true;
            }
            if (!pad && !fighting && mapBox.contains(x,y) && data[0]>0) {
                zoom=!zoom;
                invalidate();
                return true;
            }
            if (pad) return true;
            int[] row = row();
            for (int i=0;i<row.length;i++)
                if (buttonBox(row,i).contains(x,y)) {
                    press(row[i]);
                    break;
                }
            return true;
        }

        private void press(int button) {
            // Goods, PSI and Equip open only while walking around, and the settings stop Run and FF.
            if (button<=EQUIP && ((data[4]&12)!=8 || unavailable(button))) return;
            if ((button==RUN || button==FF) && (data[4]&4)!=0) return;
            pressed = button;
            switch (button) {
            case GOODS: requests.getAndUpdate(v -> v|512); break;
            case PSI: requests.getAndUpdate(v -> v|4096); break;
            case EQUIP: requests.getAndUpdate(v -> v|8192); break;
            case MORE: more = true; break;
            case CLOSE: more = false; break;
            case STATES:
                more = false;
                requests.getAndUpdate(v -> v|256);
                break;
            case RUN:
                if (data[3]==0) Toast.makeText(game,"Turn on Run button in Menu > Controls",Toast.LENGTH_SHORT).show();
                else if (data[3]==2) requests.getAndUpdate(v -> v|2048);
                else {
                    holdingRun = true;
                    runKey = game.runKey();
                    Game.onNativeKeyDown(runKey);
                }
                break;
            case FF: requests.getAndUpdate(v -> v|1024); break;
            case PAD:
                more = false;
                togglePad();
                return;
            case MENU:
                more = false;
                Game.onNativeKeyDown(KEYCODE_F1);
                Game.onNativeKeyUp(KEYCODE_F1);
                break;
            }
            invalidate();
        }
    }
}
