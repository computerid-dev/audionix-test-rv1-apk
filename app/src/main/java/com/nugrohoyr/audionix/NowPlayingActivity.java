package com.nugrohoyr.audionix;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.ImageView;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.Locale;

public class NowPlayingActivity extends AppCompatActivity implements PlayerHub.Listener {
    private PlayerHub hub;
    private ImageView art, btnPlay, btnLike, btnRepeat, btnShuffle;
    private TextView title, artist, tCur, tDur, lyricsEmpty;
    private SeekBar seek;
    private RecyclerView lyricsList;
    private LinearLayoutManager lyricsLm;
    private final LyricsAdapter lyricsAdapter = new LyricsAdapter();

    private boolean dragging = false;
    private String lyricsFor = "";
    private Models.Lyrics lyrics;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            updateProgress();
            handler.postDelayed(this, 400);
        }
    };

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Design.window(this);
        setContentView(R.layout.activity_now_playing);
        hub = PlayerHub.get(this);

        art = findViewById(R.id.art);
        title = findViewById(R.id.title);
        artist = findViewById(R.id.artist);
        tCur = findViewById(R.id.tCur);
        tDur = findViewById(R.id.tDur);
        seek = findViewById(R.id.seek);
        btnPlay = findViewById(R.id.btnPlay);
        btnLike = findViewById(R.id.btnLike);
        btnRepeat = findViewById(R.id.btnRepeat);
        btnShuffle = findViewById(R.id.btnShuffle);
        lyricsEmpty = findViewById(R.id.lyricsEmpty);
        lyricsList = findViewById(R.id.lyrics);
        lyricsLm = new LinearLayoutManager(this);
        lyricsList.setLayoutManager(lyricsLm);
        lyricsList.setAdapter(lyricsAdapter);

        Design.Tokens t = Design.tokens(this);
        btnPlay.setBackground(null);
        Design.card(btnPlay, true);

        findViewById(R.id.btnClose).setOnClickListener(v -> finish());
        btnPlay.setOnClickListener(v -> hub.togglePlay());
        findViewById(R.id.btnNext).setOnClickListener(v -> hub.next());
        findViewById(R.id.btnPrev).setOnClickListener(v -> hub.previous());
        btnRepeat.setOnClickListener(v -> hub.toggleRepeat());
        btnShuffle.setOnClickListener(v -> hub.toggleShuffle());
        btnLike.setOnClickListener(v -> {
            Models.Track cur = hub.currentTrack();
            if (cur == null) return;
            boolean now = Prefs.toggleLike(cur);
            btnLike.setImageResource(now ? R.drawable.ic_heart : R.drawable.ic_heart_outline);
        });

        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int progress, boolean fromUser) {
                if (fromUser) tCur.setText(fmt(progress));
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {
                dragging = true;
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
                dragging = false;
                hub.seekTo(s.getProgress());
            }
        });
    }

    @Override
    protected void onStart() {
        super.onStart();
        hub.addListener(this);
        handler.post(tick);
        onPlayerChanged();
    }

    @Override
    protected void onStop() {
        hub.removeListener(this);
        handler.removeCallbacks(tick);
        super.onStop();
    }

    @Override
    public void onPlayerChanged() {
        Models.Track t = hub.currentTrack();
        if (t == null) return;
        title.setText(t.title);
        artist.setText(t.artist);
        Img.load(art, t.thumbnail, false);
        btnPlay.setImageResource(hub.isPlaying() ? R.drawable.ic_pause : R.drawable.ic_play);
        btnLike.setImageResource(Prefs.isLiked(t.videoId) ? R.drawable.ic_heart : R.drawable.ic_heart_outline);

        Design.Tokens tk = Design.tokens(this);
        int normal = getResources().getColor(R.color.ax_text, null);
        btnRepeat.setColorFilter(hub.repeatAll() ? tk.primary : normal);
        btnShuffle.setColorFilter(hub.shuffle() ? tk.primary : normal);

        if (!t.videoId.equals(lyricsFor)) {
            lyricsFor = t.videoId;
            lyrics = null;
            lyricsAdapter.set(null);
            lyricsEmpty.setText("Memuat lirik…");
            lyricsEmpty.setVisibility(View.VISIBLE);
            final String forId = t.videoId;
            Api.lyrics(t, (res, e) -> {
                if (isDestroyed() || !forId.equals(lyricsFor)) return;
                lyrics = res;
                if (e != null || res == null || res.isEmpty()) {
                    lyricsEmpty.setText("Lirik tidak tersedia untuk lagu ini.");
                    lyricsEmpty.setVisibility(View.VISIBLE);
                } else if (res.synced) {
                    lyricsEmpty.setVisibility(View.GONE);
                    lyricsAdapter.set(res.lines);
                } else {
                    lyricsEmpty.setVisibility(View.GONE);
                    lyricsAdapter.set(res.plain.split("\n"));
                }
            });
        }
    }

    private void updateProgress() {
        long dur = hub.duration();
        long pos = hub.position();
        if (dur > 0 && seek.getMax() != (int) dur) seek.setMax((int) dur);
        if (!dragging) {
            seek.setProgress((int) pos);
            tCur.setText(fmt(pos));
        }
        tDur.setText(fmt(dur));

        if (lyrics != null && lyrics.synced) {
            int idx = -1;
            for (int i = 0; i < lyrics.timesMs.length; i++) {
                if (lyrics.timesMs[i] <= pos + 150) idx = i;
                else break;
            }
            if (idx != lyricsAdapter.getActive()) {
                lyricsAdapter.setActive(idx);
                if (idx >= 0) lyricsLm.scrollToPositionWithOffset(idx, lyricsList.getHeight() / 3);
            }
        }
    }

    private static String fmt(long ms) {
        long s = Math.max(0, ms) / 1000;
        return String.format(Locale.US, "%d:%02d", s / 60, s % 60);
    }
}
