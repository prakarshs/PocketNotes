package com.pocketnotes.widget;

import android.app.Activity;
import android.app.AlertDialog;
import android.appwidget.AppWidgetManager;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.*;

/** Launcher entry point. A dashboard-launched editor sits above this activity. */
public class HomeActivity extends Activity {
    private static final int INK=0xFF292522, BG=0xFFF7F4EE, ACCENT=0xFF765131;
    private LinearLayout root;
    private final BroadcastReceiver widgetDeleted=new BroadcastReceiver(){
        @Override public void onReceive(Context c,Intent i){if(!isFinishing())showHome();}
    };
    @Override protected void onCreate(Bundle state){
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
    }
    @Override protected void onStart(){
        super.onStart();
        IntentFilter filter=new IntentFilter(NotesWidget.DELETED);
        if(Build.VERSION.SDK_INT>=33)registerReceiver(widgetDeleted,filter,Context.RECEIVER_NOT_EXPORTED);
        else registerReceiver(widgetDeleted,filter);
    }
    @Override protected void onStop(){unregisterReceiver(widgetDeleted);super.onStop();}
    @Override protected void onResume(){super.onResume();showHome();}
    private boolean valid(int id){return NotesWidget.isActive(this,id)&&!NoteData.isDeleted(this,id);}
    private void openWidget(int id){
        if(!valid(id)){showHome();return;}
        // No NEW_TASK flag: Back returns to this dashboard.
        startActivity(new Intent(this,EditorActivity.class).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,id));
    }
    private void showNoteMenu(View anchor,int id){
        if(!valid(id)){showHome();return;}
        PopupMenu menu=new PopupMenu(this,anchor,Gravity.END);
        menu.getMenu().add(0,1,0,"Rename");
        menu.getMenu().add(0,2,1,"Delete note");
        menu.setOnMenuItemClickListener(item->{
            if(item.getItemId()==1)renameNote(id);else if(item.getItemId()==2)deleteNote(id);
            else return false;
            return true;
        });
        menu.show();
    }
    private void renameNote(int id){
        if(!valid(id)){showHome();return;}
        LinearLayout panel=vertical();panel.setPadding(dp(24),dp(8),dp(24),0);
        EditText input=new EditText(this);input.setSingleLine(true);input.setHint("Note name");
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(80)});
        input.setText(NoteData.displayName(this,id,NoteData.load(this,id)));input.selectAll();panel.addView(input);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Rename note").setView(panel)
                .setNegativeButton("Cancel",null).setPositiveButton("Rename",(d,w)->{
                    if(valid(id))NoteData.rename(this,id,input.getText().toString());
                    showHome();
                }).create();
        input.requestFocus();dialog.show();dialog.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
    }
    private void deleteNote(int id){
        if(!valid(id)){showHome();return;}
        new AlertDialog.Builder(this).setTitle("Delete note?")
                .setMessage("This permanently deletes its contents and settings. Remove the empty widget from your home screen afterwards.")
                .setNegativeButton("Cancel",null).setPositiveButton("Delete",(d,w)->{
                    if(valid(id)){
                        NoteData.deleteFromApp(this,id);
                        NotesWidget.refresh(this,id);
                        sendBroadcast(new Intent(NotesWidget.DELETED).setPackage(getPackageName()));
                    }
                    showHome();
                }).show();
    }
    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private LinearLayout vertical(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private LinearLayout horizontal(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private TextView text(String s,int size,boolean bold){TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setTextColor(INK);if(bold)v.setTypeface(null,Typeface.BOLD);return v;}
    private void space(LinearLayout target,int h){target.addView(new View(this),new LinearLayout.LayoutParams(1,dp(h)));}
    private Button button(String s,Runnable run){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setOnClickListener(v->run.run());return b;}
    private GradientDrawable rounded(int color,int radius,int stroke){
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));
        if(stroke!=0)d.setStroke(dp(1),stroke);return d;
    }
    private TextView homeText(String value,int size,int color,boolean bold){
        TextView v=text(value,size,bold);v.setTextColor(color);return v;
    }
    private void showHome(){
        final int MUTED=0xFF70675F, SURFACE=0xFFFFFCF6, LINE=0xFFE7DFD2, DARK=0xFF3C322B;
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setVerticalScrollBarEnabled(false);
        root=vertical();root.setPadding(dp(20),dp(18),dp(20),dp(28));root.setBackgroundColor(BG);scroll.addView(root);setContentView(scroll);
        AppWidgetManager m=AppWidgetManager.getInstance(this);
        int[] active=NotesWidget.activeIds(this);NoteData.pruneDeleted(this,active);
        java.util.ArrayList<Integer> ids=new java.util.ArrayList<>();
        for(int widgetId:active)if(!NoteData.isDeleted(this,widgetId))ids.add(widgetId);
        LinearLayout brand=horizontal();
        ImageView logo=new ImageView(this);logo.setImageResource(R.mipmap.ic_launcher);logo.setContentDescription("Pocket Notes icon");
        brand.addView(logo,new LinearLayout.LayoutParams(dp(46),dp(46)));
        LinearLayout brandText=vertical();brandText.setPadding(dp(12),0,0,0);
        brandText.addView(homeText("POCKET NOTES",12,ACCENT,true));
        brandText.addView(homeText("A little space for everything.",14,MUTED,false));
        brand.addView(brandText,new LinearLayout.LayoutParams(0,-2,1));root.addView(brand);space(root,22);
        LinearLayout hero=vertical();hero.setPadding(dp(20),dp(20),dp(20),dp(18));hero.setBackground(rounded(DARK,22,0));
        hero.addView(homeText("Make room for\nwhat matters.",28,0xFFFFF8ED,true));space(hero,8);
        hero.addView(homeText("Notes and checklists, always within reach.",15,0xFFE2D4C1,false));space(hero,18);
        Button add=button("+  Add widget",()->{
            // This is preview-only RemoteViews; never create or save sample note data.
            Bundle extras=new Bundle();
            extras.putParcelable(AppWidgetManager.EXTRA_APPWIDGET_PREVIEW,
                    new RemoteViews(getPackageName(),R.layout.widget_preview));
            if(m.isRequestPinAppWidgetSupported() && m.requestPinAppWidget(new ComponentName(this,NotesWidget.class),extras,null))return;
            new AlertDialog.Builder(this).setTitle("Add to home screen").setMessage("Long-press an empty area on your home screen, select Widgets, then drag Pocket Notes into place.").setPositiveButton("Got it",null).show();
        });add.setTextColor(DARK);add.setTextSize(16);add.setTypeface(null,Typeface.BOLD);add.setBackground(rounded(0xFFF1E3CB,14,0));hero.addView(add,new LinearLayout.LayoutParams(-1,dp(52)));root.addView(hero);space(root,26);
        LinearLayout section=horizontal();section.addView(homeText("Your widgets",23,INK,true),new LinearLayout.LayoutParams(0,-2,1));
        TextView count=homeText(String.valueOf(ids.size()),14,ACCENT,true);count.setGravity(Gravity.CENTER);count.setBackground(rounded(0xFFECE3D4,14,0));section.addView(count,new LinearLayout.LayoutParams(dp(38),dp(30)));root.addView(section);space(root,6);
        root.addView(homeText("Tap a card to edit its notes and appearance.",14,MUTED,false));space(root,14);
        if(ids.isEmpty()){
            LinearLayout empty=vertical();empty.setPadding(dp(20),dp(24),dp(20),dp(24));empty.setBackground(rounded(SURFACE,18,LINE));
            empty.addView(homeText("Your first little note",20,INK,true));space(empty,6);empty.addView(homeText("Add a widget above to start a checklist or capture a thought.",15,MUTED,false));root.addView(empty);
        }
        for(int widgetId:ids){
            NoteData d=NoteData.load(this,widgetId);int total=0,done=0;
            for(NoteData.Entry e:d.rows){if(e.check){total++;if(e.done)done++;}}
            LinearLayout card=vertical();card.setPadding(dp(14),dp(14),dp(14),dp(12));card.setBackground(rounded(SURFACE,18,LINE));
            LinearLayout titleRow=horizontal();TextView title=homeText(NoteData.displayName(this,widgetId,d),18,INK,true);title.setMaxLines(1);title.setEllipsize(android.text.TextUtils.TruncateAt.END);titleRow.addView(title,new LinearLayout.LayoutParams(0,-2,1));
            TextView menu=homeText("⋯",24,MUTED,false);menu.setGravity(Gravity.CENTER);
            menu.setContentDescription("Options for "+title.getText());menu.setFocusable(true);
            menu.setBackground(new android.graphics.drawable.RippleDrawable(
                    android.content.res.ColorStateList.valueOf(0x22765131),null,rounded(0xFFFFFFFF,12,0)));
            menu.setOnClickListener(v->showNoteMenu(menu,widgetId));
            titleRow.addView(menu,new LinearLayout.LayoutParams(dp(48),dp(48)));card.addView(titleRow);space(card,3);
            card.addView(homeText(d.rows.size()+" items"+(total>0?"  ·  "+done+"/"+total+" checked":""),13,MUTED,false));space(card,10);
            // A neutral preview backdrop makes a transparent widget visibly distinct.
            FrameLayout stage=new FrameLayout(this);stage.setBackground(rounded(0xFFB8B1A6,12,0));stage.setPadding(dp(6),dp(6),dp(6),dp(6));
            LinearLayout preview=vertical();preview.setPadding(dp(12),dp(10),dp(12),dp(10));preview.setBackground(rounded(d.background(),9,0));
            int shown=0;for(NoteData.Entry e:d.rows){if(shown==3)break;
                TextView line=new TextView(this);line.setTypeface(NoteData.typeface(this,e.font,e.style));
                line.setTextSize(Math.min(22,Math.max(12,e.size)));line.setTextColor(e.textColor());line.setMaxLines(1);line.setEllipsize(android.text.TextUtils.TruncateAt.END);
                String value=(e.check?(e.done?"☑  ":"☐  "):"")+e.text;
                TimestampText.preview(line,value,e.check&&e.done);
                line.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{if(r-l!=or-ol)TimestampText.preview(line,value,e.check&&e.done);});
                preview.addView(line);shown++;
            }
            if(shown==0)preview.addView(homeText("Nothing here yet",14,DARK,false));
            if(d.rows.size()>shown)preview.addView(homeText("+ "+(d.rows.size()-shown)+" more",12,MUTED,false));
            stage.addView(preview,new FrameLayout.LayoutParams(-1,-2));card.addView(stage);
            card.setOnClickListener(v->openWidget(widgetId));card.setFocusable(true);
            root.addView(card,new LinearLayout.LayoutParams(-1,-2));space(root,12);
        }
        space(root,16);TextView footer=homeText("Offline  ·  No ads  ·  Just your notes",12,MUTED,false);footer.setGravity(Gravity.CENTER);root.addView(footer);
    }
}
