package com.nugrohoyr.audionix;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

/** Halaman album, playlist, atau artis. */
public class DetailActivity extends AppCompatActivity {
    public static void start(Context c, String kind, String id, String title) {
        Intent i = new Intent(c, DetailActivity.class);
        i.putExtra("kind", kind);
        i.putExtra("id", id);
        i.putExtra("title", title);
        c.startActivity(i);
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Design.window(this);
        setContentView(R.layout.activity_detail);

        String kind = getIntent().getStringExtra("kind");
        String id = getIntent().getStringExtra("id");
        String title = getIntent().getStringExtra("title");

        final TextView titleView = findViewById(R.id.title);
        final TextView subtitle = findViewById(R.id.subtitle);
        final ImageView art = findViewById(R.id.art);
        final ProgressBar progress = findViewById(R.id.progress);
        final TextView empty = findViewById(R.id.empty);
        final LinearLayout playAllBox = findViewById(R.id.playAllBox);
        RecyclerView list = findViewById(R.id.list);

        titleView.setText(title == null ? "" : title);
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        final RowAdapter adapter = new RowAdapter((all, pos) -> HomeFragment.openItem(this, all, pos, true));
        list.setLayoutManager(new LinearLayoutManager(this));
        list.setAdapter(adapter);

        String apiKind = kind == null ? "" : kind.toLowerCase();
        Api.detail(apiKind, id, (detail, e) -> {
            progress.setVisibility(View.GONE);
            if (e != null || detail == null) {
                empty.setText("Gagal memuat: " + (e == null ? "data kosong" : e.getMessage()));
                empty.setVisibility(View.VISIBLE);
                return;
            }
            if (!detail.title.isEmpty()) titleView.setText(detail.title);
            subtitle.setText(detail.subtitle);
            Img.load(art, detail.thumbnail, "artist".equals(apiKind));

            final List<Models.Item> items = new ArrayList<>();
            for (Models.Track t : detail.tracks) items.add(Models.Item.ofTrack(t));
            adapter.set(items);

            if (items.isEmpty()) {
                empty.setText("Belum ada lagu.");
                empty.setVisibility(View.VISIBLE);
                return;
            }
            TextView playAll = Design.chipView(this, "Putar semua", true);
            playAll.setOnClickListener(v -> PlayerHub.get(this).playQueue(detail.tracks, 0, false, true));
            playAllBox.addView(playAll);
            TextView toPlaylist = Design.chipView(this, "Ke playlist", false);
            toPlaylist.setOnClickListener(v -> Dialogs.pickPlaylist(this, detail.tracks));
            playAllBox.addView(toPlaylist);
        });
    }
}
