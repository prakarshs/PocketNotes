package com.pocketnotes.widget;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.appwidget.AppWidgetManager;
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

import java.text.DateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;

public class EditorActivity extends Activity {
    private static final int INK=0xFF292522, BG=0xFFF7F4EE, ACCENT=0xFF765131;
    private int id=AppWidgetManager.INVALID_APPWIDGET_ID;
    private boolean configuring, refreshPending, backgroundPending;
    private boolean insertingTimestamp;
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
        if(id!=-1 && !valid(id)){
            handler.removeCallbacks(widgetUpdate);
            refreshPending=false;backgroundPending=false;
            // Leave data intact in memory until dialogs are destroyed; changed() rejects stale IDs.
            finish();
        }
    }
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        if(state!=null && state.getInt("id",-1)!=-1){
            configuring=state.getBoolean("config");
            if(configuring)setResult(RESULT_CANCELED);
            openWidget(state.getInt("id"));
        }else openIntent(getIntent());
    }
    @Override protected void onNewIntent(Intent intent){super.onNewIntent(intent);flush();setIntent(intent);openIntent(intent);}
    private void openIntent(Intent intent){
        configuring=AppWidgetManager.ACTION_APPWIDGET_CONFIGURE.equals(intent.getAction());
        if(configuring)setResult(RESULT_CANCELED);
        int widgetId=intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,-1);
        if(widgetId!=-1)openWidget(widgetId);
        else {
            // Compatibility with launcher shortcuts pointing at the old entry activity.
            if(!configuring)startActivity(new Intent(this,HomeActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            finish();
        }
    }
    private void openWidget(int widgetId){
        if(!valid(widgetId)){finish();return;}
        id=widgetId;data=NoteData.load(this,id);
        // Also writes the migrated per-item formatting on first open.
        data.save(this,id);NotesWidget.refresh(this,id);
        // The launcher attaches a newly configured widget when this activity closes.
        if(configuring)setResult(RESULT_OK,new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,id));
        showEditor();
    }
    private boolean valid(int widgetId){return NotesWidget.isActive(this,widgetId)&&!NoteData.isDeleted(this,widgetId);}
    @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putInt("id",id);b.putBoolean("config",configuring);}
    @Override protected void onPause(){flush();super.onPause();}
    @Override protected void onDestroy(){handler.removeCallbacks(widgetUpdate);super.onDestroy();}
    @Override protected void onResume(){super.onResume();reconcileWidgets();if(!isFinishing() && id!=-1 && data!=null && valid(id)){
        NoteData latest=NoteData.load(this,id);
        if(!latest.encode().equals(data.encode())){data=latest;showEditor();}
    }}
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
        edit.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
            if(r-l!=or-ol)TimestampText.styleEditor(edit);
        });
        edit.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){
                e.text=s.toString();changed();
                // A single standalone @ opens the menu; email addresses and multi-character pastes do not.
                if(!insertingTimestamp && count==1 && s.charAt(start)=='@'
                        && (start==0 || Character.isWhitespace(s.charAt(start-1))) && edit.hasFocus()){
                    String snapshot=s.toString();
                    int widgetId=id;
                    edit.post(()->{if(timestampTargetValid(widgetId,e,edit,snapshot,start) && edit.hasFocus()
                            && edit.getSelectionStart()==start+1 && edit.getSelectionEnd()==start+1)
                        showTimestampPicker(widgetId,e,edit,snapshot,start);});
                }
            }
            public void afterTextChanged(Editable x){TimestampText.styleEditor(edit);}
        });
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=dp(6);rows.addView(line,p);
        if(focus){edit.requestFocus();edit.post(()->((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(edit,InputMethodManager.SHOW_IMPLICIT));}
    }
    private boolean timestampTargetValid(int widgetId,NoteData.Entry e,EditText edit,String snapshot,int start){
        return !isFinishing() && !isDestroyed() && id==widgetId && data!=null && valid(id)
                && data.rows.contains(e) && edit.isAttachedToWindow()
                && snapshot.equals(edit.getText().toString()) && start>=0
                && start<snapshot.length() && snapshot.charAt(start)=='@';
    }
    private void showTimestampPicker(int widgetId,NoteData.Entry e,EditText edit,String snapshot,int start){
        String[] options={"Date and time now", "Today's date", "Current time", "Choose date and time…"};
        new AlertDialog.Builder(this).setTitle("Insert timestamp").setItems(options,(dialog,which)->{
            if(!timestampTargetValid(widgetId,e,edit,snapshot,start))return;
            if(which==3){chooseTimestamp(widgetId,e,edit,snapshot,start);return;}
            insertTimestamp(widgetId,e,edit,snapshot,start,new Date(),which);
        }).setNegativeButton("Cancel",null).show();
    }
    private void chooseTimestamp(int widgetId,NoteData.Entry e,EditText edit,String snapshot,int start){
        Calendar chosen=Calendar.getInstance();
        new DatePickerDialog(this,(picker,year,month,day)->{
            if(!timestampTargetValid(widgetId,e,edit,snapshot,start))return;
            // Set all three fields together to avoid month-end rollover.
            chosen.set(year,month,day,chosen.get(Calendar.HOUR_OF_DAY),chosen.get(Calendar.MINUTE),0);
            new TimePickerDialog(this,(timePicker,hour,minute)->{
                chosen.set(Calendar.HOUR_OF_DAY,hour);chosen.set(Calendar.MINUTE,minute);
                chosen.set(Calendar.SECOND,0);chosen.set(Calendar.MILLISECOND,0);
                insertTimestamp(widgetId,e,edit,snapshot,start,chosen.getTime(),0);
            },chosen.get(Calendar.HOUR_OF_DAY),chosen.get(Calendar.MINUTE),android.text.format.DateFormat.is24HourFormat(this)).show();
        },chosen.get(Calendar.YEAR),chosen.get(Calendar.MONTH),chosen.get(Calendar.DAY_OF_MONTH)).show();
    }
    private void insertTimestamp(int widgetId,NoteData.Entry e,EditText edit,String snapshot,int start,Date date,int format){
        if(!timestampTargetValid(widgetId,e,edit,snapshot,start))return;
        String day=DateFormat.getDateInstance(DateFormat.MEDIUM).format(date);
        String time=android.text.format.DateFormat.getTimeFormat(this).format(date);
        String value=TimestampText.wrap(format==1?day:format==2?time:day+" · "+time);
        insertingTimestamp=true;
        try{
            // Replace only the trigger, preserving text on both sides and the entry's formatting.
            edit.getText().replace(start,start+1,value);
            edit.setSelection(start+value.length());
        }finally{insertingTimestamp=false;}
        flush();
    }
    private void renderEditorItem(NoteData.Entry e,EditText edit,ColorPickerDialog.Swatch swatch){
        edit.setTypeface(NoteData.typeface(this,e.font,e.style));edit.setTextSize(e.size);
        // Keep the editable text legible even if the widget's text is white or invisible.
        int opaque=0xFF000000|e.textRgb;double luminance=Color.luminance(opaque);
        edit.setTextColor(luminance>0.45?INK:opaque);swatch.setColor(e.textColor());
        TimestampText.styleEditor(edit);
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
        Runnable draw=()->{sample.setTypeface(NoteData.typeface(this,e.font,e.style));sample.setTextSize(e.size);sample.setTextColor(e.textColor());
            TimestampText.preview(sample,(e.check?(e.done?"☑  ":"☐  "):"")+(e.text.isEmpty()?"Sample text":e.text),e.check&&e.done);
            swatch.setColor(e.textColor());color.setText(e.textOpacity+"%  ›");};
        sample.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{if(r-l!=or-ol)draw.run();});
        Runnable apply=()->{renderEditorItem(e,edit,rowSwatch);draw.run();changed();};
        LinearLayout colorLine=horizontal();colorLine.addView(text("Text color",15,false),new LinearLayout.LayoutParams(0,-2,1));colorLine.addView(swatch,new LinearLayout.LayoutParams(dp(32),dp(32)));colorLine.addView(color,new LinearLayout.LayoutParams(-2,dp(48)));panel.addView(colorLine);
        Runnable pick=()->ColorPickerDialog.show(this,"Text color",e.textRgb,e.textOpacity,(rgb,opacity)->{e.textRgb=rgb;e.textOpacity=opacity;apply.run();});color.setOnClickListener(v->pick.run());swatch.setOnClickListener(v->pick.run());
        TextView size=text("Text size · "+e.size+" sp",15,false);panel.addView(size);SeekBar slider=new SeekBar(this);slider.setMax(36);slider.setProgress(e.size-12);panel.addView(slider,new LinearLayout.LayoutParams(-1,dp(44)));
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar b,int p,boolean user){if(user){e.size=12+p;size.setText("Text size · "+e.size+" sp");apply.run();}}public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){flush();}});
        choice(panel,"Font family",NoteData.FONTS,e.font,v->{e.font=v;apply.run();});choice(panel,"Font style",NoteData.STYLES,e.style,v->{e.style=v;apply.run();});draw.run();
        ScrollView scroll=new ScrollView(this);scroll.addView(panel);AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Format item").setView(scroll).setNeutralButton("Delete item",(d,w)->delete.run()).setPositiveButton("Done",null).create();dialog.setOnDismissListener(d->flush());dialog.show();
    }
}
