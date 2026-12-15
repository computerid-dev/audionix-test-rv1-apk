package com.nugrohoyr.audionix;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import androidx.core.content.ContextCompat;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Unduhan offline memakai pengambil stream bawaan app (StreamResolver), tanpa layanan luar.
 * Audio diunduh per potongan 1 MB (seperti pemutaran) dan disimpan di penyimpanan internal app.
 */
public final class Downloads {
    public interface Listener {
        void onDownloadsChanged();
    }

    private static final long CHUNK = 1024L * 1024L;
    private static final ExecutorService EXEC = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final Map<String, Integer> PROGRESS = new ConcurrentHashMap<>(); // -1 antre, 0..99 berjalan
    private static final List<Listener> LISTENERS = new CopyOnWriteArrayList<>();

    private static Context app;
    private static File dir;
    private static SharedPreferences sp;
    private static volatile String currentTitle = "";

    private Downloads() {}

    public static synchronized void init(Context c) {
        if (app != null) return;
        app = c.getApplicationContext();
        dir = new File(app.getFilesDir(), "offline");
        //noinspection ResultOfMethodCallIgnored
        dir.mkdirs();
        sp = app.getSharedPreferences("audionix_downloads", Context.MODE_PRIVATE);
    }

    public static void addListener(Listener l) {
        LISTENERS.add(l);
    }

    public static void removeListener(Listener l) {
        LISTENERS.remove(l);
    }

    private static void changed() {
        MAIN.post(() -> {
            for (Listener l : LISTENERS) l.onDownloadsChanged();
        });
    }

    public static File file(String videoId) {
        return new File(dir, videoId + ".audio");
    }

    public static boolean isDownloaded(String videoId) {
        if (dir == null) return false;
        File f = file(videoId);
        return f.exists() && f.length() > 0 && meta().has(videoId);
    }

    /** -2 = tidak diunduh, -1 = antre, 0..99 = berjalan */
    public static int progress(String videoId) {
        Integer p = PROGRESS.get(videoId);
        return p == null ? -2 : p;
    }

    public static int activeCount() {
        return PROGRESS.size();
    }

    public static String currentTitle() {
        return currentTitle;
    }

    public static int currentProgress() {
        int best = 0;
        for (Integer p : PROGRESS.values()) best = Math.max(best, p);
        return best;
    }

    public static List<Models.Track> downloadedTracks() {
        List<Models.Track> out = new ArrayList<>();
        JSONObject m = meta();
        JSONArray names = m.names();
        if (names == null) return out;
        List<JSONObject> items = new ArrayList<>();
        for (int i = 0; i < names.length(); i++) {
            JSONObject o = m.optJSONObject(names.optString(i));
            if (o != null) items.add(o);
        }
        items.sort((a, b) -> Long.compare(b.optLong("ts"), a.optLong("ts")));
        for (JSONObject o : items) {
            Models.Track t = Models.Track.fromJson(o);
            if (isDownloaded(t.videoId)) out.add(t);
        }
        return out;
    }

    public static int downloadedCount(List<Models.Track> tracks) {
        int n = 0;
        for (Models.Track t : tracks) if (isDownloaded(t.videoId)) n++;
        return n;
    }

    public static void enqueue(Context c, Models.Track track) {
        List<Models.Track> one = new ArrayList<>();
        one.add(track);
        enqueue(c, one);
    }

    public static void enqueue(Context c, List<Models.Track> tracks) {
        boolean any = false;
        for (final Models.Track t : tracks) {
            if (t.videoId.isEmpty() || isDownloaded(t.videoId) || PROGRESS.containsKey(t.videoId)) continue;
            PROGRESS.put(t.videoId, -1);
            any = true;
            EXEC.execute(() -> download(t));
        }
        if (any) {
            try {
                ContextCompat.startForegroundService(c, new android.content.Intent(c, DownloadService.class));
            } catch (Exception ignored) {
                // tetap jalan di proses app walau layanan latar gagal dimulai
            }
            changed();
        }
    }

    public static void remove(String videoId) {
        //noinspection ResultOfMethodCallIgnored
        file(videoId).delete();
        try {
            JSONObject m = meta();
            m.remove(videoId);
            sp.edit().putString("meta", m.toString()).apply();
        } catch (Exception ignored) {
            // abaikan
        }
        changed();
    }

    // ---- internal ----

    private static JSONObject meta() {
        try {
            return new JSONObject(sp.getString("meta", "{}"));
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    private static synchronized void saveMeta(Models.Track t) throws Exception {
        JSONObject m = meta();
        JSONObject o = t.toJson();
        o.put("ts", System.currentTimeMillis());
        m.put(t.videoId, o);
        sp.edit().putString("meta", m.toString()).apply();
    }

    private static void download(Models.Track t) {
        final String id = t.videoId;
        File part = new File(dir, id + ".part");
        try {
            currentTitle = t.title;
            PROGRESS.put(id, 0);
            changed();

            String url = StreamResolver.resolve(id);
            boolean refetched = false;
            IOException failure = null;
            boolean done = false;
            for (int attempt = 0; attempt < 8 && !done; attempt++) {
                try {
                    downloadTo(part, id, url);
                    done = true;
                } catch (IOException e) {
                    failure = e;
                    String m = String.valueOf(e.getMessage());
                    if (!(m.contains("HTTP 403") || m.contains("HTTP 410") || m.contains("HTTP 404"))) throw e;
                    // Alamat ditolak: coba kandidat stream berikutnya
                    String next = StreamResolver.markBad(id, url);
                    if (next == null) {
                        if (refetched) throw e;
                        refetched = true;
                        StreamResolver.invalidate(id);
                        next = StreamResolver.resolve(id);
                    }
                    url = next;
                }
            }
            if (!done) throw failure != null ? failure : new IOException("Gagal mengunduh");

            File dest = file(id);
            //noinspection ResultOfMethodCallIgnored
            dest.delete();
            if (!part.renameTo(dest)) throw new IOException("Gagal menyimpan berkas");
            saveMeta(t);
        } catch (final Exception e) {
            //noinspection ResultOfMethodCallIgnored
            part.delete();
            MAIN.post(() -> Toast.makeText(app, "Gagal mengunduh " + t.title + ": " + e.getMessage(),
                    Toast.LENGTH_LONG).show());
        } finally {
            PROGRESS.remove(id);
            if (PROGRESS.isEmpty()) currentTitle = "";
            changed();
        }
    }

    private static void downloadTo(File part, String id, String url) throws IOException {
        PROGRESS.put(id, 0);
        changed();
        long total = -1;
        try {
            String v = android.net.Uri.parse(url).getQueryParameter("clen");
            if (v != null) total = Long.parseLong(v);
        } catch (Exception ignored) {
            // tanpa panjang: unduh sekali jalan
        }

        try (FileOutputStream out = new FileOutputStream(part)) {
            if (total > 0) {
                long pos = 0;
                int rn = 0;
                while (pos < total) {
                    long end = Math.min(total, pos + CHUNK) - 1;
                    byte[] data = fetchWithRetry(url + "&range=" + pos + "-" + end + "&rn=" + (++rn));
                    out.write(data);
                    pos += data.length;
                    if (data.length == 0) throw new IOException("Potongan kosong");
                    PROGRESS.put(id, (int) Math.min(99, pos * 100 / total));
                    changed();
                }
            } else {
                streamTo(url, out);
            }
        }
    }

    private static HttpURLConnection open(String url) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(30000);
        for (java.util.Map.Entry<String, String> h : AxDownloader.streamHeaders(url).entrySet()) {
            c.setRequestProperty(h.getKey(), h.getValue());
        }
        int code = c.getResponseCode();
        if (code != 200 && code != 206) {
            c.disconnect();
            throw new IOException("Server membalas HTTP " + code);
        }
        return c;
    }

    private static byte[] fetchWithRetry(String url) throws IOException {
        IOException last = null;
        for (int attempt = 0; attempt < 3; attempt++) {
            HttpURLConnection c = null;
            try {
                c = open(url);
                ByteArrayOutputStream buf = new ByteArrayOutputStream((int) CHUNK);
                try (InputStream in = c.getInputStream()) {
                    byte[] b = new byte[16384];
                    int n;
                    while ((n = in.read(b)) > 0) buf.write(b, 0, n);
                }
                return buf.toByteArray();
            } catch (IOException e) {
                last = e;
                String m = String.valueOf(e.getMessage());
                if (m.contains("HTTP 403") || m.contains("HTTP 410") || m.contains("HTTP 404")) throw e;
            } finally {
                if (c != null) c.disconnect();
            }
        }
        throw last == null ? new IOException("Gagal mengunduh") : last;
    }

    private static void streamTo(String url, OutputStream out) throws IOException {
        HttpURLConnection c = open(url);
        try (InputStream in = c.getInputStream()) {
            byte[] b = new byte[16384];
            int n;
            while ((n = in.read(b)) > 0) out.write(b, 0, n);
        } finally {
            c.disconnect();
        }
    }
}
