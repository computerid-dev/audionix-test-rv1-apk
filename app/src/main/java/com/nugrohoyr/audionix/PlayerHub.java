package com.nugrohoyr.audionix;

import android.content.ComponentName;
import android.content.Context;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Timeline;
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
    private int errorStreak = 0;
    private long lastStatsTick = 0;
    private final Runnable statsTick = new Runnable() {
        @Override
        public void run() {
            long now = System.currentTimeMillis();
            if (isPlaying()) StatsStore.addListened(Math.min(now - lastStatsTick, 10_000L));
            lastStatsTick = now;
            handler.postDelayed(this, 5000);
        }
    };

    // Sleep timer
    private final Handler handler = new Handler(Looper.getMainLooper());
    private int sleepMinutes = 0;          // 0 = mati
    private boolean sleepEndOfTrack = false;
    private static final long FADE_MS = 45_000L;
    private static final int FADE_STEPS = 45;
    private long sleepEndAt = 0;
    private int fadeStep = 0;
    private final Runnable fadeRunnable = new Runnable() {
        @Override
        public void run() {
            if (controller == null) return;
            fadeStep++;
            controller.setVolume(Math.max(0f, 1f - fadeStep / (float) FADE_STEPS));
            if (fadeStep < FADE_STEPS) {
                handler.postDelayed(this, FADE_MS / FADE_STEPS);
            } else {
                controller.pause();
                controller.setVolume(1f);
                sleepMinutes = 0;
                sleepEndAt = 0;
                notifyChanged();
            }
        }
    };
    private final Runnable sleepRunnable = () -> {
        if (controller != null) controller.pause();
        sleepMinutes = 0;
        notifyChanged();
    };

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
                lastStatsTick = System.currentTimeMillis();
                handler.postDelayed(statsTick, 5000);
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
            errorStreak = 0;
            if (repeatState == REPEAT_ONCE) {
                // 1x: lagu sudah diputar ulang sekali (atau pengguna pindah lagu): kembali ikut antrean
                setRepeat(REPEAT_OFF);
            }
            if (sleepEndOfTrack && reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                sleepEndOfTrack = false;
                if (controller != null) controller.pause();
            }
            Models.Track t = currentTrack();
            if (t != null) {
                Prefs.addHistory(t);
                StatsStore.recordPlay(t);
            }
            maybeFetchRadio();
            notifyChanged();
        }

        @Override
        public void onTimelineChanged(@NonNull Timeline timeline, int reason) {
            notifyChanged();
        }

        @Override
        public void onPlayerError(@NonNull PlaybackException error) {
            Throwable root = error;
            while (root.getCause() != null && root.getCause() != root) root = root.getCause();
            String msg = root.getMessage() == null ? error.getErrorCodeName() : root.getMessage();
            if (msg.length() > 180) msg = msg.substring(0, 180) + "…";
            errorStreak++;
            if (errorStreak >= 3) {
                Toast.makeText(app, "Gagal memutar: " + msg, Toast.LENGTH_LONG).show();
                errorStreak = 0;
                return;
            }
            Toast.makeText(app, "Gagal memutar: " + msg, Toast.LENGTH_LONG).show();
            if (controller != null) {
                if (controller.hasNextMediaItem()) controller.seekToNextMediaItem();
                controller.prepare();
                controller.play();
            }
        }
    };

    /** Jalankan setelah pemutar tersambung (dipakai widget dan overlay). */
    public void runWhenReady(Runnable r) {
        whenReady(r);
    }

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
        return toItem(t, false);
    }

    /** Lagu yang sudah diunduh diputar dari berkas lokal; bendera "offline" mematikan lirik. */
    private static MediaItem toItem(Models.Track t, boolean offline) {
        return toItem(t, offline, false);
    }

    /**
     * closed = antrean tertutup (dari playlist/koleksi): tidak boleh ada lagu lain yang
     * ditambahkan otomatis oleh radio.
     */
    private static MediaItem toItem(Models.Track t, boolean offline, boolean closed) {
        Bundle extras = new Bundle();
        extras.putBoolean("offline", offline);
        extras.putBoolean("closed", closed);
        MediaMetadata.Builder md = new MediaMetadata.Builder()
                .setTitle(t.title)
                .setArtist(t.artist)
                .setExtras(extras);
        if (!t.thumbnail.isEmpty()) md.setArtworkUri(Uri.parse(t.thumbnail));
        String uri = Downloads.isDownloaded(t.videoId)
                ? Uri.fromFile(Downloads.file(t.videoId)).toString()
                : PlaybackService.STREAM_HOST + t.videoId;
        return new MediaItem.Builder()
                .setMediaId(t.videoId)
                .setUri(uri)
                .setMediaMetadata(md.build())
                .build();
    }

    private static boolean isOfflineItem(MediaItem it) {
        return it != null && it.mediaMetadata.extras != null
                && it.mediaMetadata.extras.getBoolean("offline", false);
    }

    private static boolean isClosedItem(MediaItem it) {
        return it != null && it.mediaMetadata.extras != null
                && it.mediaMetadata.extras.getBoolean("closed", false);
    }

    public boolean currentIsClosed() {
        return controller != null && isClosedItem(controller.getCurrentMediaItem());
    }

    public boolean currentIsOffline() {
        return controller != null && isOfflineItem(controller.getCurrentMediaItem());
    }

    public void playQueue(List<Models.Track> tracks, int index) {
        playQueue(tracks, index, false);
    }

    public void playQueue(List<Models.Track> tracks, int index, boolean offline) {
        playQueue(tracks, index, offline, false);
    }

    public void playQueue(List<Models.Track> tracks, int index, boolean offline, boolean closed) {
        if (tracks == null || tracks.isEmpty()) return;
        final int start = Math.max(0, Math.min(index, tracks.size() - 1));
        final List<MediaItem> items = new ArrayList<>();
        for (Models.Track t : tracks) items.add(toItem(t, offline, closed));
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
        if (isOfflineItem(last) || isClosedItem(last)) return; // offline atau antrean playlist: tanpa radio
        if (repeatState != REPEAT_OFF) return; // sedang mengulang: jangan tambah lagu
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

    // ---- Mode ulangi ----
    public static final int REPEAT_OFF = 0;  // ikuti antrean
    public static final int REPEAT_ALL = 1;  // ulangi playlist/antrean
    public static final int REPEAT_ONCE = 2; // ulangi lagu ini sekali, lalu lanjut
    public static final int REPEAT_ONE = 3;  // ulangi hanya lagu ini terus-menerus
    private int repeatState = REPEAT_OFF;

    public int repeatState() {
        return repeatState;
    }

    public void setRepeat(int state) {
        if (controller == null) return;
        repeatState = state;
        switch (state) {
            case REPEAT_ALL:
                controller.setRepeatMode(Player.REPEAT_MODE_ALL);
                break;
            case REPEAT_ONCE:
            case REPEAT_ONE:
                controller.setRepeatMode(Player.REPEAT_MODE_ONE);
                break;
            default:
                repeatState = REPEAT_OFF;
                controller.setRepeatMode(Player.REPEAT_MODE_OFF);
                break;
        }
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

    // ---- Antrean ----
    public List<Models.Track> queue() {
        List<Models.Track> out = new ArrayList<>();
        if (controller == null) return out;
        for (int i = 0; i < controller.getMediaItemCount(); i++) {
            MediaItem it = controller.getMediaItemAt(i);
            MediaMetadata md = it.mediaMetadata;
            out.add(new Models.Track(it.mediaId,
                    md.title == null ? "" : md.title.toString(),
                    md.artist == null ? "" : md.artist.toString(),
                    md.artworkUri == null ? "" : md.artworkUri.toString(), 0));
        }
        return out;
    }

    public int currentIndex() {
        return controller == null ? -1 : controller.getCurrentMediaItemIndex();
    }

    public void jumpTo(int index) {
        if (controller == null || index < 0 || index >= controller.getMediaItemCount()) return;
        controller.seekTo(index, 0);
        controller.prepare();
        controller.play();
    }

    public void removeAt(int index) {
        if (controller == null || index < 0 || index >= controller.getMediaItemCount()) return;
        controller.removeMediaItem(index);
    }

    public void move(int from, int to) {
        if (controller == null) return;
        int n = controller.getMediaItemCount();
        if (from < 0 || to < 0 || from >= n || to >= n) return;
        controller.moveMediaItem(from, to);
    }

    /** Radio: ganti sisa antrean dengan rekomendasi dari lagu yang sedang diputar. */
    public void startRadio() {
        final Models.Track cur = currentTrack();
        if (controller == null || cur == null) return;
        if (currentIsOffline()) {
            Toast.makeText(app, "Radio butuh internet, tidak tersedia di mode offline", Toast.LENGTH_SHORT).show();
            return;
        }
        if (currentIsClosed()) {
            Toast.makeText(app, "Antrean mengikuti isi playlist. Putar dari pencarian untuk memakai radio.",
                    Toast.LENGTH_LONG).show();
            return;
        }
        Toast.makeText(app, "Memulai radio…", Toast.LENGTH_SHORT).show();
        Api.upNext(cur.videoId, (tracks, e) -> {
            if (controller == null || tracks == null || tracks.isEmpty()) {
                Toast.makeText(app, "Radio tidak tersedia untuk lagu ini", Toast.LENGTH_SHORT).show();
                return;
            }
            int idx = controller.getCurrentMediaItemIndex();
            int count = controller.getMediaItemCount();
            if (idx + 1 < count) controller.removeMediaItems(idx + 1, count);
            List<MediaItem> add = new ArrayList<>();
            for (Models.Track t : tracks) {
                if (!t.videoId.equals(cur.videoId)) add.add(toItem(t));
            }
            controller.addMediaItems(add);
        });
    }

    // ---- Kecepatan, seek, sleep timer ----
    public float speed() {
        return controller == null ? 1f : controller.getPlaybackParameters().speed;
    }

    public void setSpeed(float s) {
        if (controller != null) controller.setPlaybackSpeed(s);
        notifyChanged();
    }

    public void seekBy(long deltaMs) {
        if (controller == null) return;
        long target = controller.getCurrentPosition() + deltaMs;
        long dur = controller.getDuration();
        if (dur > 0) target = Math.min(target, dur);
        controller.seekTo(Math.max(0, target));
    }

    private void cancelSleepTimers() {
        handler.removeCallbacks(sleepRunnable);
        handler.removeCallbacks(fadeRunnable);
        fadeStep = 0;
        sleepEndAt = 0;
        if (controller != null) controller.setVolume(1f);
    }

    /** Sleep timer: volume menurun halus selama 45 detik terakhir, lalu lagu berhenti. */
    public void setSleepMinutes(int minutes) {
        cancelSleepTimers();
        sleepEndOfTrack = false;
        sleepMinutes = minutes;
        if (minutes > 0) {
            long total = minutes * 60_000L;
            sleepEndAt = System.currentTimeMillis() + total;
            handler.postDelayed(fadeRunnable, Math.max(0L, total - FADE_MS));
        }
        notifyChanged();
    }

    public void setSleepEndOfTrack() {
        cancelSleepTimers();
        sleepMinutes = 0;
        sleepEndOfTrack = true;
        notifyChanged();
    }

    public void clearSleep() {
        cancelSleepTimers();
        sleepMinutes = 0;
        sleepEndOfTrack = false;
        notifyChanged();
    }

    /** Sisa waktu sleep timer dalam ms (0 bila tidak aktif). */
    public long sleepRemainingMs() {
        return sleepEndAt > 0 ? Math.max(0L, sleepEndAt - System.currentTimeMillis()) : 0L;
    }

    public void pause() {
        if (controller != null) controller.pause();
    }

    public void play() {
        if (controller == null) return;
        if (controller.getPlaybackState() == Player.STATE_IDLE) controller.prepare();
        controller.play();
    }

    public String sleepLabel() {
        if (sleepEndOfTrack) return "Akhir lagu";
        if (sleepMinutes > 0) return sleepMinutes + "m";
        return "Sleep";
    }

    public boolean sleepActive() {
        return sleepEndOfTrack || sleepMinutes > 0;
    }
}
