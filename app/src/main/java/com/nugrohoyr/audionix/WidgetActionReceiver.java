package com.nugrohoyr.audionix;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

/** Menjalankan tombol widget (prev, play/pause, next) lewat pemutar yang sama dengan app. */
public class WidgetActionReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(final Context context, Intent intent) {
        final String action = intent.getAction();
        if (action == null) return;
        final PendingResult pending = goAsync();
        final PlayerHub hub = PlayerHub.get(context);
        if (MusicWidget.ACTION_PLAY_PLAYLIST.equals(action)) {
            playPlaylist(context, hub, intent);
            new Handler(Looper.getMainLooper()).postDelayed(pending::finish, 2500);
            return;
        }
        hub.runWhenReady(() -> {
            if (!hub.hasTrack()) {
                Toast.makeText(context, "Belum ada lagu. Buka Audionix dan pilih lagu dulu.", Toast.LENGTH_SHORT).show();
            } else if (MusicWidget.ACTION_PLAY.equals(action)) {
                hub.togglePlay();
            } else if (MusicWidget.ACTION_LIKE.equals(action)) {
                Models.Track cur = hub.currentTrack();
                if (cur != null) {
                    Prefs.toggleLike(cur);
                    MusicWidget.pushAll(context);
                }
            } else if (MusicWidget.ACTION_NEXT.equals(action)) {
                hub.next();
            } else if (MusicWidget.ACTION_PREV.equals(action)) {
                hub.previous();
            }
        });
        new Handler(Looper.getMainLooper()).postDelayed(pending::finish, 2500);
    }

    private static void playPlaylist(final Context context, final PlayerHub hub, Intent intent) {
        String id = intent.getStringExtra("playlistId");
        String name = intent.getStringExtra("playlistName");
        if (id == null) return;
        java.util.List<Models.Track> tracks;
        boolean offline = false;
        if (PlaylistWidgetService.ID_LIKED.equals(id)) {
            tracks = Prefs.liked();
        } else if (PlaylistWidgetService.ID_OFFLINE.equals(id)) {
            tracks = Downloads.downloadedTracks();
            offline = true;
        } else {
            Models.Playlist p = PlaylistStore.get(id);
            tracks = p == null ? new java.util.ArrayList<Models.Track>() : p.tracks;
        }
        if (tracks.isEmpty()) {
            Toast.makeText(context, "Playlist kosong", Toast.LENGTH_SHORT).show();
            return;
        }
        Toast.makeText(context, "Memutar " + (name == null ? "playlist" : name), Toast.LENGTH_SHORT).show();
        final java.util.List<Models.Track> queue = new java.util.ArrayList<>(tracks);
        final boolean off = offline;
        hub.runWhenReady(() -> hub.playQueue(queue, 0, off, true));
    }
}
