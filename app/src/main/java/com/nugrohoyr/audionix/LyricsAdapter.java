package com.nugrohoyr.audionix;

import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

/** Lirik sinkron: baris aktif disorot dengan warna utama. */
public class LyricsAdapter extends RecyclerView.Adapter<LyricsAdapter.VH> {
    private String[] lines = new String[0];
    private int active = -1;
    private float textSp = 20f;
    private boolean onDark = false;
    private float activeScale = 1f;

    /** Baris aktif diperbesar (dan ditebalkan) dibanding baris lain. */
    public void setActiveScale(float scale) {
        activeScale = scale;
        notifyDataSetChanged();
    }

    /** Untuk latar gelap tetap (layar kunci): teks putih, tidak mengikuti tema. */
    public void setOnDark(boolean v) {
        onDark = v;
    }

    public void setTextSizeSp(float sp) {
        textSp = sp;
        notifyDataSetChanged();
    }

    public void set(String[] newLines) {
        lines = newLines == null ? new String[0] : newLines;
        active = -1;
        notifyDataSetChanged();
    }

    public int getActive() {
        return active;
    }

    public void setActive(int index) {
        if (index == active) return;
        int old = active;
        active = index;
        if (old >= 0 && old < lines.length) notifyItemChanged(old);
        if (index >= 0 && index < lines.length) notifyItemChanged(index);
    }

    static final class VH extends RecyclerView.ViewHolder {
        final TextView line;

        VH(TextView v) {
            super(v);
            line = v;
        }
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new VH((TextView) LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_lyric, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        h.line.setText(lines[position]);
        h.line.setTextSize(position == active ? textSp * activeScale : textSp);
        if (activeScale != 1f) {
            h.line.setTypeface(null, position == active ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
        }
        boolean on = position == active;
        int primary = Design.tokens(h.line.getContext()).primary;
        if (onDark) {
            h.line.setTextColor(on ? android.graphics.Color.WHITE : 0x8CFFFFFF);
            h.line.setAlpha(1f);
        } else {
            h.line.setTextColor(on ? primary : h.line.getResources().getColor(R.color.ax_text2, null));
            h.line.setAlpha(on ? 1f : 0.75f);
        }
    }

    @Override
    public int getItemCount() {
        return lines.length;
    }
}
