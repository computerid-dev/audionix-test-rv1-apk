package com.nugrohoyr.audionix;

import android.app.KeyguardManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.BatteryManager;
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

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.request.target.CustomTarget;
import com.bumptech.glide.request.transition.Transition;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Lirik di layar kunci. Susunan: sampul + judul di kiri atas, jam bertumpuk (jam di atas menit)
 * dan status di kanan atas, area lirik di tengah dengan baris aktif membesar, lalu kontrol,
 * progres, dan waktu di bawah. Latar mengikuti warna sampul.
 */
public class LockLyricsActivity extends AppCompatActivity implements PlayerHub.Listener {
    private PlayerHub hub;
    private ImageView art, play;
    private TextView title, artist, times, empty, status;
    private ProgressBar progress;
    private RecyclerView list;
    private View glow;
    private LinearLayoutManager lm;
    private final LyricsAdapter adapter = new LyricsAdapter();
    private Models.Lyrics lyrics;
    private String lyricsFor = "";
    private String artFor = "";
    private GestureDetector gestures;

    private final BroadcastReceiver unlockReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            finish();
        }
    };

    private final Handler handler = new Handler(Looper.getMainLooper());
    private int statusCounter = 0;
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            updateProgress();
            if (statusCounter++ % 60 == 0) updateStatus();
            handler.postDelayed(this, 400);
        }
    };

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true);
        } else {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED);
        }
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.BLACK);
        setContentView(R.layout.activity_lock_lyrics);
        hub = PlayerHub.get(this);

        // Kunci terbuka lewat cara apa pun (geser, PIN, sidik jari, wajah): tutup tampilan ini
        ContextCompat.registerReceiver(this, unlockReceiver, new IntentFilter(Intent.ACTION_USER_PRESENT),
                ContextCompat.RECEIVER_NOT_EXPORTED);

        glow = findViewById(R.id.lockGlow);
        art = findViewById(R.id.lockArt);
        play = findViewById(R.id.lockPlay);
        title = findViewById(R.id.lockTitle);
        artist = findViewById(R.id.lockArtist);
        times = findViewById(R.id.lockTimes);
        empty = findViewById(R.id.lockEmpty);
        status = findViewById(R.id.lockStatus);
        progress = findViewById(R.id.lockProgress);
        list = findViewById(R.id.lockLyrics);
        setGlow(0xFF2E5A52);
        int iconRes = getResources().getIdentifier("ic_style_" + Prefs.iconStyle(), "mipmap", getPackageName());
        ((ImageView) findViewById(R.id.lockAppIcon)).setImageResource(iconRes != 0 ? iconRes : R.mipmap.ic_launcher);

        for (int id : new int[]{R.id.lockPrev, R.id.lockPlay, R.id.lockNext}) {
            ((ImageView) findViewById(id)).setColorFilter(Color.WHITE);
        }
        progress.setProgressTintList(android.content.res.ColorStateList.valueOf(Color.WHITE));
        progress.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(0x44FFFFFF));

        lm = new LinearLayoutManager(this);
        list.setLayoutManager(lm);
        adapter.setOnDark(true);
        adapter.setTextSizeSp(19f);
        adapter.setActiveScale(1.5f);
        list.setAdapter(adapter);

        play.setOnClickListener(v -> hub.togglePlay());
        findViewById(R.id.lockNext).setOnClickListener(v -> hub.next());
        findViewById(R.id.lockPrev).setOnClickListener(v -> hub.previous());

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

    /** Geser ke atas: sistem meminta PIN, sidik jari, atau wajah; setelah berhasil tampilan ini ditutup. */
    private void unlock() {
        KeyguardManager km = (KeyguardManager) getSystemService(Context.KEYGUARD_SERVICE);
        if (Build.VERSION.SDK_INT >= 26 && km != null && km.isKeyguardLocked()) {
            km.requestDismissKeyguard(this, new KeyguardManager.KeyguardDismissCallback() {
                @Override
                public void onDismissSucceeded() {
                    // Hanya tutup: yang tampil lagi adalah layar terakhir sebelum HP dimatikan
                    finish();
                }
            });
        } else {
            finish();
        }
    }

    /** Latar: cahaya radial dari warna sampul, gelap ke tepi. */
    private void setGlow(int base) {
        GradientDrawable g = new GradientDrawable();
        g.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        g.setGradientCenter(0.5f, 0.45f);
        g.setGradientRadius(getResources().getDisplayMetrics().heightPixels * 0.75f);
        g.setColors(new int[]{blend(base, Color.WHITE, 0.12f), blend(base, Color.BLACK, 0.55f), blend(base, Color.BLACK, 0.85f)});
        glow.setBackground(g);
    }

    private static int blend(int c, int with, float amount) {
        int r = (int) (Color.red(c) * (1 - amount) + Color.red(with) * amount);
        int gr = (int) (Color.green(c) * (1 - amount) + Color.green(with) * amount);
        int b = (int) (Color.blue(c) * (1 - amount) + Color.blue(with) * amount);
        return Color.rgb(r, gr, b);
    }

    @Override
    protected void onDestroy() {
        try {
            unregisterReceiver(unlockReceiver);
        } catch (Exception ignored) {
            // belum terdaftar
        }
        super.onDestroy();
    }

    @Override
    protected void onStart() {
        super.onStart();
        hub.addListener(this);
        statusCounter = 0;
        handler.post(tick);
        onPlayerChanged();
    }

    @Override
    protected void onStop() {
        hub.removeListener(this);
        handler.removeCallbacks(tick);
        super.onStop();
    }

    private void updateStatus() {
        String date = new SimpleDateFormat("EEE, d MMM", new Locale("id", "ID")).format(new Date());
        String battery = "";
        BatteryManager bm = (BatteryManager) getSystemService(Context.BATTERY_SERVICE);
        if (bm != null) {
            int pct = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
            if (pct > 0) battery = " · " + pct + "%";
        }
        status.setText(date + battery);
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
                Glide.with(this).asBitmap().load(t.thumbnail).override(48, 48)
                        .into(new CustomTarget<Bitmap>() {
                            @Override
                            public void onResourceReady(@NonNull Bitmap bm, @Nullable Transition<? super Bitmap> tr) {
                                setGlow(Bitmap.createScaledBitmap(bm, 1, 1, true).getPixel(0, 0));
                            }

                            @Override
                            public void onLoadCleared(@Nullable Drawable placeholder) {
                            }
                        });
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
        times.setText(fmt(p) + " | " + fmt(d));
        int idx = LyricsCache.activeIndex(lyrics, p);
        if (idx != adapter.getActive()) {
            adapter.setActive(idx);
            if (idx >= 0) lm.scrollToPositionWithOffset(idx, Math.max(0, list.getHeight() / 2 - Design.dp(this, 48)));
        }
    }

    private static String fmt(long ms) {
        long s = Math.max(0, ms) / 1000;
        return String.format(Locale.US, "%d.%02d", s / 60, s % 60);
    }
}
