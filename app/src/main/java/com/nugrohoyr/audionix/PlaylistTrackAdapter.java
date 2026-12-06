package com.nugrohoyr.audionix;

import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

/** Lagu dalam playlist: bisa diseret untuk mengurutkan, digeser kiri untuk menghapus. */
public class PlaylistTrackAdapter extends RecyclerView.Adapter<PlaylistTrackAdapter.VH> {
    public interface Actions {
        void onPlay(int index);

        void onChanged(); // urutan atau isi berubah, simpan

        void onDownload(Models.Track t);
    }

    private final List<Models.Track> tracks;
    private final Actions actions;
    private ItemTouchHelper touchHelper;

    public PlaylistTrackAdapter(List<Models.Track> tracks, Actions actions) {
        this.tracks = tracks;
        this.actions = actions;
    }

    public void setTouchHelper(ItemTouchHelper helper) {
        this.touchHelper = helper;
    }

    public void move(int from, int to) {
        if (from < 0 || to < 0 || from >= tracks.size() || to >= tracks.size()) return;
        Models.Track t = tracks.remove(from);
        tracks.add(to, t);
        notifyItemMoved(from, to);
    }

    public void remove(int index) {
        if (index < 0 || index >= tracks.size()) return;
        tracks.remove(index);
        notifyItemRemoved(index);
        actions.onChanged();
    }

    public void persist() {
        actions.onChanged();
    }

    static final class VH extends RecyclerView.ViewHolder {
        final ImageView handle, img, dl;
        final TextView title, subtitle, dlText;

        VH(View v) {
            super(v);
            handle = v.findViewById(R.id.handle);
            img = v.findViewById(R.id.img);
            dl = v.findViewById(R.id.dl);
            title = v.findViewById(R.id.title);
            subtitle = v.findViewById(R.id.subtitle);
            dlText = v.findViewById(R.id.dlText);
        }
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new VH(LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_playlist_track, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        final Models.Track t = tracks.get(position);
        Design.card(h.itemView, false);
        h.title.setText(t.title);
        h.subtitle.setText(t.artist);
        Img.loadRounded(h.img, t.thumbnail, 8);

        int p = Downloads.progress(t.videoId);
        Design.Tokens tk = Design.tokens(h.itemView.getContext());
        if (Downloads.isDownloaded(t.videoId)) {
            h.dlText.setVisibility(View.GONE);
            h.dl.setImageResource(R.drawable.ic_check_circle);
            h.dl.setColorFilter(tk.primary);
        } else if (p > -2) {
            h.dlText.setVisibility(View.VISIBLE);
            h.dlText.setText(p < 0 ? "antre" : p + "%");
            h.dl.setImageResource(R.drawable.ic_download);
            h.dl.setColorFilter(tk.primary);
        } else {
            h.dlText.setVisibility(View.GONE);
            h.dl.setImageResource(R.drawable.ic_download);
            h.dl.clearColorFilter();
        }
        h.dl.setOnClickListener(v -> actions.onDownload(t));

        h.itemView.setOnClickListener(v -> {
            int pos = h.getBindingAdapterPosition();
            if (pos != RecyclerView.NO_POSITION) actions.onPlay(pos);
        });
        h.handle.setOnTouchListener((v, e) -> {
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN && touchHelper != null) {
                touchHelper.startDrag(h);
            }
            return false;
        });
    }

    @Override
    public int getItemCount() {
        return tracks.size();
    }
}
