package com.pocketnotes.widget;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONException;
import java.util.ArrayList;
import java.util.UUID;

final class NoteData {
    // All eight stored font IDs keep their original order. Cursive now uses Dancing Script.
    static final String[] FONTS = {"Roboto", "Noto Serif", "Roboto Mono", "Roboto Condensed", "Montserrat", "Fira Sans", "Roboto Light", "Dancing Script"};
    private static final int[] FONT_RESOURCES = {R.font.pn_roboto, R.font.pn_serif, R.font.pn_mono,
            R.font.pn_condensed, R.font.pn_montserrat, R.font.pn_fira, R.font.pn_light, R.font.pn_script};
    // Used only for the text fallback when an exceptionally large widget exceeds the bitmap budget.
    static final String[] FALLBACK_FAMILIES = {"sans-serif", "serif", "monospace", "sans-serif-condensed",
            "sans-serif", "sans-serif", "sans-serif-light", "cursive"};
    private static final android.graphics.Typeface[][] TYPEFACES = new android.graphics.Typeface[8][4];
    static synchronized android.graphics.Typeface typeface(Context c, int font, int style) {
        font=clamp(font,0,FONTS.length-1); style=clamp(style,0,3);
        android.graphics.Typeface cached=TYPEFACES[font][style];
        if(cached==null) {
            cached=android.graphics.Typeface.create(c.getResources().getFont(FONT_RESOURCES[font]),style);
            TYPEFACES[font][style]=cached;
        }
        return cached;
    }
    static final int[] BACKGROUNDS = {0xFFF9F4E9, 0xFF252525, 0xFFFFFFFF, 0xFFDFE9D9};
    static final String[] COLORS = {"Cream", "Charcoal", "White", "Sage"};
    static final String[] INKS = {"Auto", "Dark", "White"};
    static final String[] STYLES = {"Regular", "Bold", "Italic", "Bold italic"};
    static class Entry {
        String id = UUID.randomUUID().toString();
        String text = "";
        boolean check, done;
        int font = 0, style = 0, size = 16, textRgb = 0x292522, textOpacity = 100;
        int textColor() { return withOpacity(textRgb, textOpacity); }
        void copyDefaults(NoteData d) {
            font=d.font; style=d.style; size=d.size; textRgb=d.textRgb; textOpacity=d.textOpacity;
        }
        Entry(boolean check) { this.check = check; }
    }
    int font = 0, style = 0, size = 16, opacity = 85, textOpacity = 100;
    int backgroundRgb = 0xF9F4E9, textRgb = 0x292522;
    final ArrayList<Entry> rows = new ArrayList<>();
    int textColor() { return withOpacity(textRgb, textOpacity); }
    int background() { return withOpacity(backgroundRgb, opacity); }
    static int withOpacity(int rgb, int opacity) { return (Math.round(clamp(opacity, 0, 100) * 255f / 100f) << 24) | (rgb & 0xFFFFFF); }
    static int clamp(int v, int a, int b) { return Math.max(a, Math.min(b, v)); }
    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("notes", Context.MODE_PRIVATE); }
    static boolean exists(Context c, int id) { return prefs(c).contains("widget_" + id); }
    static NoteData load(Context c, int id) { return decode(prefs(c).getString("widget_" + id, "")); }
    static NoteData decode(String value) {
        NoteData d = new NoteData();
        try {
            JSONObject j = new JSONObject(value);

            d.font = clamp(j.optInt("font", 0), 0, FONTS.length - 1);
            d.style = clamp(j.optInt("style", 0), 0, STYLES.length - 1);
            d.size = clamp(j.optInt("size", 16), 12, 30);
            d.opacity = clamp(j.optInt("opacity", 85), 0, 100);
            // Upgrade legacy preset-based colors without changing existing appearance.
            int legacyColor = clamp(j.optInt("color", 0), 0, BACKGROUNDS.length - 1);
            int legacyInk = clamp(j.optInt("ink", 0), 0, INKS.length - 1);
            int legacyText = legacyInk == 2 || (legacyInk == 0 && legacyColor == 1) ? 0xF9F4E9 : 0x292522;
            d.backgroundRgb = j.optInt("backgroundRgb", BACKGROUNDS[legacyColor]) & 0xFFFFFF;
            d.textRgb = j.optInt("textRgb", legacyText) & 0xFFFFFF;
            d.textOpacity = clamp(j.optInt("textOpacity", 100), 0, 100);
            // Convert a user-entered legacy heading to an ordinary, editable row.
            String legacyTitle = j.optString("title", "");
            if (!legacyTitle.trim().isEmpty() && !legacyTitle.equals("Notes")) {
                Entry e = new Entry(false);
                e.copyDefaults(d);
                e.id = "legacy-title";
                e.text = legacyTitle;
                d.rows.add(e);
            }
            JSONArray a = j.optJSONArray("rows");
            if (a != null) for (int i = 0; i < a.length(); i++) {
                JSONObject r = a.optJSONObject(i); if (r == null) continue;
                Entry e = new Entry(r.optBoolean("check"));
                e.id = r.optString("id", e.id); e.text = r.optString("text"); e.done = r.optBoolean("done");
                e.copyDefaults(d);
                int rowSize = r.optInt("sizeOverride", 0);
                e.size = clamp(r.optInt("size", rowSize == 0 ? d.size : rowSize), 12, 48);
                e.font = clamp(r.optInt("font", d.font), 0, FONTS.length - 1);
                e.style = clamp(r.optInt("style", d.style), 0, STYLES.length - 1);
                e.textRgb = r.optInt("textRgb", d.textRgb) & 0xFFFFFF;
                e.textOpacity = clamp(r.optInt("textOpacity", d.textOpacity), 0, 100);
                d.rows.add(e);
            }
        } catch (JSONException ignored) { }
        return d;
    }
    String encode() {
        try {
            JSONObject j = new JSONObject().put("font",font).put("style",style).put("size",size).put("opacity",opacity).put("backgroundRgb",backgroundRgb).put("textRgb",textRgb).put("textOpacity",textOpacity);
            JSONArray a = new JSONArray();
            for (Entry e : rows) a.put(new JSONObject().put("id",e.id).put("text",e.text).put("check",e.check).put("done",e.done).put("size",e.size).put("sizeOverride",e.size).put("font",e.font).put("style",e.style).put("textRgb",e.textRgb).put("textOpacity",e.textOpacity));
            j.put("rows",a); return j.toString();
        } catch (JSONException e) { throw new IllegalStateException(e); }
    }
    void save(Context c, int id) {
        if(NotesWidget.isActive(c,id)&&!isDeleted(c,id))prefs(c).edit().putString("widget_" + id, encode()).apply();
    }
    // Dashboard-only name: never rendered as a heading, never overwritten by editor autosave.
    static String displayName(Context c,int id,NoteData data) {
        String name=prefs(c).getString("name_"+id,"");
        if(!name.isEmpty())return name;
        for(Entry e:data.rows){
            String text=e.text.trim();
            if(!text.isEmpty())return text.split("\\n",2)[0];
        }
        return "Untitled note";
    }
    static void rename(Context c,int id,String name) {
        if(isDeleted(c,id)||!NotesWidget.isActive(c,id))return;
        SharedPreferences.Editor edit=prefs(c).edit();
        String trimmed=name.trim();
        if(trimmed.isEmpty())edit.remove("name_"+id);else edit.putString("name_"+id,trimmed);
        edit.apply();
    }
    // A provider cannot remove a host-owned widget. Keep only a tombstone until host deletion.
    static boolean isDeleted(Context c,int id){return prefs(c).getBoolean("deleted_widget_"+id,false);}
    static void deleteFromApp(Context c,int id){
        prefs(c).edit().remove("widget_"+id).remove("name_"+id).putBoolean("deleted_widget_"+id,true).apply();
    }
    // The widget manager is the source of truth, not historical preferences.
    static void pruneDeleted(Context c,int[] activeIds) {
        java.util.HashSet<Integer> active=new java.util.HashSet<>();
        for(int id:activeIds)active.add(id);
        SharedPreferences p=prefs(c);
        SharedPreferences.Editor edit=p.edit();
        boolean dirty=false;
        for(String key:p.getAll().keySet()) {
            String prefix=key.startsWith("deleted_widget_")?"deleted_widget_":key.startsWith("widget_")?"widget_":key.startsWith("name_")?"name_":null;
            if(prefix==null)continue;
            try {
                if(!active.contains(Integer.parseInt(key.substring(prefix.length())))) {edit.remove(key);dirty=true;}
            } catch(NumberFormatException ignored) { }
        }
        if(dirty)edit.apply();
    }
    static void remove(Context c, int id) { prefs(c).edit().remove("widget_"+id).remove("name_"+id).remove("deleted_widget_"+id).apply(); }
}
