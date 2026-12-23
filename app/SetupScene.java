package com.flyingpengz.saturnvalley;

import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.*;
import android.widget.*;

// This view must work before there are any game assets to draw with.
final class SetupScene extends ViewGroup {
    private final Paint paint = new Paint();
    private final long start = SystemClock.uptimeMillis();
    private final int[] sky = {0xff161438,0xff201949,0xff30205f,0xff472974,
                               0xff653984,0xff984889,0xffe07089,0xffffac76};
    final TextView heading, status;
    final Button choose, play;
    final ProgressBar progress;
    private float unit;

    SetupScene(Context context) {
        super(context);
        setWillNotDraw(false);
        heading = new TextView(context);
        heading.setTextColor(0xffffbf81);
        heading.setTypeface(Typeface.DEFAULT_BOLD);
        heading.setGravity(Gravity.CENTER);
        addView(heading);
        status = new TextView(context);
        status.setTextColor(0xfffff5de);
        status.setGravity(Gravity.CENTER);
        status.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        addView(status);
        choose = button("Select EarthBound ROM", 0xffffc87d);
        play = button("Continue", 0xffc8c2ec);
        play.setVisibility(GONE);
        progress = new ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal);
        progress.setIndeterminate(true);
        progress.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(0xffffc87d));
        progress.setVisibility(GONE);
        addView(progress);
    }

    private Button button(String text, int color) {
        Button b = new Button(getContext());
        b.setAllCaps(false);
        b.setText(text);
        b.setTextColor(0xff21193d);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(color));
        b.setPadding(0,0,0,0);
        addView(b);
        return b;
    }

    void busy(boolean active) {
        choose.setVisibility(active ? INVISIBLE : VISIBLE);
        if (play.getVisibility() != GONE) play.setVisibility(active ? INVISIBLE : VISIBLE);
        progress.setVisibility(active ? VISIBLE : GONE);
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int w = MeasureSpec.getSize(widthSpec), h = MeasureSpec.getSize(heightSpec);
        setMeasuredDimension(w,h);
        unit = Math.min(w / 740f, h / 500f);
        measure(heading,640,50,26);
        measure(status,632,96,22);
        measure(choose,370,86,23);
        measure(play,170,86,23);
        measure(progress,460,48,0);
    }

    private void measure(View view, int width, int height, int text) {
        if (view instanceof TextView)
            ((TextView)view).setTextSize(TypedValue.COMPLEX_UNIT_PX,text*unit);
        view.measure(MeasureSpec.makeMeasureSpec(Math.round(width*unit),MeasureSpec.EXACTLY),
                     MeasureSpec.makeMeasureSpec(Math.round(height*unit),MeasureSpec.EXACTLY));
    }

    private void place(View v, int x, int y) {
        int l = (getWidth()-v.getMeasuredWidth())/2 + Math.round(x*unit);
        int t = getHeight()/2 + Math.round(y*unit);
        v.layout(l,t,l+v.getMeasuredWidth(),t+v.getMeasuredHeight());
    }

    @Override protected void onLayout(boolean changed,int l,int t,int r,int b) {
        place(heading,0,-34);
        place(status,0,12);
        place(choose,play.getVisibility()==GONE ? 0 : -96,111);
        place(play,192,111);
        place(progress,0,120);
    }

    private void box(Canvas c,int x,int y,int w,int h,int color) {
        paint.setColor(color);
        c.drawRect(x,y,x+w,y+h,paint);
    }

    @Override protected void onDraw(Canvas c) {
        if (unit<=0) return;
        int tick=(int)((SystemClock.uptimeMillis()-start)/50);
        int half=(int)(getWidth()/(2*unit))+1;
        c.save();
        c.drawColor(0xff161632);
        box(c,0,0,getWidth(),getHeight()/2,0xff161438);
        c.translate(getWidth()/2f,getHeight()/2f-250*unit);
        c.scale(unit,unit);
        paint.setAntiAlias(false);
        box(c,-half,0,2*half,500,0xff161632);
        for (int i=0;i<8;i++) box(c,-half,i*40,2*half,40,sky[i]);
        for (int i=0;i<half/5;i++) {
            int x=(i*173+tick/5)%(2*half)-half, y=(i*i*17+i*47)%230;
            if (y>118 && y<200 && Math.abs(x)<262) continue; // keep the title clear
            box(c,x,y,3,3,0xffffdfb0);
            if ((i+tick/9)%9==0) {
                box(c,x-3,y,9,3,0xfffff6cf);
                box(c,x,y-3,3,9,0xfffff6cf);
            }
        }
        for (int i=-19;i<=19;i++) box(c,i*4-4,72-i,8,5,0xfff79081);
        for (int i=-10;i<=10;i++) {
            int w=0;
            while (w*w+i*i<104) w++;
            box(c,-w*4,68+i*4,8*w,4,i < -4 ? 0xffffeb9f : i < 2 ? 0xffffb86e : 0xffec7375);
        }
        for (int i=-19;i<=19;i++) box(c,i*4-4,83-i-i*i/32,8,5,0xffffeaca);
        for (int i=0;i*8<2*half;i++) {
            int x=i*8-half;
            int y=214+4*Math.abs(i%32-16);
            box(c,x,y,8,500-y,0xff643577);
            y=254+4*Math.abs((i+5)%23-11);
            box(c,x,y,8,500-y,0xff362959);
            y=300+4*Math.abs(i%26-13);
            box(c,x,y,8,500-y,0xff161632);
            if (i%5==0) for (int k=1;k<=5;k++) box(c,x-k*4,y-54+k*10,8*k,11,0xff161632);
        }
        paint.setAntiAlias(true);
        paint.setTypeface(Typeface.MONOSPACE);
        paint.setFakeBoldText(true);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(64);
        paint.setColor(0xff291937);
        c.drawText("SaturnValley",0,182,paint);
        paint.setColor(0xffffefb2);
        c.drawText("SaturnValley",0,176,paint);
        box(c,-340,202,680,264,0xff100e26);
        box(c,-336,206,672,256,0xffffefd1);
        box(c,-332,210,664,248,0xff191832);
        c.restore();
        postInvalidateDelayed(50);
    }
}
