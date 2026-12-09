package com.nugrohoyr.audionix;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

/**
 * Satu-satunya pintu membuat poster: kumpulkan lagu (pencarian, Disukai, Riwayat, playlist, atau
 * yang sedang diputar), centang 1 sampai 6, lalu buat.
 */
public class PosterSetupActivity extends AppCompatActivity {
    private RecyclerView list;
    private TextView empty, counter;
    private final Adapter adapter = new Adapter();

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Design.window(this);
        setContentView(R.layout.activity_poster_setup);
        list = findViewById(R.id.list);
        empty = findViewById(R.id.empty);
        counter = findViewById(R.id.counter);
        list.setLayoutManager(new LinearLayoutManager(this));
        list.setAdapter(adapter);
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        LinearLayout sources = findViewById(R.id.sources);
        addSource(sources, "Cari", this::pickFromSearch);
        addSource(sources, "Disukai", () -> pickFrom("Pilih dari Disukai", Prefs.liked()));
        addSource(sources, "Riwayat", () -> pickFrom("Pilih dari Riwayat", Prefs.history()));
        addSource(sources, "Playlist", this::pickFromPlaylist);
        addSource(sources, "Sedang diputar", () -> {
            Models.Track cur = PlayerHub.get(this).currentTrack();
            if (cur == null) {
                Toast.makeText(this, "Belum ada lagu yang diputar", Toast.LENGTH_SHORT).show();
            } else {
                Dialogs.addToPoster(this, cur);
                reload();
            }
        });

        TextView create = Design.chipView(this, "Buat poster", true);
        create.setOnClickListener(v -> {
            int n = PosterStore.checkedCount();
            if (n < 1) {
                Toast.makeText(this, "Centang minimal 1 lagu", Toast.LENGTH_SHORT).show();
            } else {
                startActivity(new Intent(this, PosterActivity.class));
            }
        });
        ((LinearLayout) findViewById(R.id.createBox)).addView(create);
    }

    @Override
    protected void onResume() {
        super.onResume();
        reload();
    }

    private void addSource(LinearLayout row, String label, Runnable action) {
        TextView chip = Design.chipView(this, label, false);
        chip.setOnClickListener(v -> action.run());
        row.addView(chip);
    }

    private void reload() {
        adapter.set(PosterStore.list());
        empty.setVisibility(adapter.getItemCount() == 0 ? View.VISIBLE : View.GONE);
        updateCounter();
    }

    private void updateCounter() {
        int n = PosterStore.checkedCount();
        counter.setText(n + "/" + PosterStore.MAX + " dipilih");
    }

    private void addPicked(List<Models.Track> picked) {
        int n = PosterStore.addAll(picked);
        Toast.makeText(this, n + " lagu masuk list poster", Toast.LENGTH_SHORT).show();
        reload();
    }

    private void pickFrom(String title, List<Models.Track> tracks) {
        Dialogs.multiPick(this, title, tracks, this::addPicked);
    }

    private void pickFromPlaylist() {
        final List<Models.Playlist> all = PlaylistStore.all();
        if (all.isEmpty()) {
            Toast.makeText(this, "Belum ada playlist", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] names = new String[all.size()];
        for (int i = 0; i < names.length; i++) names[i] = all.get(i).name;
        new AlertDialog.Builder(this)
                .setTitle("Pilih playlist")
                .setItems(names, (d, which) -> pickFrom("Pilih dari " + all.get(which).name, all.get(which).tracks))
                .show();
    }

    private void pickFromSearch() {
        final EditText et = new EditText(this);
        et.setHint("Judul lagu atau artis");
        et.setSingleLine(true);
        LinearLayout box = new LinearLayout(this);
        int pad = Design.dp(this, 22);
        box.setPadding(pad, Design.dp(this, 8), pad, 0);
        box.addView(et, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        new AlertDialog.Builder(this)
                .setTitle("Cari lagu")
                .setView(box)
                .setPositiveButton("Cari", (d, w) -> {
                    String q = et.getText().toString().trim();
                    if (q.isEmpty()) return;
                    Toast.makeText(this, "Mencari…", Toast.LENGTH_SHORT).show();
                    Api.search(q, "songs", (items, e) -> {
                        if (e != null || items == null || items.isEmpty()) {
                            Toast.makeText(this, "Tidak ada hasil", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        List<Models.Track> tracks = new java.util.ArrayList<>();
                        for (Models.Item it : items) if (it.track != null) tracks.add(it.track);
                        pickFrom("Hasil untuk \"" + q + "\"", tracks);
                    });
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    private final class Adapter extends RecyclerView.Adapter<Adapter.VH> {
        private List<PosterStore.Entry> items = new java.util.ArrayList<>();

        void set(List<PosterStore.Entry> l) {
            items = l;
            notifyDataSetChanged();
        }

        final class VH extends RecyclerView.ViewHolder {
            final CheckBox check;
            final ImageView img, remove;
            final TextView title, subtitle;

            VH(View v) {
                super(v);
                check = v.findViewById(R.id.check);
                img = v.findViewById(R.id.img);
                remove = v.findViewById(R.id.remove);
                title = v.findViewById(R.id.title);
                subtitle = v.findViewById(R.id.subtitle);
            }
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_poster_pick, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int position) {
            final PosterStore.Entry e = items.get(position);
            Design.card(h.itemView, false);
            h.title.setText(e.track.title);
            h.subtitle.setText(e.track.artist);
            Img.loadRounded(h.img, e.track.thumbnail, 8);
            h.check.setOnCheckedChangeListener(null);
            h.check.setChecked(e.checked);
            h.check.setOnCheckedChangeListener((b, checked) -> {
                if (!PosterStore.setChecked(e.track.videoId, checked)) {
                    Toast.makeText(PosterSetupActivity.this, "Maksimal " + PosterStore.MAX + " lagu",
                            Toast.LENGTH_SHORT).show();
                    b.setChecked(false);
                    return;
                }
                e.checked = checked;
                updateCounter();
            });
            h.itemView.setOnClickListener(v -> h.check.toggle());
            h.remove.setOnClickListener(v -> {
                PosterStore.remove(e.track.videoId);
                reload();
            });
        }

        @Override
        public int getItemCount() {
            return items.size();
        }
    }
}
