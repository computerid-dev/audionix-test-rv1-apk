package com.nugrohoyr.audionix;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Penyimpanan playlist lokal (SharedPreferences, format JSON). */
public final class PlaylistStore {
    private static SharedPreferences sp;
    private static Context appCtx;

    private PlaylistStore() {}

    public static synchronized void init(Context c) {
        appCtx = c.getApplicationContext();
        if (sp == null) sp = appCtx.getSharedPreferences("audionix_playlists", Context.MODE_PRIVATE);
    }

    /** "Armada Band" -> "#armada-band". Kosong tetap kosong. */
    public static String normalizeTag(String raw) {
        if (raw == null) return "";
        String t = raw.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", "-");
        while (t.startsWith("#")) t = t.substring(1);
        t = t.replaceAll("[^a-z0-9_\\-]", "");
        return t.isEmpty() ? "" : "#" + t;
    }

    public static synchronized List<Models.Playlist> all() {
        List<Models.Playlist> out = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(sp.getString("list", "[]"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                List<Models.Track> tracks = new ArrayList<>();
                JSONArray ta = o.optJSONArray("tracks");
                if (ta != null) {
                    for (int j = 0; j < ta.length(); j++) {
                        JSONObject to = ta.optJSONObject(j);
                        if (to != null) tracks.add(Models.Track.fromJson(to));
                    }
                }
                out.add(new Models.Playlist(o.optString("id"), o.optString("name"),
                        o.optString("tag"), tracks, o.optLong("updated")));
            }
        } catch (Exception ignored) {
            // data rusak: abaikan
        }
        return out;
    }

    public static synchronized Models.Playlist get(String id) {
        for (Models.Playlist p : all()) {
            if (p.id.equals(id)) return p;
        }
        return null;
    }

    private static void writeAll(List<Models.Playlist> list) {
        try {
            JSONArray arr = new JSONArray();
            for (Models.Playlist p : list) {
                JSONObject o = new JSONObject();
                o.put("id", p.id);
                o.put("name", p.name);
                o.put("tag", p.tag);
                o.put("updated", p.updated);
                JSONArray ta = new JSONArray();
                for (Models.Track t : p.tracks) ta.put(t.toJson());
                o.put("tracks", ta);
                arr.put(o);
            }
            sp.edit().putString("list", arr.toString()).apply();
            if (appCtx != null) PlaylistWidget.refreshAll(appCtx);
        } catch (Exception ignored) {
            // gagal simpan: abaikan
        }
    }

    public static synchronized Models.Playlist create(String name, String tag) {
        List<Models.Playlist> list = all();
        String id = "pl_" + System.currentTimeMillis() + "_" + (int) (Math.random() * 1000);
        Models.Playlist p = new Models.Playlist(id, name.trim().isEmpty() ? "Playlist baru" : name.trim(),
                normalizeTag(tag), new ArrayList<>(), System.currentTimeMillis());
        list.add(0, p);
        writeAll(list);
        return p;
    }

    public static synchronized void save(Models.Playlist p) {
        List<Models.Playlist> list = all();
        p.updated = System.currentTimeMillis();
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).id.equals(p.id)) {
                list.set(i, p);
                writeAll(list);
                return;
            }
        }
        list.add(0, p);
        writeAll(list);
    }

    public static synchronized void delete(String id) {
        List<Models.Playlist> list = all();
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).id.equals(id)) {
                list.remove(i);
                break;
            }
        }
        writeAll(list);
    }

    /** @return jumlah lagu yang benar-benar ditambahkan (lagu yang sudah ada dilewati) */
    public static synchronized int addTracks(String id, List<Models.Track> tracks) {
        Models.Playlist p = get(id);
        if (p == null) return 0;
        int added = 0;
        for (Models.Track t : tracks) {
            boolean exists = false;
            for (Models.Track e : p.tracks) {
                if (e.videoId.equals(t.videoId)) {
                    exists = true;
                    break;
                }
            }
            if (!exists) {
                p.tracks.add(t);
                added++;
            }
        }
        if (added > 0) save(p);
        return added;
    }

    public static List<String> tags() {
        List<String> out = new ArrayList<>();
        for (Models.Playlist p : all()) {
            if (!p.tag.isEmpty() && !out.contains(p.tag)) out.add(p.tag);
        }
        return out;
    }
}
