package com.nugrohoyr.audionix;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Statistik dengar: waktu per hari (untuk streak) dan riwayat putar (untuk lagu dan artis teratas). */
public final class StatsStore {
    private static final long STREAK_MIN_MS = 30_000L; // minimal 30 detik per hari dihitung
    private static final int MAX_EVENTS = 4000;
    private static SharedPreferences sp;
    private static final SimpleDateFormat DF = new SimpleDateFormat("yyyy-MM-dd", Locale.US);

    private StatsStore() {}

    public static final class SongStat {
        public final Models.Track track;
        public final int count;

        SongStat(Models.Track t, int c) {
            track = t;
            count = c;
        }
    }

    public static final class ArtistStat {
        public final String artist;
        public final String thumbnail;
        public final int count;

        ArtistStat(String a, String th, int c) {
            artist = a;
            thumbnail = th;
            count = c;
        }
    }

    public static final String[] TIER_NAMES = {"Percikan", "Menyala", "Berkobar", "Membara", "Api Abadi"};
    public static final int[] TIER_DAYS = {1, 3, 7, 14, 30};

    public static synchronized void init(Context c) {
        if (sp == null) sp = c.getApplicationContext().getSharedPreferences("audionix_stats", Context.MODE_PRIVATE);
    }

    private static String key(long ts) {
        synchronized (DF) {
            return DF.format(new Date(ts));
        }
    }

    private static JSONObject days() {
        try {
            return new JSONObject(sp.getString("days", "{}"));
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    private static JSONArray events() {
        try {
            return new JSONArray(sp.getString("events", "[]"));
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    public static synchronized void addListened(long ms) {
        if (sp == null || ms <= 0) return;
        try {
            JSONObject d = days();
            String k = key(System.currentTimeMillis());
            d.put(k, d.optLong(k, 0) + ms);
            sp.edit().putString("days", d.toString()).apply();
        } catch (Exception ignored) {
            // abaikan
        }
    }

    // ---- waktu fokus (Mode Fokus) ----
    private static JSONObject focusMap() {
        try {
            return new JSONObject(sp.getString("focus", "{}"));
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    public static synchronized void addFocus(long ms) {
        if (sp == null || ms < 60_000L) return;
        try {
            JSONObject m = focusMap();
            String k = key(System.currentTimeMillis());
            JSONObject d = m.optJSONObject(k);
            if (d == null) d = new JSONObject();
            d.put("ms", d.optLong("ms", 0) + ms);
            d.put("n", d.optInt("n", 0) + 1);
            m.put(k, d);
            sp.edit().putString("focus", m.toString()).apply();
        } catch (Exception ignored) {
            // abaikan
        }
    }

    public static synchronized long focusMinutesToday() {
        if (sp == null) return 0;
        JSONObject d = focusMap().optJSONObject(key(System.currentTimeMillis()));
        return d == null ? 0 : d.optLong("ms", 0) / 60000L;
    }

    public static synchronized int focusSessionsToday() {
        if (sp == null) return 0;
        JSONObject d = focusMap().optJSONObject(key(System.currentTimeMillis()));
        return d == null ? 0 : d.optInt("n", 0);
    }

    public static synchronized void recordPlay(Models.Track t) {
        if (sp == null || t == null || t.videoId.isEmpty()) return;
        try {
            JSONArray ev = events();
            JSONObject o = t.toJson();
            o.put("ts", System.currentTimeMillis());
            ev.put(o);
            if (ev.length() > MAX_EVENTS) {
                JSONArray trimmed = new JSONArray();
                for (int i = ev.length() - MAX_EVENTS; i < ev.length(); i++) trimmed.put(ev.get(i));
                ev = trimmed;
            }
            sp.edit().putString("events", ev.toString()).apply();
        } catch (Exception ignored) {
            // abaikan
        }
    }

    private static boolean listenedOn(JSONObject d, String dayKey) {
        return d.optLong(dayKey, 0) >= STREAK_MIN_MS;
    }

    public static synchronized int currentStreak() {
        if (sp == null) return 0;
        JSONObject d = days();
        Calendar c = Calendar.getInstance();
        if (!listenedOn(d, key(c.getTimeInMillis()))) c.add(Calendar.DAY_OF_YEAR, -1);
        int n = 0;
        while (listenedOn(d, key(c.getTimeInMillis()))) {
            n++;
            c.add(Calendar.DAY_OF_YEAR, -1);
        }
        return n;
    }

    public static synchronized boolean listenedToday() {
        return sp != null && listenedOn(days(), key(System.currentTimeMillis()));
    }

    public static synchronized int totalDays() {
        if (sp == null) return 0;
        JSONObject d = days();
        int n = 0;
        Iterator<String> it = d.keys();
        while (it.hasNext()) if (listenedOn(d, it.next())) n++;
        return n;
    }

    public static synchronized int longestStreak() {
        if (sp == null) return 0;
        JSONObject d = days();
        List<String> keys = new ArrayList<>();
        Iterator<String> it = d.keys();
        while (it.hasNext()) {
            String k = it.next();
            if (listenedOn(d, k)) keys.add(k);
        }
        Collections.sort(keys);
        int best = 0, run = 0;
        String prev = null;
        for (String k : keys) {
            if (prev != null && isNextDay(prev, k)) run++;
            else run = 1;
            best = Math.max(best, run);
            prev = k;
        }
        return best;
    }

    private static boolean isNextDay(String a, String b) {
        try {
            Date da;
            synchronized (DF) {
                da = DF.parse(a);
            }
            Calendar c = Calendar.getInstance();
            c.setTime(da);
            c.add(Calendar.DAY_OF_YEAR, 1);
            return key(c.getTimeInMillis()).equals(b);
        } catch (Exception e) {
            return false;
        }
    }

    /** Menit mendengar sejak waktu tertentu (0 = semua). */
    public static synchronized long minutesSince(long fromTs) {
        if (sp == null) return 0;
        JSONObject d = days();
        String from = fromTs <= 0 ? "0000-00-00" : key(fromTs);
        long ms = 0;
        Iterator<String> it = d.keys();
        while (it.hasNext()) {
            String k = it.next();
            if (k.compareTo(from) >= 0) ms += d.optLong(k, 0);
        }
        return ms / 60000L;
    }

    public static synchronized int playsSince(long fromTs) {
        if (sp == null) return 0;
        JSONArray ev = events();
        int n = 0;
        for (int i = 0; i < ev.length(); i++) {
            JSONObject o = ev.optJSONObject(i);
            if (o != null && o.optLong("ts") >= fromTs) n++;
        }
        return n;
    }

    public static synchronized List<SongStat> topSongs(long fromTs, int limit) {
        List<SongStat> out = new ArrayList<>();
        if (sp == null) return out;
        JSONArray ev = events();
        Map<String, Integer> counts = new HashMap<>();
        Map<String, Models.Track> tracks = new HashMap<>();
        for (int i = 0; i < ev.length(); i++) {
            JSONObject o = ev.optJSONObject(i);
            if (o == null || o.optLong("ts") < fromTs) continue;
            Models.Track t = Models.Track.fromJson(o);
            Integer c = counts.get(t.videoId);
            counts.put(t.videoId, c == null ? 1 : c + 1);
            tracks.put(t.videoId, t);
        }
        for (Map.Entry<String, Integer> e : counts.entrySet()) out.add(new SongStat(tracks.get(e.getKey()), e.getValue()));
        Collections.sort(out, (a, b) -> Integer.compare(b.count, a.count));
        return out.size() > limit ? new ArrayList<>(out.subList(0, limit)) : out;
    }

    public static synchronized List<ArtistStat> topArtists(long fromTs, int limit) {
        List<ArtistStat> out = new ArrayList<>();
        if (sp == null) return out;
        JSONArray ev = events();
        Map<String, Integer> counts = new HashMap<>();
        Map<String, String> thumbs = new HashMap<>();
        for (int i = 0; i < ev.length(); i++) {
            JSONObject o = ev.optJSONObject(i);
            if (o == null || o.optLong("ts") < fromTs) continue;
            String artist = o.optString("artist");
            if (artist.isEmpty()) continue;
            Integer c = counts.get(artist);
            counts.put(artist, c == null ? 1 : c + 1);
            thumbs.put(artist, o.optString("thumbnail"));
        }
        for (Map.Entry<String, Integer> e : counts.entrySet()) {
            out.add(new ArtistStat(e.getKey(), thumbs.get(e.getKey()), e.getValue()));
        }
        Collections.sort(out, (a, b) -> Integer.compare(b.count, a.count));
        return out.size() > limit ? new ArrayList<>(out.subList(0, limit)) : out;
    }

    public static String tierName(int streak) {
        String name = "Belum mulai";
        for (int i = 0; i < TIER_DAYS.length; i++) if (streak >= TIER_DAYS[i]) name = TIER_NAMES[i];
        return name;
    }

    /** @return {tierDariTarget, hariTersisa} atau null bila sudah tingkat tertinggi */
    public static int[] nextTier(int streak) {
        for (int i = 0; i < TIER_DAYS.length; i++) {
            if (streak < TIER_DAYS[i]) return new int[]{i, TIER_DAYS[i] - streak};
        }
        return null;
    }
}
