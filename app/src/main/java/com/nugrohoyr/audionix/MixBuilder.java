package com.nugrohoyr.audionix;

import android.content.Context;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Mix Mingguan: lagu teratas 30 hari + rekomendasinya, disimpan sebagai playlist #mix. */
public final class MixBuilder {
    private MixBuilder() {}

    public static final String NAME = "Mix Mingguan";
    public static final String TAG = "#mix";
    private static final int SEEDS = 5;
    private static final int PER_SEED = 8;
    private static final int MAX = 40;

    private static boolean running = false;

    public interface Done {
        void onDone(Models.Playlist playlist, Exception error);
    }

    public static void build(Context ctx, final Done cb) {
        if (running) return;
        final Context app = ctx.getApplicationContext();
        final List<Models.Track> seeds = new ArrayList<>();
        long from = System.currentTimeMillis() - 30L * 24 * 3600 * 1000;
        for (StatsStore.SongStat s : StatsStore.topSongs(from, SEEDS)) seeds.add(s.track);
        if (seeds.isEmpty()) addSome(seeds, Prefs.liked());
        if (seeds.isEmpty()) addSome(seeds, Prefs.history());
        if (seeds.isEmpty()) {
            cb.onDone(null, new Exception("Belum ada lagu buat dijadikan acuan. Putar atau sukai beberapa lagu dulu."));
            return;
        }
        running = true;
        final Map<String, Models.Track> out = new LinkedHashMap<>();
        for (Models.Track t : seeds) out.put(t.videoId, t);
        final int[] failed = {0};
        step(app, seeds, 0, out, failed, cb);
    }

    private static void addSome(List<Models.Track> to, List<Models.Track> from) {
        for (Models.Track t : from) {
            if (to.size() >= SEEDS) break;
            if (!t.videoId.isEmpty()) to.add(t);
        }
    }

    private static void step(final Context app, final List<Models.Track> seeds, final int i,
                             final Map<String, Models.Track> out, final int[] failed, final Done cb) {
        if (i >= seeds.size()) {
            running = false;
            if (failed[0] == seeds.size()) {
                cb.onDone(null, new Exception("Gagal ambil rekomendasi. Cek koneksi dan alamat server."));
                return;
            }
            cb.onDone(save(out), null);
            return;
        }
        Api.upNext(seeds.get(i).videoId, (list, err) -> {
            if (err != null || list == null) {
                failed[0]++;
            } else {
                int added = 0;
                for (Models.Track t : list) {
                    if (added >= PER_SEED || out.size() >= MAX) break;
                    if (t.videoId.isEmpty() || out.containsKey(t.videoId)) continue;
                    out.put(t.videoId, t);
                    added++;
                }
            }
            step(app, seeds, i + 1, out, failed, cb);
        });
    }

    private static Models.Playlist save(Map<String, Models.Track> out) {
        // ganti playlist Mix Mingguan lama kalau ada
        for (Models.Playlist p : PlaylistStore.all()) {
            if (NAME.equals(p.name) && TAG.equals(p.tag)) PlaylistStore.delete(p.id);
        }
        Models.Playlist p = PlaylistStore.create(NAME, TAG);
        List<Models.Track> tracks = new ArrayList<>(out.values());
        if (tracks.size() > MAX) tracks = new ArrayList<>(tracks.subList(0, MAX));
        PlaylistStore.addTracks(p.id, tracks);
        Models.Playlist saved = PlaylistStore.get(p.id);
        return saved != null ? saved : p;
    }

    /** Dipakai tombol di Pengaturan dan Statistik. label boleh null. */
    public static void buildAndShow(final Context ctx, final TextView label) {
        if (running) {
            Toast.makeText(ctx, "Mix lagi dibuat, tunggu bentar", Toast.LENGTH_SHORT).show();
            return;
        }
        final CharSequence old = label == null ? null : label.getText();
        if (label != null) label.setText("Lagi bikin Mix...");
        build(ctx, (playlist, err) -> {
            if (label != null) label.setText(old);
            if (err != null || playlist == null) {
                Toast.makeText(ctx, err == null ? "Gagal membuat Mix" : err.getMessage(), Toast.LENGTH_LONG).show();
                return;
            }
            final List<Models.Track> tracks = new ArrayList<>(playlist.tracks);
            try {
                new AlertDialog.Builder(ctx)
                        .setTitle("Mix siap")
                        .setMessage(tracks.size() + " lagu masuk ke playlist \"" + NAME + "\".")
                        .setPositiveButton("Putar", (d, w) ->
                                PlayerHub.get(ctx).playQueue(tracks, 0, false, true))
                        .setNegativeButton("Tutup", null)
                        .show();
            } catch (Exception e) {
                Toast.makeText(ctx, "Mix siap, " + tracks.size() + " lagu", Toast.LENGTH_LONG).show();
            }
        });
    }
}
