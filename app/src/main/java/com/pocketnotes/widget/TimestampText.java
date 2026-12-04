package com.pocketnotes.widget;

import android.text.Spannable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.RelativeSizeSpan;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Plain-text timestamp delimiters survive autosave, upgrades and copy/paste. */
final class TimestampText {
    private static final Pattern TOKEN=Pattern.compile("⟨[^⟨⟩\\r\\n]{1,120}⟩");
    private static final float SCALE=0.85f;
    private TimestampText(){}
    static String wrap(String value){return "⟨"+value+"⟩";}
    // Use framework spans for RemoteViews serialization and StaticLayout rendering.
    static CharSequence styled(String value){
        Matcher matcher=TOKEN.matcher(value);
        if(!matcher.find())return value;
        SpannableString text=new SpannableString(value);
        do{text.setSpan(new RelativeSizeSpan(SCALE),matcher.start(),matcher.end(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);}
        while(matcher.find());
        return text;
    }
    // Only remove our own editor spans; leave IME composing and pasted formatting alone.
    private static final class EditorSizeSpan extends RelativeSizeSpan {
        EditorSizeSpan(){super(SCALE);}
    }
    static void styleEditor(Spannable text){
        for(EditorSizeSpan span:text.getSpans(0,text.length(),EditorSizeSpan.class))text.removeSpan(span);
        Matcher matcher=TOKEN.matcher(text);
        while(matcher.find())text.setSpan(new EditorSizeSpan(),matcher.start(),matcher.end(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }
}
