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

    /** Menu tahan-lama pada sebuah lagu. */
    public static void trackMenu(Context c, Models.Track t) {
        boolean has = Downloads.isDownloaded(t.videoId);
        String[] items = {"Tambah ke playlist", has ? "Hapus unduhan" : "Unduh untuk offline"};
        new AlertDialog.Builder(c)
                .setTitle(t.title)
                .setItems(items, (d, which) -> {
                    if (which == 0) {
                        pickPlaylist(c, t);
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
