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

/** Daftar vertikal: lagu, album, playlist, atau artis. */
public class RowAdapter extends RecyclerView.Adapter<RowAdapter.VH> {
    public interface OnItemClick {
        void onClick(List<Models.Item> all, int position);
    }

    private final List<Models.Item> items = new ArrayList<>();
    private final OnItemClick onClick;

    public RowAdapter(OnItemClick onClick) {
        this.onClick = onClick;
    }

    public void set(List<Models.Item> list) {
        items.clear();
        items.addAll(list);
        notifyDataSetChanged();
    }

    static final class VH extends RecyclerView.ViewHolder {
        final ImageView img, like;
        final TextView title, subtitle;

        VH(View v) {
            super(v);
            img = v.findViewById(R.id.img);
            like = v.findViewById(R.id.like);
            title = v.findViewById(R.id.title);
            subtitle = v.findViewById(R.id.subtitle);
        }
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new VH(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_row, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        final Models.Item it = items.get(position);
        Design.card(h.itemView, false);
        h.title.setText(it.title);
        boolean off = it.track != null && Downloads.isDownloaded(it.track.videoId);
        h.subtitle.setText((off ? "↓ " : "") + it.subtitle);
        Img.load(h.img, it.thumbnail, "ARTIST".equals(it.kind));

        if (it.track != null) {
            h.like.setVisibility(View.VISIBLE);
            h.like.setImageResource(Prefs.isLiked(it.track.videoId)
                    ? R.drawable.ic_heart : R.drawable.ic_heart_outline);
            h.like.setOnClickListener(v -> {
                boolean now = Prefs.toggleLike(it.track);
                h.like.setImageResource(now ? R.drawable.ic_heart : R.drawable.ic_heart_outline);
            });
        } else {
            h.like.setVisibility(View.GONE);
            h.like.setOnClickListener(null);
        }

        h.itemView.setOnClickListener(v -> {
            int pos = h.getBindingAdapterPosition();
            if (pos != RecyclerView.NO_POSITION) onClick.onClick(items, pos);
        });
        h.itemView.setOnLongClickListener(v -> {
            if (it.track == null) return false;
            Dialogs.trackMenu(v.getContext(), it.track);
            return true;
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }
}
