package com.nugrohoyr.audionix;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Pengaturan dan koleksi lokal (disukai, riwayat). */
public final class Prefs {
    private static SharedPreferences sp;

    private Prefs() {}

    public static synchronized void init(Context c) {
        if (sp == null) {
            sp = c.getApplicationContext().getSharedPreferences("audionix", Context.MODE_PRIVATE);
        }
    }

    public static boolean dark() { return sp.getBoolean("dark", true); }
    public static void setDark(boolean v) { sp.edit().putBoolean("dark", v).apply(); }

    public static boolean pureBlack() { return sp.getBoolean("pureBlack", true); }
    public static void setPureBlack(boolean v) { sp.edit().putBoolean("pureBlack", v).apply(); }

    /** neo | crystal | glass | neu */
    public static String design() { return sp.getString("design", "neo"); }
    public static void setDesign(String v) { sp.edit().putString("design", v).apply(); }

    public static boolean askedBattery() { return sp.getBoolean("askedBattery", false); }
    public static void setAskedBattery() { sp.edit().putBoolean("askedBattery", true).apply(); }

    /** Alamat backend web Audionix. Bisa diubah dari Pengaturan tanpa build ulang. */
    public static String apiUrl() {
        String v = sp.getString("apiUrl", "");
        return v.isEmpty() ? BuildConfig.API_BASE_URL : v;
    }

    public static void setApiUrl(String raw) {
        String v = raw == null ? "" : raw.trim();
        while (v.endsWith("/")) v = v.substring(0, v.length() - 1);
        if (!v.isEmpty() && !v.startsWith("http://") && !v.startsWith("https://")) v = "https://" + v;
        sp.edit().putString("apiUrl", v).apply();
    }

    public static boolean autoPopout() { return sp.getBoolean("autoPopout", false); }
    public static void setAutoPopout(boolean v) { sp.edit().putBoolean("autoPopout", v).apply(); }

    public static String iconStyle() { return sp.getString("iconStyle", "default"); }
    public static void setIconStyle(String v) { sp.edit().putString("iconStyle", v).apply(); }

    /** Efek kaca Crystal dengan blur latar sungguhan (lebih berat, bisa dimatikan). */
    public static boolean glassBlur() { return sp.getBoolean("glassBlur", true); }
    public static void setGlassBlur(boolean v) { sp.edit().putBoolean("glassBlur", v).apply(); }

    /** Pulau musik: kapsul melayang di atas app lain saat musik main. */
    public static boolean island() { return sp.getBoolean("island", false); }
    public static void setIsland(boolean v) { sp.edit().putBoolean("island", v).apply(); }

    /** Lirik layar kunci permanen: setiap layar mati saat musik main, layar kunci menampilkan lirik. */
    public static boolean lockLyrics() { return sp.getBoolean("lockLyrics", false); }
    public static void setLockLyrics(boolean v) { sp.edit().putBoolean("lockLyrics", v).apply(); }

    public static boolean streakHome() { return sp.getBoolean("streakHome", true); }
    public static void setStreakHome(boolean v) { sp.edit().putBoolean("streakHome", v).apply(); }

    /** Chip status musik di bilah status (Android 16 ke atas). */
    public static boolean statusChip() { return sp.getBoolean("statusChip", false); }
    public static void setStatusChip(boolean v) { sp.edit().putBoolean("statusChip", v).apply(); }

    // Gaya widget per widget: glass | dark | light | cover
    public static String widgetStyle(int id) { return sp.getString("wstyle_" + id, "glass"); }
    public static void setWidgetStyle(int id, String style) { sp.edit().putString("wstyle_" + id, style).apply(); }
    public static void removeWidgetStyle(int id) { sp.edit().remove("wstyle_" + id).apply(); }

    // Riwayat pencarian
    public static boolean saveSearchHistory() { return sp.getBoolean("saveSearchHistory", true); }
    public static void setSaveSearchHistory(boolean v) { sp.edit().putBoolean("saveSearchHistory", v).apply(); }

    public static List<String> searchHistory() {
        List<String> out = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(sp.getString("searchHistory", "[]"));
            for (int i = 0; i < arr.length(); i++) out.add(arr.optString(i));
        } catch (Exception ignored) {
            // data rusak: abaikan
        }
        return out;
    }

    public static void addSearchQuery(String q) {
        String t = q == null ? "" : q.trim();
        if (t.isEmpty() || !saveSearchHistory()) return;
        List<String> list = searchHistory();
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).equalsIgnoreCase(t)) {
                list.remove(i);
                break;
            }
        }
        list.add(0, t);
        while (list.size() > 30) list.remove(list.size() - 1);
        writeStrings("searchHistory", list);
    }

    public static void removeSearchQuery(String q) {
        List<String> list = searchHistory();
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).equalsIgnoreCase(q)) {
                list.remove(i);
                break;
            }
        }
        writeStrings("searchHistory", list);
    }

    public static void clearSearchHistory() { sp.edit().remove("searchHistory").apply(); }

    private static void writeStrings(String key, List<String> list) {
        JSONArray arr = new JSONArray();
        for (String s : list) arr.put(s);
        sp.edit().putString(key, arr.toString()).apply();
    }

    public static boolean autoRadio() { return sp.getBoolean("autoRadio", true); }
    public static void setAutoRadio(boolean v) { sp.edit().putBoolean("autoRadio", v).apply(); }

    public static List<Models.Track> liked() { return readTracks("liked"); }
    public static List<Models.Track> history() { return readTracks("history"); }

    public static boolean isLiked(String videoId) {
        for (Models.Track t : liked()) {
            if (t.videoId.equals(videoId)) return true;
        }
        return false;
    }

    /** @return status disukai yang baru */
    public static boolean toggleLike(Models.Track track) {
        List<Models.Track> list = liked();
        boolean found = false;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).videoId.equals(track.videoId)) {
                list.remove(i);
                found = true;
                break;
            }
        }
        if (!found) list.add(0, track);
        writeTracks("liked", list);
        return !found;
    }

    public static void addHistory(Models.Track track) {
        List<Models.Track> list = history();
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).videoId.equals(track.videoId)) {
                list.remove(i);
                break;
            }
        }
        list.add(0, track);
        while (list.size() > 100) list.remove(list.size() - 1);
        writeTracks("history", list);
    }

    private static List<Models.Track> readTracks(String key) {
        List<Models.Track> out = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(sp.getString(key, "[]"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null) out.add(Models.Track.fromJson(o));
            }
        } catch (Exception ignored) {
            // data rusak: abaikan
        }
        return out;
    }

    private static void writeTracks(String key, List<Models.Track> list) {
        try {
            JSONArray arr = new JSONArray();
            for (Models.Track t : list) arr.put(t.toJson());
            sp.edit().putString(key, arr.toString()).apply();
        } catch (Exception ignored) {
            // gagal simpan: abaikan
        }
    }
}
