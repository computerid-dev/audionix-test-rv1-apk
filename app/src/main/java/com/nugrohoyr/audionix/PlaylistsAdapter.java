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

/** Daftar playlist (tab Koleksi > Playlist). */
public class PlaylistsAdapter extends RecyclerView.Adapter<PlaylistsAdapter.VH> {
    public interface Actions {
        void onOpen(Models.Playlist p);

        void onLongClick(Models.Playlist p);
    }

    private final List<Models.Playlist> items = new ArrayList<>();
    private final Actions actions;

    public PlaylistsAdapter(Actions actions) {
        this.actions = actions;
    }

    public void set(List<Models.Playlist> list) {
        items.clear();
        items.addAll(list);
        notifyDataSetChanged();
    }

    static final class VH extends RecyclerView.ViewHolder {
        final ImageView icon, mark;
        final TextView name, meta;

        VH(View v) {
            super(v);
            icon = v.findViewById(R.id.icon);
            mark = v.findViewById(R.id.offlineMark);
            name = v.findViewById(R.id.name);
            meta = v.findViewById(R.id.meta);
        }
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new VH(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_playlist, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        final Models.Playlist p = items.get(position);
        Design.card(h.itemView, false);
        Design.tonalCircle(h.icon);
        h.icon.setColorFilter(Design.tokens(h.itemView.getContext()).primary);

        int total = p.tracks.size();
        int off = Downloads.downloadedCount(p.tracks);
        StringBuilder sb = new StringBuilder();
        if (!p.tag.isEmpty()) sb.append(p.tag).append("  ·  ");
        sb.append(total).append(" lagu");
        if (off > 0) sb.append("  ·  ").append(off).append(" offline");
        h.name.setText(p.name);
        h.meta.setText(sb.toString());

        boolean allOffline = total > 0 && off == total;
        h.mark.setVisibility(allOffline ? View.VISIBLE : View.GONE);
        h.mark.setColorFilter(Design.tokens(h.itemView.getContext()).primary);

        h.itemView.setOnClickListener(v -> actions.onOpen(p));
        h.itemView.setOnLongClickListener(v -> {
            actions.onLongClick(p);
            return true;
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }
}
