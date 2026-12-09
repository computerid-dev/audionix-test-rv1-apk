package com.nugrohoyr.audionix;

import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;
import android.widget.RemoteViewsService;

import java.util.ArrayList;
import java.util.List;

/** Sumber data daftar playlist untuk widget: Disukai, Unduhan (offline), lalu semua playlist buatan. */
public class PlaylistWidgetService extends RemoteViewsService {
    public static final String ID_LIKED = "__liked";
    public static final String ID_OFFLINE = "__offline";

    @Override
    public RemoteViewsFactory onGetViewFactory(Intent intent) {
        return new Factory(getApplicationContext());
    }

    private static final class Entry {
        final String id, name, meta;

        Entry(String id, String name, String meta) {
            this.id = id;
            this.name = name;
            this.meta = meta;
        }
    }

    private static final class Factory implements RemoteViewsFactory {
        private final Context ctx;
        private final List<Entry> items = new ArrayList<>();

        Factory(Context ctx) {
            this.ctx = ctx;
        }

        @Override
        public void onCreate() {
            onDataSetChanged();
        }

        @Override
        public void onDataSetChanged() {
            items.clear();
            int liked = Prefs.liked().size();
            if (liked > 0) items.add(new Entry(ID_LIKED, "Disukai", liked + " lagu"));
            int off = Downloads.downloadedTracks().size();
            if (off > 0) items.add(new Entry(ID_OFFLINE, "Unduhan (offline)", off + " lagu, tanpa internet"));
            for (Models.Playlist p : PlaylistStore.all()) {
                String meta = (p.tag.isEmpty() ? "" : p.tag + "  ·  ") + p.tracks.size() + " lagu";
                items.add(new Entry(p.id, p.name, meta));
            }
        }

        @Override
        public void onDestroy() {
            items.clear();
        }

        @Override
        public int getCount() {
            return items.size();
        }

        @Override
        public RemoteViews getViewAt(int position) {
            Entry e = items.get(position);
            RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_playlist_item);
            rv.setTextViewText(R.id.wItemName, e.name);
            rv.setTextViewText(R.id.wItemMeta, e.meta);
            Intent fill = new Intent();
            fill.putExtra("playlistId", e.id);
            fill.putExtra("playlistName", e.name);
            rv.setOnClickFillInIntent(R.id.wItemRoot, fill);
            return rv;
        }

        @Override
        public RemoteViews getLoadingView() {
            return null;
        }

        @Override
        public int getViewTypeCount() {
            return 1;
        }

        @Override
        public long getItemId(int position) {
            return items.get(position).id.hashCode();
        }

        @Override
        public boolean hasStableIds() {
            return true;
        }
    }
}
