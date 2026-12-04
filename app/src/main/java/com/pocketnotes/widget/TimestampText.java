package com.pocketnotes.widget;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.Build;
import android.text.Spannable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.BackgroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.ReplacementSpan;
import android.text.style.StrikethroughSpan;
import android.text.style.StyleSpan;
import android.widget.TextView;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Timestamp tokens stay plain text on disk; the capsule is a display-only span. */
final class TimestampText {
    private static final Pattern TOKEN=Pattern.compile("⟨[^⟨⟩\\r\\n]{1,120}⟩");
    private static final float SCALE=0.90f, TINT=0.15f;
    private static final int FLAGS=Spanned.SPAN_EXCLUSIVE_EXCLUSIVE;
    private TimestampText(){}
    static String wrap(String value){return "⟨"+value+"⟩";}
    static int tint(int color){return (color&0xFFFFFF)|(Math.round(Color.alpha(color)*TINT)<<24);}

    private static Paint chipPaint(Paint base,boolean strike){
        Paint p=new Paint(base);
        p.setTextSize(base.getTextSize()*SCALE);
        Typeface face=base.getTypeface();
        if(Build.VERSION.SDK_INT>=28){
            int weight=face==null?400:face.getWeight();
            p.setTypeface(Typeface.create(face,Math.max(600,weight),face!=null&&face.isItalic()));
        }else if(face==null||!face.isBold())p.setFakeBoldText(true);
        p.setStrikeThruText(strike||base.isStrikeThruText());
        return p;
    }
    private static float horizontalPad(Paint p){return p.getTextSize()*0.34f;}
    private static float verticalPad(Paint p){return p.getTextSize()*0.10f;}
    private static String label(CharSequence text,int start,int end){
        return end-start>=2?text.subSequence(start+1,end-1).toString():text.subSequence(start,end).toString();
    }
    private static int chipWidth(Paint p,String label){
        return (int)Math.ceil(p.measureText(label)+2*horizontalPad(p));
    }

    /** An atomic inline run: Android can wrap before/after it, never through the capsule. */
    private static final class CapsuleSpan extends ReplacementSpan {
        private final boolean strike;
        CapsuleSpan(boolean strike){this.strike=strike;}
        @Override public int getSize(Paint base,CharSequence text,int start,int end,Paint.FontMetricsInt fm){
            Paint p=chipPaint(base,strike);
            if(fm!=null){
                Paint.FontMetricsInt normal=base.getFontMetricsInt(), chip=p.getFontMetricsInt();
                int above=(int)Math.floor(chip.ascent-verticalPad(p));
                int below=(int)Math.ceil(chip.descent+verticalPad(p));
                fm.ascent=Math.min(normal.ascent,above);fm.descent=Math.max(normal.descent,below);
                fm.top=Math.min(normal.top,fm.ascent);fm.bottom=Math.max(normal.bottom,fm.descent);
                fm.leading=normal.leading;
            }
            return chipWidth(p,label(text,start,end));
        }
        @Override public void draw(Canvas canvas,CharSequence text,int start,int end,float x,int top,int y,int bottom,Paint base){
            Paint p=chipPaint(base,strike);
            String value=label(text,start,end);
            Paint.FontMetrics metrics=p.getFontMetrics();
            float upper=y+metrics.ascent-verticalPad(p),lower=y+metrics.descent+verticalPad(p);
            float radius=(lower-upper)/2f;
            Paint fill=new Paint(Paint.ANTI_ALIAS_FLAG);fill.setColor(tint(p.getColor()));
            canvas.drawRoundRect(x,upper,x+chipWidth(p,value),lower,radius,radius,fill);
            canvas.drawText(value,x+horizontalPad(p),y,p);
        }
    }

    // These private span subclasses identify only our editor styling, never IME or pasted spans.
    private static final class EditorSize extends RelativeSizeSpan {EditorSize(){super(SCALE);}}
    private static final class EditorWeight extends StyleSpan {EditorWeight(){super(Typeface.BOLD);}}
    private static final class EditorTint extends BackgroundColorSpan {EditorTint(int color){super(color);}}

    private static void applyLocal(Spannable text,Paint paint,int maxWidth,boolean strike,int color){
        Matcher matcher=TOKEN.matcher(text);
        Paint chip=null;
        while(matcher.find()){
            int start=matcher.start(),end=matcher.end();
            if(chip==null)chip=chipPaint(paint,strike);
            if(maxWidth>0&&chipWidth(chip,label(text,start,end))<=maxWidth){
                text.setSpan(new CapsuleSpan(strike),start,end,FLAGS);
            }else{
                // A long timestamp in a narrow row must remain readable and wrap normally.
                // Keep the original delimiters and use a standard tinted text run instead.
                text.setSpan(new EditorSize(),start,end,FLAGS);
                text.setSpan(new EditorWeight(),start,end,FLAGS);
                text.setSpan(new EditorTint(tint(color)),start,end,FLAGS);
            }
        }
    }
    static CharSequence styled(String value,Paint paint,int maxWidth,boolean strike){
        return styled(value,paint,maxWidth,strike,paint.getColor());
    }
    private static CharSequence styled(String value,Paint paint,int maxWidth,boolean strike,int color){
        if(!TOKEN.matcher(value).find())return value;
        SpannableString text=new SpannableString(value);
        applyLocal(text,paint,maxWidth,strike,color);
        return text;
    }
    static int contentWidth(TextView view){
        return view.getWidth()-view.getCompoundPaddingLeft()-view.getCompoundPaddingRight();
    }
    static void styleEditor(android.widget.EditText view){
        Spannable text=view.getText();
        for(CapsuleSpan s:text.getSpans(0,text.length(),CapsuleSpan.class))text.removeSpan(s);
        for(EditorSize s:text.getSpans(0,text.length(),EditorSize.class))text.removeSpan(s);
        for(EditorWeight s:text.getSpans(0,text.length(),EditorWeight.class))text.removeSpan(s);
        for(EditorTint s:text.getSpans(0,text.length(),EditorTint.class))text.removeSpan(s);
        applyLocal(text,view.getPaint(),contentWidth(view),false,view.getCurrentTextColor());
    }
    static void preview(TextView view,String value,boolean strike){
        CharSequence styled=styled(value,view.getPaint(),contentWidth(view),strike,view.getCurrentTextColor());
        if(strike&&!value.isEmpty()){
            SpannableString text=new SpannableString(styled);
            text.setSpan(new StrikethroughSpan(),0,text.length(),FLAGS);styled=text;
        }
        view.setText(styled);
    }

    // Custom ReplacementSpan must never cross the RemoteViews process boundary.
    // In the existing bitmap-budget fallback use only framework parcelable spans.
    static SpannableString fallback(String value,int color,boolean strike){
        SpannableString text=new SpannableString(value);
        Matcher matcher=TOKEN.matcher(value);
        while(matcher.find()){
            int start=matcher.start(),end=matcher.end();
            text.setSpan(new RelativeSizeSpan(SCALE),start,end,FLAGS);
            text.setSpan(new StyleSpan(Typeface.BOLD),start,end,FLAGS);
            text.setSpan(new BackgroundColorSpan(tint(color)),start,end,FLAGS);
        }
        if(strike&&!value.isEmpty())text.setSpan(new StrikethroughSpan(),0,text.length(),FLAGS);
        return text;
    }
}
