package com.pocketnotes.widget;

import android.appwidget.AppWidgetManager;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Bundle;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextDirectionHeuristics;
import android.text.TextPaint;
import android.util.DisplayMetrics;
import android.util.TypedValue;

/** Render text with the actual packaged Typeface before crossing the launcher process boundary. */
final class FontRenderer {
    private static final long MAX_SNAPSHOT_BYTES=6L*1024*1024;
    private static final long MAX_ROW_BYTES=2L*1024*1024;
    private final Context context;
    private final DisplayMetrics metrics;
    private final int widgetWidth;
    private final long budget;
    long usedBytes;
    int exactCount, fallbackCount;

    FontRenderer(Context c,int id){
        context=c;
        metrics=c.getResources().getDisplayMetrics();
        Bundle opts=AppWidgetManager.getInstance(c).getAppWidgetOptions(id);
        int min=opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH,0);
        int max=opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH,0);
        boolean landscape=c.getResources().getConfiguration().orientation==Configuration.ORIENTATION_LANDSCAPE;
        int widthDp=landscape && max>0?max:min;
        if(widthDp<=0) widthDp=180;
        widgetWidth=Math.min(metrics.widthPixels,dp(widthDp));
        // Keep comfortably below Android's total widget bitmap limit. Never truncate note content.
        budget=Math.min(MAX_SNAPSHOT_BYTES,4L*metrics.widthPixels*metrics.heightPixels);
    }
    private int dp(float value){return Math.round(value*metrics.density);}
    private Bitmap fallback(){fallbackCount++;return null;}

    Bitmap render(NoteData.Entry entry){
        int width=widgetWidth-dp(12)-(entry.check?dp(30):0);
        if(width<dp(16) || entry.text.length()>8192 || usedBytes>=budget) return fallback();
        TextPaint paint=new TextPaint(Paint.ANTI_ALIAS_FLAG|Paint.SUBPIXEL_TEXT_FLAG);
        paint.density=metrics.density;
        paint.setTypeface(NoteData.typeface(context,entry.font,entry.style));
        paint.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP,entry.size,metrics));
        paint.setColor(entry.textColor());
        paint.setStrikeThruText(entry.check&&entry.done);
        CharSequence text=TimestampText.styled(entry.text,paint,width,entry.check&&entry.done);
        StaticLayout layout=StaticLayout.Builder.obtain(text,0,text.length(),paint,width)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setTextDirection(TextDirectionHeuristics.FIRSTSTRONG_LTR)
                .setBreakStrategy(Layout.BREAK_STRATEGY_SIMPLE)
                .setIncludePad(true).build();
        int height=Math.max(1,layout.getHeight());
        long bytes=4L*width*height;
        if(bytes>MAX_ROW_BYTES || bytes>budget-usedBytes) return fallback();
        Bitmap bitmap=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);
        bitmap.setDensity(metrics.densityDpi);
        layout.draw(new Canvas(bitmap));
        usedBytes+=bitmap.getAllocationByteCount();
        exactCount++;
        return bitmap;
    }
}
