package com.nugrohoyr.audionix;

import android.content.Context;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import java.util.ArrayList;
import java.util.List;

/** Dialog bersama: playlist baru, ubah playlist, pilih playlist, menu lagu. */
public final class Dialogs {
    private Dialogs() {}

    private static LinearLayout form(Context c, String name, String tag, EditText[] out) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = Design.dp(c, 22);
        box.setPadding(pad, Design.dp(c, 8), pad, 0);
        EditText n = new EditText(c);
        n.setHint("Nama playlist");
        n.setSingleLine(true);
        n.setText(name);
        n.setSelection(n.getText().length());
        EditText t = new EditText(c);
        t.setHint("Tag, contoh: #armada (boleh kosong)");
        t.setSingleLine(true);
        t.setText(tag);
        box.addView(n, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        box.addView(t, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        out[0] = n;
        out[1] = t;
        return box;
    }

    /** Ambil ID playlist dari link YouTube / YouTube Music, atau pakai teks apa adanya sebagai ID. */
    public static String extractPlaylistId(String input) {
        String t = input == null ? "" : input.trim();
        if (t.isEmpty()) return "";
        if (t.startsWith("http")) {
            try {
                String q = android.net.Uri.parse(t).getQueryParameter("list");
                return q == null ? "" : q;
            } catch (Exception e) {
                return "";
            }
        }
        return t;
    }

    /** Impor playlist dari YouTube Music (link atau ID) jadi playlist lokal. */
    public static void importYt(final Context c, final Runnable onDone) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = Design.dp(c, 22);
        box.setPadding(pad, Design.dp(c, 8), pad, 0);
        final EditText et = new EditText(c);
        et.setHint("Link atau ID playlist YouTube / YT Music");
        et.setSingleLine(true);
        try {
            android.content.ClipboardManager cm =
                    (android.content.ClipboardManager) c.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null && cm.hasPrimaryClip() && cm.getPrimaryClip().getItemCount() > 0) {
                CharSequence clip = cm.getPrimaryClip().getItemAt(0).getText();
                if (clip != null && clip.toString().contains("list=")) et.setText(clip.toString());
            }
        } catch (Exception ignored) {
            // clipboard tidak bisa dibaca: abaikan
        }
        box.addView(et, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        new AlertDialog.Builder(c)
                .setTitle("Impor playlist YouTube")
                .setMessage("Tempel link playlist (contoh: youtube.com/playlist?list=...). Playlist harus publik atau tidak publik (bukan pribadi).")
                .setView(box)
                .setPositiveButton("Impor", (d, w) -> {
                    final String pid = extractPlaylistId(et.getText().toString());
                    if (pid.isEmpty()) {
                        Toast.makeText(c, "Link atau ID playlist tidak valid", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    Toast.makeText(c, "Mengimpor playlist…", Toast.LENGTH_SHORT).show();
                    Api.detail("playlist", pid, (detail, e) -> {
                        if (e != null || detail == null || detail.tracks.isEmpty()) {
                            Toast.makeText(c, "Gagal mengimpor. Periksa link atau ID, dan pastikan playlist tidak pribadi.",
                                    Toast.LENGTH_LONG).show();
                            return;
                        }
                        String name = detail.title.isEmpty() ? "Impor " + pid.substring(0, Math.min(8, pid.length()))
                                : detail.title;
                        Models.Playlist pl = PlaylistStore.create(name, "#yt");
                        int n = PlaylistStore.addTracks(pl.id, detail.tracks);
                        Toast.makeText(c, n + " lagu diimpor ke \"" + name + "\"", Toast.LENGTH_LONG).show();
                        if (onDone != null) onDone.run();
                    });
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    /** Buat playlist baru; lagu awal (boleh kosong) langsung dimasukkan. */
    public static void newPlaylist(Context c, List<Models.Track> initial, Runnable onDone) {
        final EditText[] f = new EditText[2];
        LinearLayout box = form(c, "", "", f);
        new AlertDialog.Builder(c)
                .setTitle("Playlist baru")
                .setView(box)
                .setPositiveButton("Buat", (d, w) -> {
                    Models.Playlist p = PlaylistStore.create(f[0].getText().toString(), f[1].getText().toString());
                    if (initial != null && !initial.isEmpty()) {
                        int n = PlaylistStore.addTracks(p.id, initial);
                        Toast.makeText(c, n + " lagu ditambahkan ke " + p.name, Toast.LENGTH_SHORT).show();
                    }
                    if (onDone != null) onDone.run();
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    public static void editPlaylist(Context c, Models.Playlist p, Runnable onDone) {
        final EditText[] f = new EditText[2];
        LinearLayout box = form(c, p.name, p.tag, f);
        new AlertDialog.Builder(c)
                .setTitle("Ubah playlist")
                .setView(box)
                .setPositiveButton("Simpan", (d, w) -> {
                    String name = f[0].getText().toString().trim();
                    if (!name.isEmpty()) p.name = name;
                    p.tag = PlaylistStore.normalizeTag(f[1].getText().toString());
                    PlaylistStore.save(p);
                    if (onDone != null) onDone.run();
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    public static void pickPlaylist(Context c, List<Models.Track> tracks) {
        final List<Models.Playlist> all = PlaylistStore.all();
        String[] items = new String[all.size() + 1];
        for (int i = 0; i < all.size(); i++) {
            Models.Playlist p = all.get(i);
            items[i] = p.name + (p.tag.isEmpty() ? "" : "  " + p.tag);
        }
        items[all.size()] = "+ Playlist baru…";
        new AlertDialog.Builder(c)
                .setTitle("Tambah ke playlist")
                .setItems(items, (d, which) -> {
                    if (which == all.size()) {
                        newPlaylist(c, tracks, null);
                        return;
                    }
                    Models.Playlist p = all.get(which);
                    int added = PlaylistStore.addTracks(p.id, tracks);
                    Toast.makeText(c, added > 0 ? added + " lagu ditambahkan ke " + p.name
                            : "Lagu sudah ada di " + p.name, Toast.LENGTH_SHORT).show();
                })
                .show();
    }

    public static void pickPlaylist(Context c, Models.Track track) {
        List<Models.Track> one = new ArrayList<>();
        one.add(track);
        pickPlaylist(c, one);
    }

    public interface TracksCallback {
        void onPicked(List<Models.Track> picked);
    }

    /** Daftar lagu dengan kotak centang; hasilnya dikirim ke callback saat "Tambahkan". */
    public static void multiPick(Context c, String title, final List<Models.Track> tracks, final TracksCallback cb) {
        if (tracks == null || tracks.isEmpty()) {
            Toast.makeText(c, "Tidak ada lagu di sini", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] items = new String[tracks.size()];
        for (int i = 0; i < items.length; i++) items[i] = tracks.get(i).title + " · " + tracks.get(i).artist;
        final boolean[] checked = new boolean[items.length];
        new AlertDialog.Builder(c)
                .setTitle(title)
                .setMultiChoiceItems(items, checked, (d, which, isChecked) -> checked[which] = isChecked)
                .setPositiveButton("Tambahkan", (d, w) -> {
                    List<Models.Track> picked = new ArrayList<>();
                    for (int i = 0; i < checked.length; i++) if (checked[i]) picked.add(tracks.get(i));
                    if (!picked.isEmpty()) cb.onPicked(picked);
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    public static void addToPoster(Context c, Models.Track t) {
        boolean added = PosterStore.add(t);
        Toast.makeText(c, added ? "Masuk list poster (" + PosterStore.list().size() + " lagu)"
                : "Lagu sudah ada di list poster", Toast.LENGTH_SHORT).show();
    }

    /** Menu tahan-lama pada sebuah lagu. */
    public static void trackMenu(Context c, Models.Track t) {
        boolean has = Downloads.isDownloaded(t.videoId);
        String[] items = {"Tambah ke playlist", "Masukkan ke list poster", has ? "Hapus unduhan" : "Unduh untuk offline"};
        new AlertDialog.Builder(c)
                .setTitle(t.title)
                .setItems(items, (d, which) -> {
                    if (which == 0) {
                        pickPlaylist(c, t);
                    } else if (which == 1) {
                        addToPoster(c, t);
                    } else if (has) {
                        Downloads.remove(t.videoId);
                    } else {
                        Downloads.enqueue(c, t);
                        Toast.makeText(c, "Mulai mengunduh…", Toast.LENGTH_SHORT).show();
                    }
                })
                .show();
    }
}
