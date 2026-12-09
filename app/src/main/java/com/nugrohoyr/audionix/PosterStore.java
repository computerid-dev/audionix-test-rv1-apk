package com.nugrohoyr.audionix;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Daftar lagu untuk poster: bisa banyak, tapi yang dicentang untuk dibuat minimal 1 dan maksimal 6. */
public final class PosterStore {
    public static final int MAX = 6;
    private static SharedPreferences sp;

    private PosterStore() {}

    public static final class Entry {
        public final Models.Track track;
        public boolean checked;

        Entry(Models.Track t, boolean c) {
            track = t;
            checked = c;
        }
    }

    public static synchronized void init(Context c) {
        if (sp == null) sp = c.getApplicationContext().getSharedPreferences("audionix_poster", Context.MODE_PRIVATE);
    }

    public static synchronized List<Entry> list() {
        List<Entry> out = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(sp.getString("list", "[]"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null) out.add(new Entry(Models.Track.fromJson(o), o.optBoolean("checked", false)));
            }
        } catch (Exception ignored) {
            // data rusak: abaikan
        }
        return out;
    }

    private static void save(List<Entry> list) {
        try {
            JSONArray arr = new JSONArray();
            for (Entry e : list) {
                JSONObject o = e.track.toJson();
                o.put("checked", e.checked);
                arr.put(o);
            }
            sp.edit().putString("list", arr.toString()).apply();
        } catch (Exception ignored) {
            // abaikan
        }
    }

    public static synchronized int checkedCount() {
        int n = 0;
        for (Entry e : list()) if (e.checked) n++;
        return n;
    }

    /** @return true bila lagu baru ditambahkan (otomatis dicentang selama belum penuh) */
    public static synchronized boolean add(Models.Track t) {
        List<Entry> list = list();
        for (Entry e : list) if (e.track.videoId.equals(t.videoId)) return false;
        int checked = 0;
        for (Entry e : list) if (e.checked) checked++;
        list.add(new Entry(t, checked < MAX));
        save(list);
        return true;
    }

    public static synchronized int addAll(List<Models.Track> tracks) {
        int n = 0;
        for (Models.Track t : tracks) if (add(t)) n++;
        return n;
    }

    /** @return false bila mau mencentang tapi sudah mencapai batas maksimal */
    public static synchronized boolean setChecked(String videoId, boolean checked) {
        List<Entry> list = list();
        int count = 0;
        for (Entry e : list) if (e.checked) count++;
        for (Entry e : list) {
            if (!e.track.videoId.equals(videoId)) continue;
            if (checked && !e.checked && count >= MAX) return false;
            e.checked = checked;
            save(list);
            return true;
        }
        return false;
    }

    public static synchronized void remove(String videoId) {
        List<Entry> list = list();
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).track.videoId.equals(videoId)) {
                list.remove(i);
                break;
            }
        }
        save(list);
    }

    public static synchronized List<Models.Track> checkedTracks() {
        List<Models.Track> out = new ArrayList<>();
        for (Entry e : list()) if (e.checked && out.size() < MAX) out.add(e.track);
        return out;
    }
}
