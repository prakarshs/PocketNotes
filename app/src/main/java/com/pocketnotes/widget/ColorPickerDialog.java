package com.pocketnotes.widget;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.ColorFilter;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import java.util.Locale;

/** Ordered 12 x 10 color palette with independent alpha; no external libraries. */
final class ColorPickerDialog {
    interface Result { void selected(int rgb, int opacity); }
    private static final int COLS=12, ROWS=10;
    private static final int[] BASE={0x00A3D7,0x0065FF,0x5427DA,0xAC30CF,0xDB2869,0xFF3516,0xFF6900,0xFFAB00,0xFFCC00,0xF5F600,0xD5E92D,0x75B944};
    private static final String[] NAMES={"Cyan","Blue","Indigo","Purple","Pink","Red","Orange","Amber","Gold","Yellow","Lime","Green"};
    private static final String[] TONES={"Very dark","Dark","Deep","Rich","Vivid","Soft","Light","Pastel","Pale"};
    private static final float[] AMOUNTS={.74f,.57f,.38f,.18f,0f,.20f,.40f,.60f,.80f};
    static String hex(int rgb) {return String.format(Locale.ROOT,"#%06X",rgb & 0xFFFFFF);}
    private static int dp(Context c,float n){return Math.round(n*c.getResources().getDisplayMetrics().density);}
    private static int mix(int a,int b,float t){return Color.rgb(Math.round(Color.red(a)*(1-t)+Color.red(b)*t),Math.round(Color.green(a)*(1-t)+Color.green(b)*t),Math.round(Color.blue(a)*(1-t)+Color.blue(b)*t));}
    private static int palette(int row,int col){
        if(row==0){int n=Math.round(255*(1-col/(float)(COLS-1)));return Color.rgb(n,n,n);}
        return mix(BASE[col],row<=5?Color.BLACK:Color.WHITE,AMOUNTS[row-1]);
    }
    static AlertDialog show(Activity a,String title,int initialRgb,int initialOpacity,Result result){
        final int[] rgb={initialRgb&0xFFFFFF},opacity={NoteData.clamp(initialOpacity,0,100)};
        LinearLayout panel=new LinearLayout(a);panel.setOrientation(LinearLayout.VERTICAL);panel.setPadding(dp(a,16),dp(a,10),dp(a,16),dp(a,6));
        LinearLayout grid=new LinearLayout(a);grid.setOrientation(LinearLayout.VERTICAL);
        panel.addView(grid,new LinearLayout.LayoutParams(-1,-2));
        Cell[] cells=new Cell[COLS*ROWS];
        LinearLayout summary=new LinearLayout(a);summary.setGravity(Gravity.CENTER_VERTICAL);summary.setPadding(0,dp(a,18),0,dp(a,4));
        Swatch sample=new Swatch(a);summary.addView(sample,new LinearLayout.LayoutParams(dp(a,44),dp(a,36)));
        TextView code=new TextView(a);code.setTextSize(15);code.setPadding(dp(a,12),0,0,0);summary.addView(code,new LinearLayout.LayoutParams(0,-2,1));
        TextView percent=new TextView(a);percent.setTextSize(16);summary.addView(percent);panel.addView(summary);
        TextView label=new TextView(a);label.setText("Opacity");panel.addView(label);
        SeekBar slider=new SeekBar(a);slider.setMax(100);slider.setProgress(opacity[0]);slider.setContentDescription("Opacity");
        AlphaTrack track=new AlphaTrack(a);slider.setProgressDrawable(track);panel.addView(slider,new LinearLayout.LayoutParams(-1,dp(a,48)));
        Runnable refresh=()->{
            sample.setColor(NoteData.withOpacity(rgb[0],opacity[0]));code.setText(hex(rgb[0]));percent.setText(opacity[0]+"%");track.setRgb(rgb[0]);slider.setThumbTintList(ColorStateList.valueOf(0xFF000000|rgb[0]));
            for(Cell cell:cells)if(cell!=null){cell.setSelected((cell.rgb&0xFFFFFF)==rgb[0]);cell.invalidate();}
        };
        for(int row=0;row<ROWS;row++){
            LinearLayout line=new LinearLayout(a);line.setOrientation(LinearLayout.HORIZONTAL);
            grid.addView(line,new LinearLayout.LayoutParams(-1,-2));
            for(int col=0;col<COLS;col++){
                Cell cell=new Cell(a,palette(row,col));cells[row*COLS+col]=cell;
                cell.setContentDescription((row==0?"Gray "+Math.round(100*(1-col/(float)(COLS-1)))+"%":TONES[row-1]+" "+NAMES[col])+", "+hex(cell.rgb));
                cell.setFocusable(true);cell.setOnClickListener(v->{rgb[0]=cell.rgb&0xFFFFFF;refresh.run();result.selected(rgb[0],opacity[0]);});
                line.addView(cell,new LinearLayout.LayoutParams(0,-2,1));
            }
        }
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar b,int progress,boolean user){opacity[0]=progress;refresh.run();if(user)result.selected(rgb[0],opacity[0]);}
            public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}
        });
        refresh.run();ScrollView scroll=new ScrollView(a);scroll.addView(panel);
        return new AlertDialog.Builder(a).setTitle(title).setView(scroll).setPositiveButton("Done",null).show();
    }
    private static final class Cell extends View {
        final int rgb;final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        Cell(Context c,int rgb){super(c);this.rgb=rgb;}
        @Override protected void onMeasure(int w,int h){int width=MeasureSpec.getSize(w);setMeasuredDimension(width,width);}
        @Override protected void onDraw(Canvas c){super.onDraw(c);p.setStyle(Paint.Style.FILL);p.setColor(rgb);c.drawRect(0,0,getWidth(),getHeight(),p);
            if(isSelected()||isFocused()){
                float inset=dp(getContext(),2);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(getContext(),4));p.setColor(Color.BLACK);c.drawRect(inset,inset,getWidth()-inset,getHeight()-inset,p);p.setStrokeWidth(dp(getContext(),2));p.setColor(Color.WHITE);c.drawRect(inset,inset,getWidth()-inset,getHeight()-inset,p);p.setStyle(Paint.Style.FILL);
            }
        }
    }
    private static void checker(Canvas c,Paint p,RectF r,int tile){
        p.setStyle(Paint.Style.FILL);p.setShader(null);
        for(int y=0;y<r.height();y+=tile)for(int x=0;x<r.width();x+=tile){p.setColor(((x/tile+y/tile)&1)==0?0xFFFFFFFF:0xFFCCCCCC);c.drawRect(r.left+x,r.top+y,Math.min(r.right,r.left+x+tile),Math.min(r.bottom,r.top+y+tile),p);}
    }
    private static final class AlphaTrack extends Drawable {
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);final Context context;int rgb;
        AlphaTrack(Context c){context=c;}
        void setRgb(int value){rgb=value&0xFFFFFF;invalidateSelf();}
        @Override public int getIntrinsicHeight(){return dp(context,16);}
        @Override public void draw(Canvas c){Rect b=getBounds();if(b.width()==0||b.height()==0)return;RectF r=new RectF(b.left,b.top,b.right,b.bottom);float radius=r.height()/2;Path path=new Path();path.addRoundRect(r,radius,radius,Path.Direction.CW);int count=c.save();c.clipPath(path);checker(c,p,r,Math.max(1,dp(context,6)));p.setShader(new LinearGradient(r.left,0,r.right,0,rgb,0xFF000000|rgb,Shader.TileMode.CLAMP));p.setColor(Color.WHITE);c.drawRect(r,p);p.setShader(null);c.restoreToCount(count);}
        @Override public void setAlpha(int alpha){} @Override public void setColorFilter(ColorFilter f){} @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    }
    static final class Swatch extends View {
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);int color;
        Swatch(Context c){super(c);}
        void setColor(int value){color=value;invalidate();}
        @Override protected void onDraw(Canvas c){super.onDraw(c);RectF r=new RectF(0,0,getWidth(),getHeight());checker(c,p,r,Math.max(1,dp(getContext(),6)));p.setColor(color);c.drawRect(r,p);p.setColor(0xFF888888);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(getContext(),1));c.drawRect(.5f,.5f,getWidth()-.5f,getHeight()-.5f,p);p.setStyle(Paint.Style.FILL);}
    }
}
