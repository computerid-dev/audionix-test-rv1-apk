package com.nugrohoyr.audionix;

import android.content.ComponentName;
import android.content.Context;
import android.net.Uri;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.session.MediaController;
import androidx.media3.session.SessionToken;

import com.google.common.util.concurrent.ListenableFuture;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

/** Jembatan antara UI dan PlaybackService (lewat MediaController). */
public final class PlayerHub {
    public interface Listener {
        void onPlayerChanged();
    }

    private static PlayerHub instance;

    public static synchronized PlayerHub get(Context c) {
        if (instance == null) instance = new PlayerHub(c.getApplicationContext());
        return instance;
    }

    private final Context app;
    private MediaController controller;
    private final List<Runnable> pending = new ArrayList<>();
    private final List<Listener> listeners = new CopyOnWriteArrayList<>();
    private boolean fetchingRadio = false;

    private PlayerHub(Context app) {
        this.app = app;
        connect();
    }

    private void connect() {
        SessionToken token = new SessionToken(app, new ComponentName(app, PlaybackService.class));
        final ListenableFuture<MediaController> future =
                new MediaController.Builder(app, token).buildAsync();
        future.addListener(() -> {
            try {
                controller = future.get();
                controller.addListener(playerListener);
                for (Runnable r : pending) r.run();
                pending.clear();
                notifyChanged();
            } catch (Exception e) {
                Toast.makeText(app, "Pemutar gagal tersambung: " + e.getMessage(), Toast.LENGTH_LONG).show();
            }
        }, ContextCompat.getMainExecutor(app));
    }

    private final Player.Listener playerListener = new Player.Listener() {
        @Override
        public void onIsPlayingChanged(boolean isPlaying) {
            notifyChanged();
        }

        @Override
        public void onPlaybackStateChanged(int state) {
            notifyChanged();
        }

        @Override
        public void onMediaItemTransition(MediaItem item, int reason) {
            Models.Track t = currentTrack();
            if (t != null) Prefs.addHistory(t);
            maybeFetchRadio();
            notifyChanged();
        }

        @Override
        public void onPlayerError(@NonNull PlaybackException error) {
            Toast.makeText(app, "Gagal memutar lagu ini, lanjut ke berikutnya", Toast.LENGTH_SHORT).show();
            if (controller != null) {
                if (controller.hasNextMediaItem()) controller.seekToNextMediaItem();
                controller.prepare();
                controller.play();
            }
        }
    };

    private void whenReady(Runnable r) {
        if (controller != null) r.run();
        else pending.add(r);
    }

    public void addListener(Listener l) {
        listeners.add(l);
    }

    public void removeListener(Listener l) {
        listeners.remove(l);
    }

    private void notifyChanged() {
        for (Listener l : listeners) l.onPlayerChanged();
    }

    private static MediaItem toItem(Models.Track t) {
        MediaMetadata.Builder md = new MediaMetadata.Builder()
                .setTitle(t.title)
                .setArtist(t.artist);
        if (!t.thumbnail.isEmpty()) md.setArtworkUri(Uri.parse(t.thumbnail));
        return new MediaItem.Builder()
                .setMediaId(t.videoId)
                .setUri(PlaybackService.STREAM_HOST + t.videoId)
                .setMediaMetadata(md.build())
                .build();
    }

    public void playQueue(List<Models.Track> tracks, int index) {
        if (tracks == null || tracks.isEmpty()) return;
        final int start = Math.max(0, Math.min(index, tracks.size() - 1));
        final List<MediaItem> items = new ArrayList<>();
        for (Models.Track t : tracks) items.add(toItem(t));
        whenReady(() -> {
            controller.setMediaItems(items, start, 0);
            controller.prepare();
            controller.play();
        });
    }

    private void maybeFetchRadio() {
        if (controller == null || fetchingRadio || !Prefs.autoRadio()) return;
        int count = controller.getMediaItemCount();
        if (count == 0 || controller.getCurrentMediaItemIndex() < count - 2) return;
        MediaItem last = controller.getMediaItemAt(count - 1);
        fetchingRadio = true;
        Api.upNext(last.mediaId, (tracks, e) -> {
            fetchingRadio = false;
            if (controller == null || tracks == null || tracks.isEmpty()) return;
            Set<String> have = new HashSet<>();
            for (int i = 0; i < controller.getMediaItemCount(); i++) {
                have.add(controller.getMediaItemAt(i).mediaId);
            }
            List<MediaItem> add = new ArrayList<>();
            for (Models.Track t : tracks) {
                if (have.add(t.videoId)) add.add(toItem(t));
            }
            if (!add.isEmpty()) controller.addMediaItems(add);
        });
    }

    public boolean hasTrack() {
        return controller != null && controller.getMediaItemCount() > 0
                && controller.getCurrentMediaItem() != null;
    }

    public Models.Track currentTrack() {
        if (controller == null) return null;
        MediaItem item = controller.getCurrentMediaItem();
        if (item == null) return null;
        MediaMetadata md = item.mediaMetadata;
        return new Models.Track(item.mediaId,
                md.title == null ? "" : md.title.toString(),
                md.artist == null ? "" : md.artist.toString(),
                md.artworkUri == null ? "" : md.artworkUri.toString(),
                0);
    }

    public boolean isPlaying() {
        return controller != null && (controller.isPlaying()
                || (controller.getPlayWhenReady() && controller.getPlaybackState() == Player.STATE_BUFFERING));
    }

    public void togglePlay() {
        if (controller == null) return;
        if (controller.getPlayWhenReady() && controller.getPlaybackState() != Player.STATE_ENDED) {
            controller.pause();
        } else {
            if (controller.getPlaybackState() == Player.STATE_IDLE) controller.prepare();
            controller.play();
        }
    }

    public void next() {
        if (controller != null && controller.hasNextMediaItem()) controller.seekToNextMediaItem();
    }

    public void previous() {
        if (controller == null) return;
        if (controller.getCurrentPosition() > 4000 || !controller.hasPreviousMediaItem()) {
            controller.seekTo(0);
        } else {
            controller.seekToPreviousMediaItem();
        }
    }

    public void seekTo(long ms) {
        if (controller != null) controller.seekTo(Math.max(0, ms));
    }

    public long position() {
        return controller == null ? 0 : Math.max(0, controller.getCurrentPosition());
    }

    public long duration() {
        if (controller == null) return 0;
        long d = controller.getDuration();
        return d < 0 ? 0 : d;
    }

    public boolean repeatAll() {
        return controller != null && controller.getRepeatMode() == Player.REPEAT_MODE_ALL;
    }

    public void toggleRepeat() {
        if (controller == null) return;
        controller.setRepeatMode(repeatAll() ? Player.REPEAT_MODE_OFF : Player.REPEAT_MODE_ALL);
        notifyChanged();
    }

    public boolean shuffle() {
        return controller != null && controller.getShuffleModeEnabled();
    }

    public void toggleShuffle() {
        if (controller == null) return;
        controller.setShuffleModeEnabled(!shuffle());
        notifyChanged();
    }
}
