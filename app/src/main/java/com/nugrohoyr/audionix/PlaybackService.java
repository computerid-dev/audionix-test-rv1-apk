package com.nugrohoyr.audionix;

import android.app.Notification;
import android.app.PendingIntent;
import android.content.Intent;
import android.os.Bundle;

import androidx.annotation.Nullable;
import androidx.media3.common.AudioAttributes;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.Player;
import androidx.media3.datasource.DataSource;
import androidx.media3.datasource.DefaultDataSource;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.exoplayer.DefaultLoadControl;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.session.CommandButton;
import androidx.media3.session.DefaultMediaNotificationProvider;
import androidx.media3.session.MediaNotification;
import androidx.media3.session.MediaSession;
import androidx.media3.session.MediaSessionService;

import com.google.common.collect.ImmutableList;

/**
 * Pemutar musik sebagai foreground service. Selama service ini hidup dengan notifikasi media,
 * sistem Android menganggap app sedang memutar musik, jadi tetap jalan saat app lain dibuka
 * atau layar terkunci.
 */
public class PlaybackService extends MediaSessionService {
    public static final String STREAM_HOST = "https://audionix.invalid/stream?v=";

    private final android.os.Handler liveHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private Models.Lyrics liveLyrics;
    private String liveLyricsFor = "";
    private String lastLine = "";
    private final Runnable liveTick = new Runnable() {
        @Override
        public void run() {
            if (player == null || !player.isPlaying()) return;
            boolean widgets = MusicWidget.hasInstances(PlaybackService.this);
            boolean chip = LiveStatus.supported() && Prefs.statusChip();
            if (widgets || chip) updateLive(widgets, chip);
            liveHandler.postDelayed(this, 1500);
        }
    };

    private ExoPlayer player;
    private MediaSession session;

    @Override
    public void onCreate() {
        super.onCreate();

        DefaultHttpDataSource.Factory http = new DefaultHttpDataSource.Factory()
                // User-Agent dipasang per permintaan di ChunkedYtDataSource (harus cocok dengan klien pembuat URL)
                .setDefaultRequestProperties(java.util.Collections.singletonMap("User-Agent", AxDownloader.USER_AGENT))
                .setAllowCrossProtocolRedirects(true)
                .setConnectTimeoutMs(15000)
                .setReadTimeoutMs(20000);

        // Baca per potongan agar tidak diperlambat server (lihat ChunkedYtDataSource)
        DefaultDataSource.Factory defaultSource = new DefaultDataSource.Factory(this, http); // http + file offline
        DataSource.Factory chunked = () -> new ChunkedYtDataSource(defaultSource.createDataSource());

        // Buffer lebih besar: jeda jaringan sesaat tidak langsung membuat musik berhenti
        DefaultLoadControl loadControl = new DefaultLoadControl.Builder()
                .setBufferDurationsMs(30_000, 120_000, 2_000, 5_000)
                .setPrioritizeTimeOverSizeThresholds(true)
                .build();

        player = new ExoPlayer.Builder(this)
                .setMediaSourceFactory(new DefaultMediaSourceFactory(chunked))
                .setLoadControl(loadControl)
                .setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(C.USAGE_MEDIA)
                        .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                        .build(), true)
                .setHandleAudioBecomingNoisy(true)
                .setWakeMode(C.WAKE_MODE_NETWORK)
                .build();

        // Notifikasi pemutar: saluran sendiri + ikon kecil Audionix. Dibungkus supaya:
        //  - saat lagu berjalan, notifikasi sedang-berlangsung dan tidak bisa dihapus (juga lewat "hapus semua")
        //  - menghapus notifikasi (saat dijeda) TIDAK menghentikan lagu (tanpa delete intent "stop")
        // Penyebab utama chip status tidak muncul di One UI: notifikasi pemutar tidak punya tujuan ketuk
        // (NYR Musik punya contentIntent yang membuka app). Dipasang di sesi dan di notifikasinya.
        final PendingIntent openApp = PendingIntent.getActivity(this, 0,
                new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        final DefaultMediaNotificationProvider base = new DefaultMediaNotificationProvider.Builder(this)
                .setChannelId("audionix_playback")
                .setChannelName(R.string.playback_channel)
                .setNotificationId(1001)
                .build();
        base.setSmallIcon(R.drawable.ic_music);
        setMediaNotificationProvider(new MediaNotification.Provider() {
            @Override
            public MediaNotification createNotification(MediaSession mediaSession,
                                                        ImmutableList<CommandButton> customLayout,
                                                        MediaNotification.ActionFactory actionFactory,
                                                        MediaNotification.Provider.Callback callback) {
                MediaNotification n = base.createNotification(mediaSession, customLayout, actionFactory, callback);
                Notification nt = n.notification;
                nt.deleteIntent = null;
                if (nt.contentIntent == null) nt.contentIntent = openApp;
                nt.category = Notification.CATEGORY_TRANSPORT;
                nt.visibility = Notification.VISIBILITY_PUBLIC;
                Player p = mediaSession.getPlayer();
                boolean playing = p.getPlayWhenReady() && p.getPlaybackState() != Player.STATE_ENDED
                        && p.getPlaybackState() != Player.STATE_IDLE;
                if (playing) {
                    nt.flags |= Notification.FLAG_ONGOING_EVENT | Notification.FLAG_NO_CLEAR;
                } else {
                    nt.flags &= ~(Notification.FLAG_ONGOING_EVENT | Notification.FLAG_NO_CLEAR);
                }
                return n;
            }

            @Override
            public boolean handleCustomCommand(MediaSession mediaSession, String action, Bundle extras) {
                return base.handleCustomCommand(mediaSession, action, extras);
            }
        });

        session = new MediaSession.Builder(this, player).setSessionActivity(openApp).build();

        player.addListener(new Player.Listener() {
            @Override
            public void onIsPlayingChanged(boolean isPlaying) {
                pushWidget();
                liveHandler.removeCallbacks(liveTick);
                if (isPlaying) {
                    liveHandler.post(liveTick);
                } else {
                    LiveStatus.cancel(PlaybackService.this);
                }
            }

            @Override
            public void onMediaItemTransition(@Nullable MediaItem item, int reason) {
                lastLine = "";
                pushWidget();
            }

            @Override
            public void onMediaMetadataChanged(MediaMetadata md) {
                pushWidget();
            }
        });
    }

    /** Memperbarui lirik, progres widget, dan chip status (hanya bila dipakai). */
    private void updateLive(boolean widgets, boolean chip) {
        MediaItem it = player.getCurrentMediaItem();
        if (it == null) return;
        Bundle ex = it.mediaMetadata.extras;
        boolean offline = ex != null && ex.getBoolean("offline", false);
        final String id = it.mediaId;
        String title = it.mediaMetadata.title == null ? "" : it.mediaMetadata.title.toString();
        String artist = it.mediaMetadata.artist == null ? "" : it.mediaMetadata.artist.toString();

        String line = "";
        if (!offline) {
            if (!id.equals(liveLyricsFor)) {
                liveLyricsFor = id;
                liveLyrics = null;
                Models.Track t = new Models.Track(id, title, artist, "", 0);
                LyricsCache.get(t, (res, e) -> {
                    if (id.equals(liveLyricsFor)) liveLyrics = res;
                });
            }
            int idx = LyricsCache.activeIndex(liveLyrics, player.getCurrentPosition());
            if (idx >= 0) line = liveLyrics.lines[idx];
        }
        if (widgets) {
            long dur = player.getDuration();
            MusicWidget.tick(this, player.getCurrentPosition(), dur < 0 ? 0 : dur, line);
        }
        if (chip && (!line.equals(lastLine) || line.isEmpty())) {
            lastLine = line;
            LiveStatus.update(this, line, title, artist);
        }
    }

    private void pushWidget() {
        if (player == null) return;
        MediaItem it = player.getCurrentMediaItem();
        if (it == null) return;
        MediaMetadata md = it.mediaMetadata;
        MusicWidget.refresh(this, it.mediaId,
                md.title == null ? "" : md.title.toString(),
                md.artist == null ? "" : md.artist.toString(),
                player.isPlaying(),
                md.artworkUri == null ? "" : md.artworkUri.toString());
    }

    @Nullable
    @Override
    public MediaSession onGetSession(MediaSession.ControllerInfo controllerInfo) {
        return session;
    }

    @Override
    public void onTaskRemoved(@Nullable Intent rootIntent) {
        Player p = session == null ? null : session.getPlayer();
        // Kalau sedang memutar, biarkan jalan walau app di-swipe dari recent apps.
        if (p == null || !p.getPlayWhenReady() || p.getMediaItemCount() == 0) {
            stopSelf();
        }
    }

    @Override
    public void onDestroy() {
        liveHandler.removeCallbacks(liveTick);
        LiveStatus.cancel(this);
        if (session != null) {
            session.release();
            session = null;
        }
        if (player != null) {
            player.release();
            player = null;
        }
        super.onDestroy();
    }
}
