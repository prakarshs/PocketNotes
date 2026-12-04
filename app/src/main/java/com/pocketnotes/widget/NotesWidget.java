package com.pocketnotes.widget;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.ComponentName;
import android.os.SystemClock;
import java.util.HashMap;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Build;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.StyleSpan;
import android.text.style.TypefaceSpan;
import android.text.style.StrikethroughSpan;
import android.widget.RemoteViews;

public class NotesWidget extends AppWidgetProvider {
    static final String TOGGLE = "com.pocketnotes.widget.TOGGLE";
    static final String ROW = "row_id";
    static final String TAP = "com.pocketnotes.widget.TAP";
    static final String DELETED = "com.pocketnotes.widget.WIDGET_DELETED";
    static final String TAP_KIND = "tap_kind";
    static final String TAP_EDIT = "edit";
    static final String TAP_CHECK = "check";
    private static final long DOUBLE_TAP_MS = 450;
    // Only user-initiated taps, no polling or delayed activity launch.
    private static final HashMap<Integer,Long> lastTaps = new HashMap<>();
    static int[] activeIds(Context c) {
        return AppWidgetManager.getInstance(c).getAppWidgetIds(new ComponentName(c,NotesWidget.class));
    }
    static boolean isActive(Context c,int id) {
        if(id == AppWidgetManager.INVALID_APPWIDGET_ID || id < 0) return false;
        for(int active:activeIds(c)) if(active==id) return true;
        return false;
    }
    private static Intent widgetEditorIntent(Context c,int id){
        // A separate editor task keeps widget Back navigation out of the dashboard task.
        return new Intent(c,EditorActivity.class)
                .setData(Uri.parse("pocketnotes://widget-editor/"+id))
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TASK);
    }
    private static void editOnDoubleTap(Context c,int id) {
        long now=SystemClock.elapsedRealtime();
        Long previous=lastTaps.remove(id);
        if(previous!=null && now-previous<=DOUBLE_TAP_MS) {
            Intent edit=widgetEditorIntent(c,id);
            try {
                c.startActivity(edit);
                android.util.Log.i("PocketNotes","v1.11 double tap widget="+id);
            } catch(SecurityException e) {
                android.util.Log.w("PocketNotes","Widget editor launch restricted; use pencil",e);
            }
        } else {
            lastTaps.put(id,now);
        }
    }
    // Normal app views already have the actual resource Typeface; do not overwrite it with a span.
    static CharSequence struck(String value, boolean strike) {
        CharSequence styled=TimestampText.styled(value);
        if(!strike || value.isEmpty()) return styled;
        SpannableString s = new SpannableString(styled);
        s.setSpan(new StrikethroughSpan(),0,s.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return s;
    }
    // Native-text safety fallback for unusually large widget snapshots.
    static CharSequence fallbackStyled(String value, NoteData.Entry e, boolean strike) {
        SpannableString s = new SpannableString(struck(value,strike));
        if (s.length() == 0) return s;
        int flags = Spanned.SPAN_EXCLUSIVE_EXCLUSIVE;
        s.setSpan(new TypefaceSpan(NoteData.FALLBACK_FAMILIES[e.font]),0,s.length(),flags);
        s.setSpan(new StyleSpan(e.style),0,s.length(),flags);
        return s;
    }
    // At zero there is no background image or drawable in the layout at all.
    // At nonzero opacity the image's RGB and alpha are independent operations.
    static RemoteViews backgroundViews(Context c, NoteData d) {
        RemoteViews v = new RemoteViews(c.getPackageName(), d.opacity==0
                ? R.layout.widget_clear_v16 : R.layout.widget_surface_v16);
        if(d.opacity!=0) {
            v.setInt(R.id.pn_surface,"setColorFilter",0xFF000000 | (d.backgroundRgb & 0xFFFFFF));
            v.setInt(R.id.pn_surface,"setImageAlpha",d.background() >>> 24);
        }
        return v;
    }
    private static String argb(int color) {
        return String.format(java.util.Locale.ROOT,"#%08X",color);
    }
    // Render the exact background RemoteViews locally, without the collection adapter.
    // Runs once on closing the Background dialog, not on every slider movement.
    static void diagnoseBackground(Context c,int id) {
        NoteData d=NoteData.load(c,id);
        android.graphics.Bitmap bitmap=null;
        try {
            android.view.View v=backgroundViews(c,d).apply(c,new android.widget.FrameLayout(c));
            int n=Math.max(128,Math.round(144*c.getResources().getDisplayMetrics().density));
            int spec=android.view.View.MeasureSpec.makeMeasureSpec(n,android.view.View.MeasureSpec.EXACTLY);
            v.measure(spec,spec);v.layout(0,0,n,n);
            bitmap=android.graphics.Bitmap.createBitmap(n,n,android.graphics.Bitmap.Config.ARGB_8888);
            v.draw(new android.graphics.Canvas(bitmap));
            int edge=bitmap.getPixel(1,1), middle=bitmap.getPixel(n/2,n/3);
            android.util.Log.i("PocketNotes", "v1.11 local render widget="+id+" expected="+argb(d.background())+" edge="+argb(edge)+" middle="+argb(middle)+" (local, not launcher)");
        } catch(RuntimeException e) {
            android.util.Log.w("PocketNotes","v1.11 local render failed for widget="+id,e);
        } finally { if(bitmap!=null)bitmap.recycle(); }
    }
    static void refresh(Context c, int id) {
        if(!isActive(c,id)) return;
        AppWidgetManager manager = AppWidgetManager.getInstance(c);
        if(NoteData.isDeleted(c,id)){
            lastTaps.remove(id);
            manager.updateAppWidget(id,new RemoteViews(c.getPackageName(),R.layout.widget_deleted));
            return;
        }
        NoteData d = NoteData.load(c,id);
        RemoteViews v = backgroundViews(c,d);
        v.setTextColor(R.id.edit,d.textColor()); v.setTextColor(R.id.empty,d.textColor());
        Intent edit = widgetEditorIntent(c,id);
        PendingIntent open = PendingIntent.getActivity(c,id,edit,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        // Direct activity fallback remains available from the small edit button.
        v.setOnClickPendingIntent(R.id.edit,open);
        Intent tap=new Intent(c,NotesWidget.class).setAction(TAP)
                .setData(Uri.parse("pocketnotes://tap/"+id))
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,id)
                .addFlags(Intent.FLAG_RECEIVER_FOREGROUND);
        PendingIntent tapIntent=PendingIntent.getBroadcast(c,id,tap,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        v.setOnClickPendingIntent(R.id.pn_root,tapIntent);
        v.setOnClickPendingIntent(R.id.pn_content,tapIntent);
        v.setOnClickPendingIntent(R.id.pn_note_area,tapIntent);
        v.setOnClickPendingIntent(R.id.empty,tapIntent);
        if (Build.VERSION.SDK_INT >= 31) {
            // Deliver the entire widget, including its collection, as one snapshot.
            // No legacy list adapter or separate data invalidation on modern Android.
            ModernCollection.attach(c, v, d, id);
        } else {
            Intent service = new Intent(c,NotesListService.class).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,id).setData(Uri.parse("pocketnotes://list/"+id));
            v.setRemoteAdapter(R.id.note_list,service);
        }
        v.setEmptyView(R.id.note_list,R.id.empty);
        Intent toggle = new Intent(c,NotesWidget.class).setAction(TOGGLE).setData(Uri.parse("pocketnotes://toggle/"+id)).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,id).addFlags(Intent.FLAG_RECEIVER_FOREGROUND);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | (android.os.Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0);
        v.setPendingIntentTemplate(R.id.note_list,PendingIntent.getBroadcast(c,id,toggle,flags));
        manager.updateAppWidget(id,v);
        android.util.Log.i("PocketNotes", "v1.11 submitted widget="+id+" adapter="+(Build.VERSION.SDK_INT>=31?"direct":"legacy")+" rows="+d.rows.size()+" layout="+(d.opacity==0?"clear":"surface")+" rgb="+ColorPickerDialog.hex(d.backgroundRgb)+" opacity="+d.opacity+" argb="+argb(d.background()));
        if (Build.VERSION.SDK_INT < 31) manager.notifyAppWidgetViewDataChanged(id,R.id.note_list);
    }
    // All text, formatting and checkbox edits must use the same modern snapshot path.
    static void refreshRows(Context c, int id) {
        if(!isActive(c,id)) return;
        if (NoteData.isDeleted(c,id) || Build.VERSION.SDK_INT >= 31) refresh(c,id);
        else AppWidgetManager.getInstance(c).notifyAppWidgetViewDataChanged(id,R.id.note_list);
    }
    // Keep API 31-only references in a separate class for older devices.
    private static final class ModernCollection {
        static void attach(Context c, RemoteViews views, NoteData data, int id) {
            FontRenderer renderer = new FontRenderer(c,id);
            RemoteViews.RemoteCollectionItems.Builder items =
                    new RemoteViews.RemoteCollectionItems.Builder()
                            .setViewTypeCount(NotesListService.ROW_VIEW_TYPES).setHasStableIds(true);
            for (NoteData.Entry entry : data.rows) {
                items.addItem(entry.id.hashCode(), NotesListService.renderRow(c,entry,renderer));
            }
            views.setRemoteAdapter(R.id.note_list,items.build());
            android.util.Log.i("PocketNotes", "v1.11 font rows widget="+id+" exact="+renderer.exactCount+" fallback="+renderer.fallbackCount+" bitmapBytes="+renderer.usedBytes);
        }
    }
    @Override public void onUpdate(Context c,AppWidgetManager m,int[] ids) { for(int id:ids) refresh(c,id); }
    @Override public void onAppWidgetOptionsChanged(Context c,AppWidgetManager m,int id,Bundle opts) { refresh(c,id); }
    @Override public void onDeleted(Context c,int[] ids) {
        for(int id:ids) {
            NoteData.remove(c,id);
            lastTaps.remove(id);
        }
        // Notify any visible editor/list; onResume also reconciles missed events.
        c.sendBroadcast(new Intent(DELETED).setPackage(c.getPackageName()));
    }
    @Override public void onReceive(Context c,Intent i) {
        if (Intent.ACTION_MY_PACKAGE_REPLACED.equals(i.getAction())) {
            AppWidgetManager manager=AppWidgetManager.getInstance(c);
            onUpdate(c,manager,manager.getAppWidgetIds(new android.content.ComponentName(c,NotesWidget.class)));
            return;
        }
        boolean tap=TAP.equals(i.getAction());
        if (!tap && !TOGGLE.equals(i.getAction())) { super.onReceive(c,i); return; }
        int id = i.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,-1);
        if(!isActive(c,id)||NoteData.isDeleted(c,id)) return;
        if(tap || TAP_EDIT.equals(i.getStringExtra(TAP_KIND))) {
            editOnDoubleTap(c,id);
            return;
        }
        lastTaps.remove(id);
        String key = i.getStringExtra(ROW);
        if(key == null) return;
        NoteData d = NoteData.load(c,id);
        for(NoteData.Entry e:d.rows) if(e.id.equals(key)) {
            if(e.check) { e.done=!e.done; d.save(c,id); refreshRows(c,id); }
            break;
        }
    }
}
