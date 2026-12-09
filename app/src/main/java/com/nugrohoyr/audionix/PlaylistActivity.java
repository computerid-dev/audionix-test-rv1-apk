package com.nugrohoyr.audionix;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

/** Isi satu playlist: putar, putar offline, unduh semua, urutkan, hapus lagu. */
public class PlaylistActivity extends AppCompatActivity implements Downloads.Listener {
    public static void start(Context c, String playlistId) {
        Intent i = new Intent(c, PlaylistActivity.class);
        i.putExtra("id", playlistId);
        c.startActivity(i);
    }

    private Models.Playlist playlist;
    private TextView title, tag, meta, empty;
    private LinearLayout actions;
    private RecyclerView list;
    private PlaylistTrackAdapter adapter;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Design.window(this);
        setContentView(R.layout.activity_playlist);

        title = findViewById(R.id.title);
        tag = findViewById(R.id.tag);
        meta = findViewById(R.id.meta);
        empty = findViewById(R.id.empty);
        actions = findViewById(R.id.actions);
        list = findViewById(R.id.list);
        list.setLayoutManager(new LinearLayoutManager(this));

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnEdit).setOnClickListener(v -> {
            if (playlist != null) Dialogs.editPlaylist(this, playlist, this::render);
        });
        findViewById(R.id.btnDelete).setOnClickListener(v -> {
            if (playlist == null) return;
            new AlertDialog.Builder(this)
                    .setTitle("Hapus playlist?")
                    .setMessage("\"" + playlist.name + "\" akan dihapus. Lagu yang sudah diunduh tetap tersimpan.")
                    .setPositiveButton("Hapus", (d, w) -> {
                        PlaylistStore.delete(playlist.id);
                        finish();
                    })
                    .setNegativeButton("Batal", null)
                    .show();
        });
    }

    @Override
    protected void onStart() {
        super.onStart();
        Downloads.addListener(this);
        load();
    }

    @Override
    protected void onStop() {
        Downloads.removeListener(this);
        super.onStop();
    }

    @Override
    public void onDownloadsChanged() {
        if (adapter != null) adapter.notifyDataSetChanged();
        renderMeta();
        renderActions();
    }

    private void load() {
        playlist = PlaylistStore.get(getIntent().getStringExtra("id"));
        if (playlist == null) {
            finish();
            return;
        }
        adapter = new PlaylistTrackAdapter(playlist.tracks, new PlaylistTrackAdapter.Actions() {
            @Override
            public void onPlay(int index) {
                PlayerHub.get(PlaylistActivity.this).playQueue(new ArrayList<>(playlist.tracks), index, false, true);
            }

            @Override
            public void onChanged() {
                PlaylistStore.save(playlist);
                renderMeta();
                renderActions();
                empty.setVisibility(playlist.tracks.isEmpty() ? View.VISIBLE : View.GONE);
            }

            @Override
            public void onDownload(Models.Track t) {
                if (Downloads.isDownloaded(t.videoId)) {
                    new AlertDialog.Builder(PlaylistActivity.this)
                            .setTitle("Hapus unduhan?")
                            .setMessage(t.title)
                            .setPositiveButton("Hapus", (d, w) -> Downloads.remove(t.videoId))
                            .setNegativeButton("Batal", null)
                            .show();
                } else if (Downloads.progress(t.videoId) == -2) {
                    Downloads.enqueue(PlaylistActivity.this, t);
                    Toast.makeText(PlaylistActivity.this, "Mulai mengunduh…", Toast.LENGTH_SHORT).show();
                }
            }
        });
        list.setAdapter(adapter);

        ItemTouchHelper helper = new ItemTouchHelper(
                new ItemTouchHelper.SimpleCallback(ItemTouchHelper.UP | ItemTouchHelper.DOWN, ItemTouchHelper.LEFT) {
                    @Override
                    public boolean isLongPressDragEnabled() {
                        return false; // seret lewat ikon garis
                    }

                    @Override
                    public boolean onMove(@NonNull RecyclerView rv, @NonNull RecyclerView.ViewHolder vh,
                                          @NonNull RecyclerView.ViewHolder target) {
                        adapter.move(vh.getBindingAdapterPosition(), target.getBindingAdapterPosition());
                        return true;
                    }

                    @Override
                    public void onSwiped(@NonNull RecyclerView.ViewHolder vh, int direction) {
                        adapter.remove(vh.getBindingAdapterPosition());
                    }

                    @Override
                    public void clearView(@NonNull RecyclerView rv, @NonNull RecyclerView.ViewHolder vh) {
                        super.clearView(rv, vh);
                        adapter.persist(); // simpan urutan baru setelah dilepas
                    }
                });
        helper.attachToRecyclerView(list);
        adapter.setTouchHelper(helper);
        render();
    }

    private void render() {
        title.setText(playlist.name);
        tag.setText(playlist.tag);
        tag.setVisibility(playlist.tag.isEmpty() ? View.GONE : View.VISIBLE);
        renderMeta();
        renderActions();
        empty.setVisibility(playlist.tracks.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void renderMeta() {
        if (playlist == null) return;
        int total = playlist.tracks.size();
        int off = Downloads.downloadedCount(playlist.tracks);
        meta.setText(total + " lagu" + (off > 0 ? "  ·  " + off + " offline" : ""));
    }

    private void renderActions() {
        if (playlist == null) return;
        actions.removeAllViews();
        final List<Models.Track> all = playlist.tracks;
        if (all.isEmpty()) return;
        int off = Downloads.downloadedCount(all);

        TextView play = Design.chipView(this, "Putar semua", true);
        play.setOnClickListener(v -> PlayerHub.get(this).playQueue(new ArrayList<>(all), 0, false, true));
        actions.addView(play);

        if (off > 0) {
            TextView offline = Design.chipView(this, "Putar offline", false);
            offline.setOnClickListener(v -> {
                List<Models.Track> local = new ArrayList<>();
                for (Models.Track t : all) if (Downloads.isDownloaded(t.videoId)) local.add(t);
                PlayerHub.get(this).playQueue(local, 0, true, true);
            });
            actions.addView(offline);
        }

        if (off < all.size()) {
            TextView dl = Design.chipView(this, "Unduh semua", false);
            dl.setOnClickListener(v -> {
                Downloads.enqueue(this, all);
                Toast.makeText(this, "Mulai mengunduh…", Toast.LENGTH_SHORT).show();
            });
            actions.addView(dl);
        }
    }
}
