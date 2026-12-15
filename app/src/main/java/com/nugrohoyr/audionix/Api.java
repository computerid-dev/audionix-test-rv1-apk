package com.nugrohoyr.audionix;

import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Klien untuk endpoint /api/music/* milik versi web Audionix. */
public final class Api {
    private static final ExecutorService IO = Executors.newFixedThreadPool(3);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final String REGION = "ID";

    private Api() {}

    public interface Callback<T> {
        void onResult(T result, Exception error);
    }

    private interface Job<T> {
        T run() throws Exception;
    }

    private static <T> void async(Job<T> job, Callback<T> cb) {
        IO.execute(() -> {
            T result = null;
            Exception error = null;
            try {
                result = job.run();
            } catch (Exception e) {
                error = e;
            }
            final T r = result;
            final Exception e = error;
            MAIN.post(() -> cb.onResult(r, e));
        });
    }

    private static String enc(String s) throws IOException {
        return URLEncoder.encode(s == null ? "" : s, "UTF-8");
    }

    private static String get(String path) throws IOException {
        String base = Prefs.apiUrl();
        if (base.contains("GANTI-DENGAN")) {
            throw new IOException("Alamat server belum diatur. Buka Pengaturan > Server, lalu isi alamat Vercel web Audionix.");
        }
        HttpURLConnection c = (HttpURLConnection) new URL(base + path).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(30000);
        c.setRequestProperty("Accept", "application/json");
        c.setRequestProperty("User-Agent", "Audionix-Android/" + BuildConfig.VERSION_NAME);
        int code = c.getResponseCode();
        if (code >= 400) {
            throw new IOException("Server membalas HTTP " + code + " dari " + base
                    + (code == 404 ? " (periksa alamat server di Pengaturan > Server)" : ""));
        }
        try (InputStream in = c.getInputStream()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return out.toString("UTF-8");
        } finally {
            c.disconnect();
        }
    }

    public static void home(String mood, Callback<List<Models.Shelf>> cb) {
        async(() -> {
            JSONObject root = new JSONObject(get("/api/music/home?gl=" + REGION + "&mood=" + enc(mood)));
            JSONArray arr = root.optJSONArray("shelves");
            List<Models.Shelf> out = new ArrayList<>();
            if (arr == null) return out;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject s = arr.optJSONObject(i);
                if (s == null) continue;
                List<Models.Item> items = Models.Item.listFrom(s.optJSONArray("items"));
                if (!items.isEmpty()) {
                    out.add(new Models.Shelf(s.optString("id"), s.optString("title"), items));
                }
            }
            return out;
        }, cb);
    }

    /** Versi sinkron (panggil dari thread latar, bukan thread utama). */
    public static List<Models.Item> searchSync(String query, String type) throws Exception {
        JSONObject root = new JSONObject(get(
                "/api/music/search?gl=" + REGION + "&type=" + enc(type) + "&q=" + enc(query)));
        return Models.Item.listFrom(root.optJSONArray("results"));
    }

    public static void search(String query, String type, Callback<List<Models.Item>> cb) {
        async(() -> {
            JSONObject root = new JSONObject(get(
                    "/api/music/search?gl=" + REGION + "&type=" + enc(type) + "&q=" + enc(query)));
            return Models.Item.listFrom(root.optJSONArray("results"));
        }, cb);
    }

    public static void detail(String kind, String id, Callback<Models.Detail> cb) {
        async(() -> {
            JSONObject root = new JSONObject(get(
                    "/api/music/detail?gl=" + REGION + "&kind=" + enc(kind) + "&id=" + enc(id)));
            List<Models.Track> tracks = new ArrayList<>();
            JSONArray arr = root.optJSONArray("tracks");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o == null) continue;
                    Models.Track t = Models.Track.fromJson(o);
                    if (!t.videoId.isEmpty()) tracks.add(t);
                }
            }
            return new Models.Detail(root.optString("title"), root.optString("subtitle"),
                    root.optString("thumbnail"), tracks);
        }, cb);
    }

    public static void upNext(String videoId, Callback<List<Models.Track>> cb) {
        async(() -> {
            JSONObject root = new JSONObject(get(
                    "/api/music/up-next?gl=" + REGION + "&videoId=" + enc(videoId)));
            List<Models.Track> tracks = new ArrayList<>();
            JSONArray arr = root.optJSONArray("tracks");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o == null) continue;
                    Models.Track t = Models.Track.fromJson(o);
                    if (!t.videoId.isEmpty()) tracks.add(t);
                }
            }
            return tracks;
        }, cb);
    }

    public static void lyrics(Models.Track t, Callback<Models.Lyrics> cb) {
        async(() -> {
            JSONObject root = new JSONObject(get("/api/music/lyrics?videoId=" + enc(t.videoId)
                    + "&title=" + enc(t.title) + "&artist=" + enc(t.artist)
                    + "&duration=" + t.durationSec));
            boolean synced = root.optBoolean("synced", false);
            JSONArray arr = root.optJSONArray("lines");
            int n = arr == null ? 0 : arr.length();
            long[] times = new long[n];
            String[] lines = new String[n];
            for (int i = 0; i < n; i++) {
                JSONObject o = arr.optJSONObject(i);
                times[i] = o == null ? 0 : (long) (o.optDouble("timeSec", 0) * 1000);
                lines[i] = o == null ? "" : o.optString("text", "");
            }
            String plain = root.isNull("plainText") ? "" : root.optString("plainText", "");
            return new Models.Lyrics(synced && n > 0, times, lines, plain);
        }, cb);
    }
}
