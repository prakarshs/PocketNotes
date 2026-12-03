package com.pocketnotes.widget;

import android.appwidget.AppWidgetManager;
import android.content.Context;
import android.content.Intent;
import android.util.TypedValue;
import android.view.View;
import android.widget.RemoteViews;
import android.widget.RemoteViewsService;

public class NotesListService extends RemoteViewsService {
    @Override public RemoteViewsFactory onGetViewFactory(Intent i) {
        return new Factory(getApplicationContext(),i.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,-1));
    }
    static final int ROW_VIEW_TYPES=3;
    // Resource-defined font families are loaded by the widget host, not sent as a Typeface object.
    // One renderer for both legacy and modern collection APIs.
    static RemoteViews renderRow(Context c, NoteData.Entry e) {
        int layout=e.font==4?R.layout.widget_row_montserrat:e.font==5?R.layout.widget_row_fira:R.layout.widget_row;
        RemoteViews v=new RemoteViews(c.getPackageName(),layout);
        v.setTextViewText(R.id.note_text,NotesWidget.styled(e.text,e,e.check&&e.done));
        v.setTextViewTextSize(R.id.note_text,TypedValue.COMPLEX_UNIT_SP,e.size);
        v.setTextViewTextSize(R.id.check_mark,TypedValue.COMPLEX_UNIT_SP,Math.min(24,e.size+3));
        v.setTextColor(R.id.note_text,e.textColor()); v.setTextColor(R.id.check_mark,e.textColor());
        v.setViewVisibility(R.id.check_mark,e.check?View.VISIBLE:View.GONE);
        v.setTextViewText(R.id.check_mark,e.done?"☑":"☐");
        Intent edit=new Intent().putExtra(NotesWidget.ROW,e.id).putExtra(NotesWidget.TAP_KIND,NotesWidget.TAP_EDIT);
        Intent check=new Intent().putExtra(NotesWidget.ROW,e.id).putExtra(NotesWidget.TAP_KIND,NotesWidget.TAP_CHECK);
        v.setOnClickFillInIntent(R.id.row_root,edit);
        v.setOnClickFillInIntent(R.id.note_text,edit);
        v.setOnClickFillInIntent(R.id.check_mark,check);
        v.setContentDescription(R.id.check_mark,e.check?(e.done?"Completed":"Not completed"):"");
        return v;
    }
    static final class Factory implements RemoteViewsFactory {
        final Context c; final int id; NoteData data;
        Factory(Context c,int id){this.c=c;this.id=id;data=NoteData.load(c,id);}
        public void onCreate(){}
        public void onDataSetChanged(){data=NoteData.load(c,id);}
        public void onDestroy(){}
        public int getCount(){return data.rows.size();}
        public RemoteViews getViewAt(int position){
            if(position<0||position>=data.rows.size())return null;
            NoteData.Entry e=data.rows.get(position);
            return renderRow(c,e);
        }
        public RemoteViews getLoadingView(){return null;}
        public int getViewTypeCount(){return ROW_VIEW_TYPES;}
        public long getItemId(int p){return data.rows.get(p).id.hashCode();}
        public boolean hasStableIds(){return true;}
    }
}
