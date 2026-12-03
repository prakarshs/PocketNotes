package com.pocketnotes.widget;

import android.app.Activity;
import android.app.AlertDialog;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.IntentFilter;
import android.os.Build;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;

import java.util.HashMap;

public class EditorActivity extends Activity {
    private static final int INK=0xFF292522, BG=0xFFF7F4EE, ACCENT=0xFF765131;
    private int id=AppWidgetManager.INVALID_APPWIDGET_ID;
    private boolean configuring, refreshPending, backgroundPending;
    private NoteData data;
    private LinearLayout root, rows;
    private final HashMap<String, CheckBox> checks=new HashMap<>();
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Runnable widgetUpdate=()->{
        refreshPending=false;
        boolean full=backgroundPending; backgroundPending=false;
        if(data==null || !valid(id))return;
        if(full) NotesWidget.refresh(this,id);
        else NotesWidget.refreshRows(this,id);
    };

    private final BroadcastReceiver widgetDeleted=new BroadcastReceiver(){
        @Override public void onReceive(Context c,Intent i){reconcileWidgets();}
    };
    @Override protected void onStart(){
        super.onStart();
        IntentFilter filter=new IntentFilter(NotesWidget.DELETED);
        if(Build.VERSION.SDK_INT>=33)registerReceiver(widgetDeleted,filter,Context.RECEIVER_NOT_EXPORTED);
        else registerReceiver(widgetDeleted,filter);
    }
    @Override protected void onStop(){unregisterReceiver(widgetDeleted);super.onStop();}
    private void reconcileWidgets(){
        if(isFinishing())return;
        if(id==-1 && !configuring){showHome();return;}
        if(id!=-1 && !valid(id)){
            handler.removeCallbacks(widgetUpdate);
            refreshPending=false;backgroundPending=false;
            // Leave data intact in memory until dialogs are destroyed; changed() rejects stale IDs.
            NoteData.remove(this,id);
            finish();
        }
    }
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        if(state!=null && state.getInt("id",-1)!=-1){
            configuring=state.getBoolean("config");
            openWidget(state.getInt("id"));
        }else openIntent(getIntent());
    }
    @Override protected void onNewIntent(Intent intent){super.onNewIntent(intent);flush();setIntent(intent);openIntent(intent);}
    private void openIntent(Intent intent){
        configuring=AppWidgetManager.ACTION_APPWIDGET_CONFIGURE.equals(intent.getAction());
        if(configuring)setResult(RESULT_CANCELED);
        int widgetId=intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,-1);
        if(widgetId!=-1)openWidget(widgetId);else if(configuring)finish();else showHome();
    }
    private void openWidget(int widgetId){
        if(!valid(widgetId)){NoteData.remove(this,widgetId);finish();return;}
        id=widgetId;data=NoteData.load(this,id);
        // Also writes the migrated per-item formatting on first open.
        data.save(this,id);NotesWidget.refresh(this,id);
        // The launcher attaches a newly configured widget when this activity closes.
        setResult(RESULT_OK,new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,id));
        showEditor();
    }
    private boolean valid(int widgetId){return NotesWidget.isActive(this,widgetId);}
    @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putInt("id",id);b.putBoolean("config",configuring);}
    @Override protected void onPause(){flush();super.onPause();}
    @Override protected void onDestroy(){handler.removeCallbacks(widgetUpdate);super.onDestroy();}
    @Override protected void onResume(){super.onResume();reconcileWidgets();if(!isFinishing() && id!=-1 && data!=null && valid(id))mergeChecks(null);}
    private void closeEditor(){flush();finish();}
    @Override public void onBackPressed(){if(id!=-1)closeEditor();else super.onBackPressed();}

    // SharedPreferences is updated on every mutation; only launcher IPC is coalesced.
    private void changed(String changedCheck, boolean background){
        if(data==null || !valid(id)){reconcileWidgets();return;}
        mergeChecks(changedCheck);
        data.save(this,id);
        backgroundPending|=background;
        if(!refreshPending){refreshPending=true;handler.postDelayed(widgetUpdate,120);}
    }
    private void changed(){changed(null,false);}
    private void flush(){if(refreshPending){handler.removeCallbacks(widgetUpdate);widgetUpdate.run();}}
    private void mergeChecks(String changedCheck){
        NoteData latest=NoteData.load(this,id);
        HashMap<String,Boolean> done=new HashMap<>();for(NoteData.Entry e:latest.rows)if(e.check)done.put(e.id,e.done);
        for(NoteData.Entry e:data.rows)if(e.check && !e.id.equals(changedCheck) && done.containsKey(e.id)){
            e.done=done.get(e.id);CheckBox cb=checks.get(e.id);if(cb!=null && cb.isChecked()!=e.done)cb.setChecked(e.done);
        }
    }

    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private LinearLayout vertical(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private LinearLayout horizontal(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private TextView text(String s,int size,boolean bold){TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setTextColor(INK);if(bold)v.setTypeface(null,Typeface.BOLD);return v;}
    private void space(LinearLayout target,int h){target.addView(new View(this),new LinearLayout.LayoutParams(1,dp(h)));}
    private Button button(String s,Runnable run){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setOnClickListener(v->run.run());return b;}
    private Button flatButton(String s,Runnable run){Button b=button(s,run);b.setBackgroundColor(Color.TRANSPARENT);b.setTextColor(ACCENT);b.setTextSize(15);b.setMinWidth(0);b.setMinimumWidth(0);return b;}
    private GradientDrawable rounded(int color,int radius,int stroke){
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));
        if(stroke!=0)d.setStroke(dp(1),stroke);return d;
    }
    private TextView homeText(String value,int size,int color,boolean bold){
        TextView v=text(value,size,bold);v.setTextColor(color);return v;
    }
    private void showHome(){
        id=-1;data=null;checks.clear();
        final int MUTED=0xFF70675F, SURFACE=0xFFFFFCF6, LINE=0xFFE7DFD2, DARK=0xFF3C322B;
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setVerticalScrollBarEnabled(false);
        root=vertical();root.setPadding(dp(20),dp(18),dp(20),dp(28));root.setBackgroundColor(BG);scroll.addView(root);setContentView(scroll);
        AppWidgetManager m=AppWidgetManager.getInstance(this);
        int[] ids=NotesWidget.activeIds(this);NoteData.pruneDeleted(this,ids);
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
            if(m.isRequestPinAppWidgetSupported() && m.requestPinAppWidget(new ComponentName(this,NotesWidget.class),null,null))return;
            new AlertDialog.Builder(this).setTitle("Add to home screen").setMessage("Long-press an empty area on your home screen, select Widgets, then drag Pocket Notes into place.").setPositiveButton("Got it",null).show();
        });add.setTextColor(DARK);add.setTextSize(16);add.setTypeface(null,Typeface.BOLD);add.setBackground(rounded(0xFFF1E3CB,14,0));hero.addView(add,new LinearLayout.LayoutParams(-1,dp(52)));root.addView(hero);space(root,26);
        LinearLayout section=horizontal();section.addView(homeText("Your widgets",23,INK,true),new LinearLayout.LayoutParams(0,-2,1));
        TextView count=homeText(String.valueOf(ids.length),14,ACCENT,true);count.setGravity(Gravity.CENTER);count.setBackground(rounded(0xFFECE3D4,14,0));section.addView(count,new LinearLayout.LayoutParams(dp(38),dp(30)));root.addView(section);space(root,6);
        root.addView(homeText("Tap a card to edit its notes and appearance.",14,MUTED,false));space(root,14);
        if(ids.length==0){
            LinearLayout empty=vertical();empty.setPadding(dp(20),dp(24),dp(20),dp(24));empty.setBackground(rounded(SURFACE,18,LINE));
            empty.addView(homeText("Your first little note",20,INK,true));space(empty,6);empty.addView(homeText("Add a widget above to start a checklist or capture a thought.",15,MUTED,false));root.addView(empty);
        }
        for(int widgetId:ids){
            NoteData d=NoteData.load(this,widgetId);int total=0,done=0;String first="";
            for(NoteData.Entry e:d.rows){if(e.check){total++;if(e.done)done++;}if(first.isEmpty()&&!e.text.trim().isEmpty())first=e.text.trim().split("\\n",2)[0];}
            LinearLayout card=vertical();card.setPadding(dp(14),dp(14),dp(14),dp(12));card.setBackground(rounded(SURFACE,18,LINE));
            LinearLayout titleRow=horizontal();TextView title=homeText(first.isEmpty()?"Untitled note":first,18,INK,true);title.setMaxLines(1);title.setEllipsize(android.text.TextUtils.TruncateAt.END);titleRow.addView(title,new LinearLayout.LayoutParams(0,-2,1));
            titleRow.addView(homeText("›",26,ACCENT,false));card.addView(titleRow);space(card,3);
            card.addView(homeText(d.rows.size()+" items"+(total>0?"  ·  "+done+"/"+total+" checked":""),13,MUTED,false));space(card,10);
            // A neutral preview backdrop makes a transparent widget visibly distinct.
            FrameLayout stage=new FrameLayout(this);stage.setBackground(rounded(0xFFB8B1A6,12,0));stage.setPadding(dp(6),dp(6),dp(6),dp(6));
            LinearLayout preview=vertical();preview.setPadding(dp(12),dp(10),dp(12),dp(10));preview.setBackground(rounded(d.background(),9,0));
            int shown=0;for(NoteData.Entry e:d.rows){if(shown==3)break;
                TextView line=new TextView(this);line.setTypeface(NoteData.typeface(this,e.font,e.style));line.setText(NotesWidget.struck((e.check?(e.done?"☑  ":"☐  "):"")+e.text,e.check&&e.done));
                line.setTextSize(Math.min(22,Math.max(12,e.size)));line.setTextColor(e.textColor());line.setMaxLines(1);line.setEllipsize(android.text.TextUtils.TruncateAt.END);preview.addView(line);shown++;
            }
            if(shown==0)preview.addView(homeText("Nothing here yet",14,DARK,false));
            if(d.rows.size()>shown)preview.addView(homeText("+ "+(d.rows.size()-shown)+" more",12,MUTED,false));
            stage.addView(preview,new FrameLayout.LayoutParams(-1,-2));card.addView(stage);space(card,8);
            card.addView(homeText("Edit widget  →",14,ACCENT,true));card.setOnClickListener(v->openWidget(widgetId));card.setFocusable(true);
            root.addView(card,new LinearLayout.LayoutParams(-1,-2));space(root,12);
        }
        space(root,16);TextView footer=homeText("Offline  ·  No ads  ·  Just your notes",12,MUTED,false);footer.setGravity(Gravity.CENTER);root.addView(footer);
    }
    private void showEditor(){
        checks.clear();
        LinearLayout screen=vertical();screen.setBackgroundColor(BG);screen.setFocusableInTouchMode(true);
        LinearLayout bar=horizontal();bar.setPadding(dp(12),dp(8),dp(12),dp(8));
        Button back=flatButton("‹",this::closeEditor);back.setContentDescription("Back");bar.addView(back,new LinearLayout.LayoutParams(dp(48),dp(48)));
        bar.addView(text("Edit note",21,true),new LinearLayout.LayoutParams(0,-2,1));
        Button background=flatButton("Background",this::showBackground);background.setContentDescription("Widget background color and opacity");bar.addView(background,new LinearLayout.LayoutParams(-2,dp(48)));
        screen.addView(bar);View divider=new View(this);divider.setBackgroundColor(0xFFE5DED4);screen.addView(divider,new LinearLayout.LayoutParams(-1,dp(1)));
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);root=vertical();root.setPadding(dp(12),dp(12),dp(12),dp(24));scroll.addView(root,new ScrollView.LayoutParams(-1,-2));screen.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        rows=vertical();root.addView(rows);for(NoteData.Entry e:data.rows)addRow(e,false);
        LinearLayout add=horizontal();add.addView(flatButton("+ Text",()->newRow(false)),new LinearLayout.LayoutParams(0,dp(48),1));add.addView(flatButton("+ Checklist",()->newRow(true)),new LinearLayout.LayoutParams(0,dp(48),1));root.addView(add);
        setContentView(screen);screen.requestFocus();
    }
    private void hideKeyboard(){View focused=getCurrentFocus();if(focused!=null){((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(focused.getWindowToken(),0);focused.clearFocus();}}
    private void showBackground(){
        hideKeyboard();
        ColorPickerDialog.show(this,"Background",data.backgroundRgb,data.opacity,(rgb,opacity)->{data.backgroundRgb=rgb;data.opacity=opacity;changed(null,true);})
            .setOnDismissListener(dialog->{flush();if(data!=null && valid(id))NotesWidget.diagnoseBackground(this,id);});
    }
    private void newRow(boolean check){NoteData.Entry e=new NoteData.Entry(check);e.copyDefaults(data);data.rows.add(e);addRow(e,true);changed();}
    private void addRow(NoteData.Entry e,boolean focus){
        LinearLayout line=horizontal();line.setGravity(Gravity.TOP);GradientDrawable card=new GradientDrawable();card.setColor(Color.WHITE);card.setCornerRadius(dp(9));line.setBackground(card);line.setPadding(dp(5),dp(3),dp(2),dp(3));
        if(e.check){CheckBox cb=new CheckBox(this);cb.setChecked(e.done);cb.setContentDescription("Completed");checks.put(e.id,cb);line.addView(cb,new LinearLayout.LayoutParams(dp(44),dp(48)));cb.setOnCheckedChangeListener((b,checked)->{if(e.done==checked)return;e.done=checked;changed(e.id,false);});}
        EditText edit=new EditText(this);edit.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE|android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);edit.setGravity(Gravity.TOP);edit.setMinHeight(dp(48));edit.setText(e.text);edit.setHint(e.check?"Checklist item":"Write a note");edit.setBackgroundColor(Color.TRANSPARENT);line.addView(edit,new LinearLayout.LayoutParams(0,-2,1));
        ColorPickerDialog.Swatch swatch=new ColorPickerDialog.Swatch(this);swatch.setContentDescription("Item text color");
        Runnable delete=()->new AlertDialog.Builder(this).setTitle("Delete item?").setNegativeButton("Cancel",null).setPositiveButton("Delete",(d,w)->{data.rows.remove(e);checks.remove(e.id);rows.removeView(line);changed();}).show();
        Runnable openFormat=()->showItemFormat(e,edit,swatch,delete);
        Button format=flatButton("Aa",openFormat);format.setContentDescription("Format this item");line.addView(format,new LinearLayout.LayoutParams(dp(44),dp(48)));
        LinearLayout.LayoutParams sw=new LinearLayout.LayoutParams(dp(12),dp(12));sw.topMargin=dp(18);sw.rightMargin=dp(5);line.addView(swatch,sw);swatch.setOnClickListener(v->openFormat.run());
        renderEditorItem(e,edit,swatch);
        edit.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int c,int f){}public void onTextChanged(CharSequence s,int a,int b,int c){e.text=s.toString();changed();}public void afterTextChanged(Editable x){}});
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=dp(6);rows.addView(line,p);
        if(focus){edit.requestFocus();edit.post(()->((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(edit,InputMethodManager.SHOW_IMPLICIT));}
    }
    private void renderEditorItem(NoteData.Entry e,EditText edit,ColorPickerDialog.Swatch swatch){
        edit.setTypeface(NoteData.typeface(this,e.font,e.style));edit.setTextSize(e.size);
        // Keep the editable text legible even if the widget's text is white or invisible.
        int opaque=0xFF000000|e.textRgb;double luminance=Color.luminance(opaque);
        edit.setTextColor(luminance>0.45?INK:opaque);swatch.setColor(e.textColor());
    }
    private interface IntSetter{void set(int i);}
    private void choice(LinearLayout panel,String name,String[] options,int value,IntSetter setter){
        LinearLayout line=horizontal();line.addView(text(name,15,false),new LinearLayout.LayoutParams(0,-2,1));Spinner s=new Spinner(this);ArrayAdapter<String> a=new ArrayAdapter<String>(this,android.R.layout.simple_spinner_item,options){
            private View fontSample(View view,int position){
                if(options==NoteData.FONTS && view instanceof TextView)
                    ((TextView)view).setTypeface(NoteData.typeface(EditorActivity.this,position,Typeface.NORMAL));
                return view;
            }
            @Override public View getView(int position,View convert,android.view.ViewGroup parent){return fontSample(super.getView(position,convert,parent),position);}
            @Override public View getDropDownView(int position,View convert,android.view.ViewGroup parent){return fontSample(super.getDropDownView(position,convert,parent),position);}
        };a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);s.setAdapter(a);s.setSelection(value);line.addView(s,new LinearLayout.LayoutParams(0,dp(48),1));panel.addView(line);
        s.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){int last=value;public void onItemSelected(AdapterView<?> p,View v,int position,long id){if(position!=last){last=position;setter.set(position);}}public void onNothingSelected(AdapterView<?> p){}});
    }
    private void showItemFormat(NoteData.Entry e,EditText edit,ColorPickerDialog.Swatch rowSwatch,Runnable delete){
        hideKeyboard();LinearLayout panel=vertical();panel.setPadding(dp(20),dp(8),dp(20),dp(12));
        FrameLayout stage=new FrameLayout(this);stage.setBackgroundColor(0xFFB6B8B0);stage.setPadding(dp(8),dp(8),dp(8),dp(8));
        TextView sample=text("",e.size,false);sample.setPadding(dp(10),dp(10),dp(10),dp(10));sample.setBackgroundColor(data.background());stage.addView(sample,new FrameLayout.LayoutParams(-1,-2));panel.addView(stage);space(panel,12);
        ColorPickerDialog.Swatch swatch=new ColorPickerDialog.Swatch(this);Button color=flatButton("",()->{});
        Runnable draw=()->{sample.setTypeface(NoteData.typeface(this,e.font,e.style));sample.setText(NotesWidget.struck((e.check?(e.done?"☑  ":"☐  "):"")+(e.text.isEmpty()?"Sample text":e.text),e.check&&e.done));sample.setTextSize(e.size);sample.setTextColor(e.textColor());swatch.setColor(e.textColor());color.setText(e.textOpacity+"%  ›");};
        Runnable apply=()->{renderEditorItem(e,edit,rowSwatch);draw.run();changed();};
        LinearLayout colorLine=horizontal();colorLine.addView(text("Text color",15,false),new LinearLayout.LayoutParams(0,-2,1));colorLine.addView(swatch,new LinearLayout.LayoutParams(dp(32),dp(32)));colorLine.addView(color,new LinearLayout.LayoutParams(-2,dp(48)));panel.addView(colorLine);
        Runnable pick=()->ColorPickerDialog.show(this,"Text color",e.textRgb,e.textOpacity,(rgb,opacity)->{e.textRgb=rgb;e.textOpacity=opacity;apply.run();});color.setOnClickListener(v->pick.run());swatch.setOnClickListener(v->pick.run());
        TextView size=text("Text size · "+e.size+" sp",15,false);panel.addView(size);SeekBar slider=new SeekBar(this);slider.setMax(36);slider.setProgress(e.size-12);panel.addView(slider,new LinearLayout.LayoutParams(-1,dp(44)));
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar b,int p,boolean user){if(user){e.size=12+p;size.setText("Text size · "+e.size+" sp");apply.run();}}public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){flush();}});
        choice(panel,"Font family",NoteData.FONTS,e.font,v->{e.font=v;apply.run();});choice(panel,"Font style",NoteData.STYLES,e.style,v->{e.style=v;apply.run();});draw.run();
        ScrollView scroll=new ScrollView(this);scroll.addView(panel);AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Format item").setView(scroll).setNeutralButton("Delete item",(d,w)->delete.run()).setPositiveButton("Done",null).create();dialog.setOnDismissListener(d->flush());dialog.show();
    }
}
