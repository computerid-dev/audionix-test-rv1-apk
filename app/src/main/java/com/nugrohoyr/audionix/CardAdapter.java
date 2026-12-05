package com.nugrohoyr.audionix;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

/** Kartu horizontal untuk rak di Beranda. */
public class CardAdapter extends RecyclerView.Adapter<CardAdapter.VH> {
    public interface OnItemClick {
        void onClick(List<Models.Item> all, int position);
    }

    private final List<Models.Item> items;
    private final OnItemClick onClick;

    public CardAdapter(List<Models.Item> items, OnItemClick onClick) {
        this.items = items;
        this.onClick = onClick;
    }

    static final class VH extends RecyclerView.ViewHolder {
        final ImageView img;
        final TextView title, subtitle;

        VH(View v) {
            super(v);
            img = v.findViewById(R.id.img);
            title = v.findViewById(R.id.title);
            subtitle = v.findViewById(R.id.subtitle);
        }
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new VH(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_card, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        Models.Item it = items.get(position);
        h.title.setText(it.title);
        h.subtitle.setText(it.subtitle);
        Img.load(h.img, it.thumbnail, "ARTIST".equals(it.kind));
        h.itemView.setOnClickListener(v -> {
            int pos = h.getBindingAdapterPosition();
            if (pos != RecyclerView.NO_POSITION) onClick.onClick(items, pos);
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }
}
