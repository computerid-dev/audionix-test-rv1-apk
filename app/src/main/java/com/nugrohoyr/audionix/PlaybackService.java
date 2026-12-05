package com.nugrohoyr.audionix;

import android.content.Intent;
import android.net.Uri;

import androidx.annotation.Nullable;
import androidx.media3.common.AudioAttributes;
import androidx.media3.common.C;
import androidx.media3.common.Player;
import androidx.media3.datasource.DataSource;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.datasource.ResolvingDataSource;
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

        DataSource.Factory resolving = new ResolvingDataSource.Factory(http, dataSpec -> {
            String id = dataSpec.uri.getQueryParameter("v");
            if (id == null || !dataSpec.uri.toString().startsWith(STREAM_HOST)) return dataSpec;
            String url = StreamResolver.resolve(id);
            return dataSpec.withUri(Uri.parse(url));
        });

        player = new ExoPlayer.Builder(this)
                .setMediaSourceFactory(new DefaultMediaSourceFactory(resolving))
                .setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(C.USAGE_MEDIA)
                        .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                        .build(), true)
                .setHandleAudioBecomingNoisy(true)
                .setWakeMode(C.WAKE_MODE_NETWORK)
                .build();

        session = new MediaSession.Builder(this, player).build();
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
