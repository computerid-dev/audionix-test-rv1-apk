package com.nugrohoyr.audionix;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Antrean putar: ketuk untuk lompat, tombol naik, turun, dan hapus. */
public class QueueAdapter extends RecyclerView.Adapter<QueueAdapter.VH> {
    public interface Actions {
        void onPlay(int index);

        void onRemove(int index);

        void onMove(int from, int to);
    }

    private final Actions actions;
    private final List<Models.Track> shown = new ArrayList<>();
    private final List<Integer> originalIndex = new ArrayList<>();
    private int current = -1;
    private int total = 0;

    public QueueAdapter(Actions actions) {
        this.actions = actions;
    }

    public void set(List<Models.Track> all, int currentIndex, String filter) {
        shown.clear();
        originalIndex.clear();
        total = all.size();
        current = currentIndex;
        String f = filter == null ? "" : filter.trim().toLowerCase(Locale.ROOT);
        for (int i = 0; i < all.size(); i++) {
            Models.Track t = all.get(i);
            if (f.isEmpty() || t.title.toLowerCase(Locale.ROOT).contains(f)
                    || t.artist.toLowerCase(Locale.ROOT).contains(f)) {
                shown.add(t);
                originalIndex.add(i);
            }
        }
        notifyDataSetChanged();
    }

    static final class VH extends RecyclerView.ViewHolder {
        final ImageView img, up, down, remove;
        final TextView title, subtitle;

        VH(View v) {
            super(v);
            img = v.findViewById(R.id.img);
            up = v.findViewById(R.id.up);
            down = v.findViewById(R.id.down);
            remove = v.findViewById(R.id.remove);
            title = v.findViewById(R.id.title);
            subtitle = v.findViewById(R.id.subtitle);
        }
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new VH(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_queue, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        Models.Track t = shown.get(position);
        final int idx = originalIndex.get(position);
        boolean on = idx == current;

        Design.card(h.itemView, on);
        h.title.setText(t.title);
        h.subtitle.setText(t.artist);
        h.title.setTextColor(on ? Design.tokens(h.itemView.getContext()).primary
                : h.itemView.getResources().getColor(R.color.ax_text, null));
        Img.loadRounded(h.img, t.thumbnail, 8);

        h.up.setAlpha(idx > 0 ? 1f : 0.3f);
        h.down.setAlpha(idx < total - 1 ? 1f : 0.3f);
        h.itemView.setOnClickListener(v -> actions.onPlay(idx));
        h.up.setOnClickListener(v -> actions.onMove(idx, idx - 1));
        h.down.setOnClickListener(v -> actions.onMove(idx, idx + 1));
        h.remove.setOnClickListener(v -> actions.onRemove(idx));
    }

    @Override
    public int getItemCount() {
        return shown.size();
    }
}
