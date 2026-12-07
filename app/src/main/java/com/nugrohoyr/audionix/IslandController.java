package com.nugrohoyr.audionix;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.bumptech.glide.Glide;
import com.bumptech.glide.request.target.CustomTarget;
import com.bumptech.glide.request.transition.Transition;

/**
 * Pulau musik: kapsul kecil melayang di atas app lain saat musik main. Ketuk untuk membuka kartu
 * dengan lirik, progres, dan kontrol. Butuh izin "Tampil di atas aplikasi lain".
 */
public final class IslandController implements PlayerHub.Listener, Application.ActivityLifecycleCallbacks {
    private static IslandController instance;

    public static synchronized void init(Application app) {
        if (instance == null) {
            instance = new IslandController(app);
            app.registerActivityLifecycleCallbacks(instance);
        }
    }

    public static IslandController get() {
        return instance;
    }

    public static boolean hasPermission(Context c) {
        return Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(c);
    }

    private final Application app;
    private final WindowManager wm;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private PlayerHub hub;
    private int started = 0;
    private View root;
    private WindowManager.LayoutParams lp;
    private boolean expanded = false;
    private String hiddenForTrack = "";
    private String artFor = "";
    private String lyricsFor = "";
    private Models.Lyrics lyrics;

    private ImageView pillArt, cardArt, cardPlay;
    private TextView pillTitle, cardTitle, cardArtist, cardLyric;
    private ProgressBar cardProgress;
    private View pill, card;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (root == null) return;
            refreshProgress();
            handler.postDelayed(this, 500);
        }
    };
    private final Runnable autoCollapse = () -> setExpanded(false);

    private IslandController(Application app) {
        this.app = app;
        this.wm = (WindowManager) app.getSystemService(Context.WINDOW_SERVICE);
    }

    private PlayerHub hub() {
        if (hub == null) {
            hub = PlayerHub.get(app);
            hub.addListener(this);
        }
        return hub;
    }

    /** Dipanggil saat pengaturan pulau berubah. */
    public void refresh() {
        handler.post(this::update);
    }

    private void update() {
        boolean should = Prefs.island() && hasPermission(app) && started == 0
                && hub().hasTrack() && hub().isPlaying();
        Models.Track t = hub().currentTrack();
        if (should && t != null && t.videoId.equals(hiddenForTrack)) should = false;
        if (should) show(); else hide();
    }

    private void show() {
        if (root == null) build();
        bind();
        handler.removeCallbacks(tick);
        handler.post(tick);
    }

    private void hide() {
        handler.removeCallbacks(tick);
        handler.removeCallbacks(autoCollapse);
        if (root != null) {
            try {
                wm.removeView(root);
            } catch (Exception ignored) {
                // sudah dilepas
            }
            root = null;
            expanded = false;
        }
    }

    private void build() {
        root = LayoutInflater.from(app).inflate(R.layout.view_island, null);
        pill = root.findViewById(R.id.islandPill);
        card = root.findViewById(R.id.islandCard);
        pillArt = root.findViewById(R.id.pillArt);
        pillTitle = root.findViewById(R.id.pillTitle);
        cardArt = root.findViewById(R.id.cardArt);
        cardTitle = root.findViewById(R.id.cardTitle);
        cardArtist = root.findViewById(R.id.cardArtist);
        cardLyric = root.findViewById(R.id.cardLyric);
        cardPlay = root.findViewById(R.id.cardPlay);
        cardProgress = root.findViewById(R.id.cardProgress);

        for (int id : new int[]{R.id.cardPrev, R.id.cardPlay, R.id.cardNext, R.id.cardOpen, R.id.pillBars}) {
            ((ImageView) root.findViewById(id)).setColorFilter(Color.WHITE);
        }
        cardProgress.setProgressTintList(android.content.res.ColorStateList.valueOf(Color.WHITE));
        cardProgress.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(0x55FFFFFF));
        setBackgroundColor(0xFF111114, 0xFF0A0A0C, 22);

        pill.setOnClickListener(v -> setExpanded(true));
        pill.setOnLongClickListener(v -> {
            Models.Track t = hub().currentTrack();
            hiddenForTrack = t == null ? "" : t.videoId;
            hide();
            return true;
        });
        root.findViewById(R.id.cardPlay).setOnClickListener(v -> {
            hub().togglePlay();
            rearm();
        });
        root.findViewById(R.id.cardNext).setOnClickListener(v -> {
            hub().next();
            rearm();
        });
        root.findViewById(R.id.cardPrev).setOnClickListener(v -> {
            hub().previous();
            rearm();
        });
        root.findViewById(R.id.cardOpen).setOnClickListener(v -> {
            Intent i = new Intent(app, NowPlayingActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            app.startActivity(i);
            setExpanded(false);
        });
        card.setOnClickListener(v -> setExpanded(false));

        lp = new WindowManager.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Build.VERSION.SDK_INT >= 26 ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                        : WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        lp.y = Design.dp(app, 8);
        try {
            wm.addView(root, lp);
        } catch (Exception e) {
            root = null;
        }
    }

    private void setBackgroundColor(int c1, int c2, float radiusDp) {
        if (root == null) return;
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{c1, c2});
        g.setCornerRadius(Design.dp(app, radiusDp));
        g.setStroke(Design.dp(app, 1), 0x33FFFFFF);
        View target = expanded ? card : pill;
        pill.setBackground(null);
        card.setBackground(null);
        target.setBackground(g);
        pillBg = new int[]{c1, c2};
    }

    private int[] pillBg = {0xFF111114, 0xFF0A0A0C};

    private void setExpanded(boolean on) {
        if (root == null || expanded == on) return;
        expanded = on;
        handler.removeCallbacks(autoCollapse);
        pill.setVisibility(on ? View.GONE : View.VISIBLE);
        card.setVisibility(on ? View.VISIBLE : View.GONE);
        lp.width = on ? app.getResources().getDisplayMetrics().widthPixels - Design.dp(app, 24)
                : ViewGroup.LayoutParams.WRAP_CONTENT;
        setBackgroundColor(pillBg[0], pillBg[1], on ? 30 : 22);
        try {
            wm.updateViewLayout(root, lp);
        } catch (Exception ignored) {
            // abaikan
        }
        if (on) {
            ensureLyrics();
            rearm();
        }
    }

    private void rearm() {
        handler.removeCallbacks(autoCollapse);
        handler.postDelayed(autoCollapse, 6000);
    }

    private void bind() {
        Models.Track t = hub().currentTrack();
        if (t == null || root == null) return;
        pillTitle.setText(t.title);
        cardTitle.setText(t.title);
        cardArtist.setText(t.artist);
        cardPlay.setImageResource(hub().isPlaying() ? R.drawable.ic_pause : R.drawable.ic_play);
        if (!t.thumbnail.equals(artFor)) {
            artFor = t.thumbnail;
            Img.loadRounded(pillArt, t.thumbnail, 14);
            Img.loadRounded(cardArt, t.thumbnail, 14);
            if (!t.thumbnail.isEmpty()) {
                Glide.with(app).asBitmap().load(t.thumbnail).override(48, 48)
                        .into(new CustomTarget<Bitmap>() {
                            @Override
                            public void onResourceReady(@NonNull Bitmap bm, @Nullable Transition<? super Bitmap> tr) {
                                int avg = Bitmap.createScaledBitmap(bm, 1, 1, true).getPixel(0, 0);
                                int c1 = blend(avg, Color.BLACK, 0.45f);
                                int c2 = blend(avg, Color.BLACK, 0.8f);
                                setBackgroundColor(c1, c2, expanded ? 30 : 22);
                            }

                            @Override
                            public void onLoadCleared(@Nullable Drawable placeholder) {
                            }
                        });
            }
        }
        if (expanded) ensureLyrics();
    }

    private static int blend(int c, int with, float amount) {
        int r = (int) (Color.red(c) * (1 - amount) + Color.red(with) * amount);
        int g = (int) (Color.green(c) * (1 - amount) + Color.green(with) * amount);
        int b = (int) (Color.blue(c) * (1 - amount) + Color.blue(with) * amount);
        return Color.rgb(r, g, b);
    }

    private void ensureLyrics() {
        final Models.Track t = hub().currentTrack();
        if (t == null || t.videoId.equals(lyricsFor) || hub().currentIsOffline()) return;
        lyricsFor = t.videoId;
        lyrics = null;
        cardLyric.setText("");
        LyricsCache.get(t, (res, e) -> {
            if (t.videoId.equals(lyricsFor)) lyrics = res;
        });
    }

    private void refreshProgress() {
        long d = hub().duration();
        long p = hub().position();
        cardProgress.setProgress(d > 0 ? (int) (p * 1000 / d) : 0);
        if (expanded && lyrics != null && lyrics.synced) {
            int idx = LyricsCache.activeIndex(lyrics, p);
            cardLyric.setText(idx >= 0 ? lyrics.lines[idx] : "");
        }
    }

    @Override
    public void onPlayerChanged() {
        handler.post(this::update);
    }

    // ---- hitung activity yang terlihat: pulau hanya tampil saat app di latar belakang ----
    @Override
    public void onActivityStarted(@NonNull Activity a) {
        started++;
        update();
    }

    @Override
    public void onActivityStopped(@NonNull Activity a) {
        started = Math.max(0, started - 1);
        handler.postDelayed(this::update, 250);
    }

    @Override
    public void onActivityCreated(@NonNull Activity a, @Nullable Bundle b) {
    }

    @Override
    public void onActivityResumed(@NonNull Activity a) {
    }

    @Override
    public void onActivityPaused(@NonNull Activity a) {
    }

    @Override
    public void onActivitySaveInstanceState(@NonNull Activity a, @NonNull Bundle b) {
    }

    @Override
    public void onActivityDestroyed(@NonNull Activity a) {
    }
}
