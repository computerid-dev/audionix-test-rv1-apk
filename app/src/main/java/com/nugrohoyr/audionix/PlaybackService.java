package com.nugrohoyr.audionix;

import android.content.Intent;

import androidx.annotation.Nullable;
import androidx.media3.common.AudioAttributes;
import androidx.media3.common.C;
import androidx.media3.common.Player;
import androidx.media3.datasource.DataSource;
import androidx.media3.datasource.DefaultDataSource;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.exoplayer.DefaultLoadControl;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.session.MediaSession;
import androidx.media3.session.MediaSessionService;

/**
 * Pemutar musik sebagai foreground service. Selama service ini hidup dengan notifikasi media,
 * sistem Android menganggap app sedang memutar musik, jadi tetap jalan saat app lain dibuka
 * atau layar terkunci.
 */
public class PlaybackService extends MediaSessionService {
    public static final String STREAM_HOST = "https://audionix.invalid/stream?v=";

    private final android.os.Handler lyricHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private Models.Lyrics widgetLyrics;
    private String widgetLyricsFor = "";
    private final Runnable lyricTick = new Runnable() {
        @Override
        public void run() {
            if (player == null || !player.isPlaying()) return;
            if (MusicWidget.hasInstances(PlaybackService.this)) updateWidgetLyric();
            lyricHandler.postDelayed(this, 1500);
        }
    };

    private ExoPlayer player;
    private MediaSession session;

    @Override
    public void onCreate() {
        super.onCreate();

        DefaultHttpDataSource.Factory http = new DefaultHttpDataSource.Factory()
                .setUserAgent(AxDownloader.USER_AGENT)
                .setDefaultRequestProperties(java.util.Collections.singletonMap("Origin", "https://www.youtube.com"))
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

        // Notifikasi pemutar di panel notifikasi (gaya media): saluran sendiri, ikon kecil Audionix.
        // Selama lagu berjalan, notifikasi ini bersifat sedang berlangsung sehingga tidak bisa dihapus
        // (termasuk lewat "hapus semua"); saat dijeda baru bisa digeser.
        androidx.media3.session.DefaultMediaNotificationProvider notifProvider =
                new androidx.media3.session.DefaultMediaNotificationProvider.Builder(this)
                        .setChannelId("audionix_playback")
                        .setChannelName(R.string.playback_channel)
                        .setNotificationId(1001)
                        .build();
        notifProvider.setSmallIcon(R.drawable.ic_music);
        setMediaNotificationProvider(notifProvider);

        session = new MediaSession.Builder(this, player).build();

        player.addListener(new Player.Listener() {
            @Override
            public void onIsPlayingChanged(boolean isPlaying) {
                pushWidget();
                lyricHandler.removeCallbacks(lyricTick);
                if (isPlaying) lyricHandler.post(lyricTick);
            }

            @Override
            public void onMediaItemTransition(@Nullable androidx.media3.common.MediaItem item, int reason) {
                pushWidget();
            }

            @Override
            public void onMediaMetadataChanged(androidx.media3.common.MediaMetadata md) {
                pushWidget();
            }
        });
    }

    /** Menampilkan baris lirik aktif di widget musik (hanya bila widget terpasang). */
    private void updateWidgetLyric() {
        androidx.media3.common.MediaItem it = player.getCurrentMediaItem();
        if (it == null) return;
        android.os.Bundle ex = it.mediaMetadata.extras;
        if (ex != null && ex.getBoolean("offline", false)) {
            MusicWidget.setLyric(this, "");
            return;
        }
        final String id = it.mediaId;
        if (!id.equals(widgetLyricsFor)) {
            widgetLyricsFor = id;
            widgetLyrics = null;
            MusicWidget.setLyric(this, "");
            Models.Track t = new Models.Track(id,
                    it.mediaMetadata.title == null ? "" : it.mediaMetadata.title.toString(),
                    it.mediaMetadata.artist == null ? "" : it.mediaMetadata.artist.toString(), "", 0);
            LyricsCache.get(t, (res, e) -> {
                if (id.equals(widgetLyricsFor)) widgetLyrics = res;
            });
        }
        int idx = LyricsCache.activeIndex(widgetLyrics, player.getCurrentPosition());
        MusicWidget.setLyric(this, idx >= 0 ? widgetLyrics.lines[idx] : "");
    }

    private void pushWidget() {
        if (player == null) return;
        androidx.media3.common.MediaItem it = player.getCurrentMediaItem();
        if (it == null) return;
        androidx.media3.common.MediaMetadata md = it.mediaMetadata;
        MusicWidget.refresh(this,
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
        lyricHandler.removeCallbacks(lyricTick);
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
