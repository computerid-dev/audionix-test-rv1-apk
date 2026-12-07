package com.nugrohoyr.audionix;

import android.app.KeyguardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;

import java.util.Locale;

/**
 * Lirik di layar kunci: tampil di atas keyguard dengan jam, lirik besar, dan kartu pemutar.
 * Dibuka dari tombol "Layar kunci" di pemutar; setelah itu, menekan tombol power menampilkannya kembali.
 */
public class LockLyricsActivity extends AppCompatActivity implements PlayerHub.Listener {
    private PlayerHub hub;
    private ImageView bg, art, play;
    private TextView title, artist, cur, dur, empty;
    private ProgressBar progress;
    private RecyclerView list;
    private LinearLayoutManager lm;
    private final LyricsAdapter adapter = new LyricsAdapter();
    private Models.Lyrics lyrics;
    private String lyricsFor = "";
    private String artFor = "";
    private GestureDetector gestures;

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
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
        } else {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                    | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        }
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.BLACK);
        setContentView(R.layout.activity_lock_lyrics);
        hub = PlayerHub.get(this);

        bg = findViewById(R.id.lockBg);
        art = findViewById(R.id.lockArt);
        play = findViewById(R.id.lockPlay);
        title = findViewById(R.id.lockTitle);
        artist = findViewById(R.id.lockArtist);
        cur = findViewById(R.id.lockCur);
        dur = findViewById(R.id.lockDur);
        empty = findViewById(R.id.lockEmpty);
        progress = findViewById(R.id.lockProgress);
        list = findViewById(R.id.lockLyrics);

        findViewById(R.id.lockScrim).setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x66000000, 0xB3000000, 0xE6000000}));
        for (int id : new int[]{R.id.lockPrev, R.id.lockPlay, R.id.lockNext, R.id.lockClose}) {
            ((ImageView) findViewById(id)).setColorFilter(Color.WHITE);
        }
        progress.setProgressTintList(android.content.res.ColorStateList.valueOf(Color.WHITE));
        progress.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(0x55FFFFFF));
        Design.glass(findViewById(R.id.lockCard), 30);

        lm = new LinearLayoutManager(this);
        list.setLayoutManager(lm);
        adapter.setOnDark(true);
        adapter.setTextSizeSp(26f);
        list.setAdapter(adapter);

        play.setOnClickListener(v -> hub.togglePlay());
        findViewById(R.id.lockNext).setOnClickListener(v -> hub.next());
        findViewById(R.id.lockPrev).setOnClickListener(v -> hub.previous());
        findViewById(R.id.lockClose).setOnClickListener(v -> finish());

        gestures = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onFling(MotionEvent e1, MotionEvent e2, float vx, float vy) {
                if (e1 != null && e2 != null && e1.getY() - e2.getY() > 160 && vy < -900) {
                    unlock();
                    return true;
                }
                return false;
            }
        });
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        gestures.onTouchEvent(ev);
        return super.dispatchTouchEvent(ev);
    }

    /** Geser ke atas: minta sistem membuka kunci, lalu kembali ke app. */
    private void unlock() {
        KeyguardManager km = (KeyguardManager) getSystemService(Context.KEYGUARD_SERVICE);
        if (Build.VERSION.SDK_INT >= 26 && km != null && km.isKeyguardLocked()) {
            km.requestDismissKeyguard(this, new KeyguardManager.KeyguardDismissCallback() {
                @Override
                public void onDismissSucceeded() {
                    Intent i = new Intent(LockLyricsActivity.this, MainActivity.class);
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                    startActivity(i);
                    finish();
                }
            });
        } else {
            finish();
        }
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
        play.setImageResource(hub.isPlaying() ? R.drawable.ic_pause : R.drawable.ic_play);
        if (!t.thumbnail.equals(artFor)) {
            artFor = t.thumbnail;
            Img.loadRounded(art, t.thumbnail, 14);
            if (!t.thumbnail.isEmpty()) {
                Glide.with(this).load(t.thumbnail).disallowHardwareConfig().centerCrop().into(bg);
            }
        }
        if (hub.currentIsOffline()) {
            lyricsFor = "";
            lyrics = null;
            adapter.set(null);
            empty.setText("Mode offline: lirik dimatikan.");
            empty.setVisibility(View.VISIBLE);
        } else if (!t.videoId.equals(lyricsFor)) {
            lyricsFor = t.videoId;
            lyrics = null;
            adapter.set(null);
            empty.setText("Memuat lirik…");
            empty.setVisibility(View.VISIBLE);
            final String forId = t.videoId;
            LyricsCache.get(t, (res, e) -> {
                if (isDestroyed() || !forId.equals(lyricsFor)) return;
                lyrics = res;
                if (e != null || res == null || res.isEmpty()) {
                    empty.setText("Lirik tidak tersedia untuk lagu ini.");
                    empty.setVisibility(View.VISIBLE);
                } else {
                    empty.setVisibility(View.GONE);
                    adapter.set(res.synced ? res.lines : res.plain.split("\n"));
                }
            });
        }
    }

    private void updateProgress() {
        long d = hub.duration();
        long p = hub.position();
        progress.setProgress(d > 0 ? (int) (p * 1000 / d) : 0);
        cur.setText(fmt(p));
        dur.setText(fmt(d));
        int idx = LyricsCache.activeIndex(lyrics, p);
        if (idx != adapter.getActive()) {
            adapter.setActive(idx);
            if (idx >= 0) lm.scrollToPositionWithOffset(idx, list.getHeight() / 3);
        }
    }

    private static String fmt(long ms) {
        long s = Math.max(0, ms) / 1000;
        return String.format(Locale.US, "%d:%02d", s / 60, s % 60);
    }
}
