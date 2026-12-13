package com.nugrohoyr.audionix;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.widget.RemoteViews;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.resource.bitmap.CenterCrop;
import com.bumptech.glide.load.resource.bitmap.RoundedCorners;
import com.bumptech.glide.request.target.CustomTarget;
import com.bumptech.glide.request.transition.Transition;

import java.util.Locale;

/**
 * Mesin widget player. Satu logika untuk lima ukuran (1x1, 2x2, 4x1, 4x2, 2x4) dan empat gaya
 * (kaca, gelap, terang, warna cover). Kelas ini sendiri adalah widget 4x2.
 */
public class MusicWidget extends AppWidgetProvider {
    public static final String ACTION_PLAY = "com.nugrohoyr.audionix.WIDGET_PLAY";
    public static final String ACTION_NEXT = "com.nugrohoyr.audionix.WIDGET_NEXT";
    public static final String ACTION_PREV = "com.nugrohoyr.audionix.WIDGET_PREV";
    public static final String ACTION_LIKE = "com.nugrohoyr.audionix.WIDGET_LIKE";
    public static final String ACTION_PLAY_PLAYLIST = "com.nugrohoyr.audionix.WIDGET_PLAY_PLAYLIST";

    public static final String[] STYLE_IDS = {"glass", "dark", "light", "cover"};
    public static final String[] STYLE_LABELS = {"Kaca (liquid glass)", "Gelap", "Terang", "Warna cover"};

    private static final Class<?>[] PROVIDERS = {MusicWidget.class, PlayerWidget11.class, PlayerWidget22.class,
            PlayerWidget41.class, PlayerWidget24.class};
    private static final int[] LAYOUTS = {R.layout.widget_p42, R.layout.widget_p11, R.layout.widget_p22,
            R.layout.widget_p41, R.layout.widget_p24};

    private static String videoId = "";
    private static String title = "";
    private static String artist = "";
    private static String lyric = "";
    private static boolean playing = false;
    private static Bitmap art = null;
    private static String artUrl = "";
    private static int coverColor = 0xFF5B3FA8;
    private static long pos = 0, dur = 0;

    /** Ukuran widget yang diwakili kelas ini. */
    protected int layoutRes() {
        return R.layout.widget_p42;
    }

    @Override
    public void onUpdate(Context context, AppWidgetManager mgr, int[] ids) {
        for (int id : ids) mgr.updateAppWidget(id, build(context, id, layoutRes()));
    }

    @Override
    public void onDeleted(Context context, int[] ids) {
        for (int id : ids) Prefs.removeWidgetStyle(id);
    }

    private static PendingIntent action(Context c, String action, int req) {
        Intent i = new Intent(c, WidgetActionReceiver.class).setAction(action);
        return PendingIntent.getBroadcast(c, req, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    private static String fmt(long ms) {
        long s = Math.max(0, ms) / 1000;
        return String.format(Locale.US, "%d:%02d", s / 60, s % 60);
    }

    private static int darken(int c, float f) {
        return Color.rgb((int) (Color.red(c) * f), (int) (Color.green(c) * f), (int) (Color.blue(c) * f));
    }

    private static boolean isLight(int c) {
        return (0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c)) / 255.0 > 0.62;
    }

    static RemoteViews build(Context c, int widgetId, int layout) {
        RemoteViews rv = new RemoteViews(c.getPackageName(), layout);
        String style = Prefs.widgetStyle(widgetId);
        int textColor = Color.WHITE;
        int tint = 0;
        int bg;
        switch (style) {
            case "dark":
                bg = R.drawable.widget_bg_dark;
                break;
            case "light":
                bg = R.drawable.widget_bg_light;
                textColor = 0xFF1A1C20;
                break;
            case "cover":
                bg = R.drawable.widget_shape;
                tint = darken(coverColor, 0.62f) | 0xFF000000;
                textColor = isLight(tint) ? 0xFF1A1C20 : Color.WHITE;
                break;
            default:
                bg = R.drawable.widget_bg_glass;
                break;
        }
        rv.setImageViewResource(R.id.wBg, bg);
        rv.setInt(R.id.wBg, "setColorFilter", tint);

        boolean tile = layout == R.layout.widget_p11;
        int dim = (textColor & 0x00FFFFFF) | 0xBF000000;
        rv.setTextViewText(R.id.wTitle, title.isEmpty() ? "Audionix" : title);
        rv.setTextViewText(R.id.wArtist, artist.isEmpty() ? "Ketuk untuk membuka" : artist);
        rv.setTextViewText(R.id.wLyric, lyric);
        rv.setViewVisibility(R.id.wLyric, lyric.isEmpty() ? View.GONE : View.VISIBLE);
        rv.setTextColor(R.id.wTitle, textColor);
        rv.setTextColor(R.id.wArtist, dim);
        rv.setTextColor(R.id.wLyric, textColor);
        rv.setTextColor(R.id.wCur, dim);
        rv.setTextColor(R.id.wDur, dim);

        rv.setImageViewResource(R.id.wPlay, playing ? R.drawable.ic_w_pause : R.drawable.ic_w_play);
        boolean liked = !videoId.isEmpty() && Prefs.isLiked(videoId);
        rv.setImageViewResource(R.id.wLike, liked ? R.drawable.ic_w_heart : R.drawable.ic_w_heart_outline);
        if (!tile) rv.setInt(R.id.wPlay, "setColorFilter", textColor);
        rv.setInt(R.id.wPrev, "setColorFilter", textColor);
        rv.setInt(R.id.wNext, "setColorFilter", textColor);
        rv.setInt(R.id.wLike, "setColorFilter", liked ? 0xFFFF5C7A : textColor);

        boolean darkBar = textColor != Color.WHITE;
        rv.setViewVisibility(R.id.wProg, darkBar ? View.GONE : View.VISIBLE);
        rv.setViewVisibility(R.id.wProgDark, darkBar ? View.VISIBLE : View.GONE);
        applyProgress(rv);

        if (art != null) rv.setImageViewBitmap(R.id.wArt, art);
        else rv.setImageViewResource(R.id.wArt, R.drawable.ic_w_music);

        rv.setOnClickPendingIntent(R.id.wPlay, action(c, ACTION_PLAY, 1));
        rv.setOnClickPendingIntent(R.id.wNext, action(c, ACTION_NEXT, 2));
        rv.setOnClickPendingIntent(R.id.wPrev, action(c, ACTION_PREV, 3));
        rv.setOnClickPendingIntent(R.id.wLike, action(c, ACTION_LIKE, 5));
        PendingIntent open = PendingIntent.getActivity(c, 4, new Intent(c, MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        rv.setOnClickPendingIntent(R.id.wRoot, open);
        rv.setOnClickPendingIntent(R.id.wArt, open);
        return rv;
    }

    private static void applyProgress(RemoteViews rv) {
        int p = dur > 0 ? (int) (pos * 1000 / dur) : 0;
        rv.setProgressBar(R.id.wProg, 1000, p, false);
        rv.setProgressBar(R.id.wProgDark, 1000, p, false);
        rv.setTextViewText(R.id.wCur, fmt(pos));
        rv.setTextViewText(R.id.wDur, fmt(dur));
    }

    public static boolean hasInstances(Context c) {
        Context app = c.getApplicationContext();
        AppWidgetManager mgr = AppWidgetManager.getInstance(app);
        for (Class<?> k : PROVIDERS) {
            if (mgr.getAppWidgetIds(new ComponentName(app, k)).length > 0) return true;
        }
        return false;
    }

    /** Perbarui semua widget player secara penuh (ganti lagu, status putar, gaya, like). */
    public static void pushAll(Context ctx) {
        Context app = ctx.getApplicationContext();
        AppWidgetManager mgr = AppWidgetManager.getInstance(app);
        for (int k = 0; k < PROVIDERS.length; k++) {
            int[] ids = mgr.getAppWidgetIds(new ComponentName(app, PROVIDERS[k]));
            for (int id : ids) mgr.updateAppWidget(id, build(app, id, LAYOUTS[k]));
        }
    }

    /** Pembaruan ringan tiap beberapa detik: hanya progres, waktu, dan lirik. */
    public static void tick(Context ctx, long position, long duration, String line) {
        Context app = ctx.getApplicationContext();
        pos = position;
        dur = duration;
        lyric = line == null ? "" : line;
        AppWidgetManager mgr = AppWidgetManager.getInstance(app);
        for (int k = 0; k < PROVIDERS.length; k++) {
            int[] ids = mgr.getAppWidgetIds(new ComponentName(app, PROVIDERS[k]));
            if (ids.length == 0) continue;
            RemoteViews rv = new RemoteViews(app.getPackageName(), LAYOUTS[k]);
            applyProgress(rv);
            rv.setTextViewText(R.id.wLyric, lyric);
            rv.setViewVisibility(R.id.wLyric, lyric.isEmpty() ? View.GONE : View.VISIBLE);
            mgr.partiallyUpdateAppWidget(ids, rv);
        }
    }

    /** Dipanggil dari PlaybackService setiap lagu atau status putar berubah. */
    public static void refresh(Context ctx, String id, String t, String a, boolean isPlaying, String url) {
        final Context c = ctx.getApplicationContext();
        boolean newTrack = !id.equals(videoId);
        videoId = id == null ? "" : id;
        if (newTrack) {
            lyric = "";
            pos = 0;
            dur = 0;
        }
        title = t == null ? "" : t;
        artist = a == null ? "" : a;
        playing = isPlaying;
        pushAll(c);
        String u = url == null ? "" : url;
        if (u.equals(artUrl)) return;
        artUrl = u;
        art = null;
        if (u.isEmpty()) return;
        final String requested = u;
        int px = Design.dp(c, 14);
        Glide.with(c).asBitmap().load(u).override(300, 300).disallowHardwareConfig()
                .transform(new CenterCrop(), new RoundedCorners(px))
                .into(new CustomTarget<Bitmap>() {
                    @Override
                    public void onResourceReady(@NonNull Bitmap bm, @Nullable Transition<? super Bitmap> tr) {
                        if (!requested.equals(artUrl)) return;
                        art = bm;
                        try {
                            coverColor = Bitmap.createScaledBitmap(bm, 1, 1, true).getPixel(0, 0);
                        } catch (Exception ignored) {
                            // pakai warna bawaan
                        }
                        pushAll(c);
                    }

                    @Override
                    public void onLoadCleared(@Nullable Drawable placeholder) {
                    }
                });
    }
}
