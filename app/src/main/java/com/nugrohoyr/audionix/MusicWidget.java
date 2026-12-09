package com.nugrohoyr.audionix;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.drawable.Drawable;
import android.widget.RemoteViews;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.resource.bitmap.CenterCrop;
import com.bumptech.glide.load.resource.bitmap.RoundedCorners;
import com.bumptech.glide.request.target.CustomTarget;
import com.bumptech.glide.request.transition.Transition;

/** Widget musik layar utama: sampul, judul, artis, dan tombol prev, play, next. */
public class MusicWidget extends AppWidgetProvider {
    public static final String ACTION_PLAY = "com.nugrohoyr.audionix.WIDGET_PLAY";
    public static final String ACTION_NEXT = "com.nugrohoyr.audionix.WIDGET_NEXT";
    public static final String ACTION_PREV = "com.nugrohoyr.audionix.WIDGET_PREV";
    public static final String ACTION_PLAY_PLAYLIST = "com.nugrohoyr.audionix.WIDGET_PLAY_PLAYLIST";

    private static String title = "";
    private static String artist = "";
    private static boolean playing = false;
    private static Bitmap art = null;
    private static String artUrl = "";
    private static String lyric = "";

    @Override
    public void onUpdate(Context context, AppWidgetManager mgr, int[] ids) {
        for (int id : ids) mgr.updateAppWidget(id, build(context));
    }

    private static PendingIntent action(Context c, String action, int req) {
        Intent i = new Intent(c, WidgetActionReceiver.class).setAction(action);
        return PendingIntent.getBroadcast(c, req, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    private static RemoteViews build(Context c) {
        RemoteViews rv = new RemoteViews(c.getPackageName(), R.layout.widget_music);
        rv.setTextViewText(R.id.wTitle, title.isEmpty() ? "Audionix" : title);
        rv.setTextViewText(R.id.wArtist, artist.isEmpty() ? "Ketuk untuk membuka" : artist);
        rv.setTextViewText(R.id.wLyric, lyric);
        rv.setViewVisibility(R.id.wLyric, lyric.isEmpty() ? android.view.View.GONE : android.view.View.VISIBLE);
        rv.setImageViewResource(R.id.wPlay, playing ? R.drawable.ic_w_pause : R.drawable.ic_w_play);
        if (art != null) rv.setImageViewBitmap(R.id.wArt, art);
        else rv.setImageViewResource(R.id.wArt, R.drawable.ic_w_music);

        rv.setOnClickPendingIntent(R.id.wPlay, action(c, ACTION_PLAY, 1));
        rv.setOnClickPendingIntent(R.id.wNext, action(c, ACTION_NEXT, 2));
        rv.setOnClickPendingIntent(R.id.wPrev, action(c, ACTION_PREV, 3));
        PendingIntent open = PendingIntent.getActivity(c, 4, new Intent(c, MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        rv.setOnClickPendingIntent(R.id.wRoot, open);
        rv.setOnClickPendingIntent(R.id.wArt, open);
        return rv;
    }

    private static void push(Context c) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(c);
        int[] ids = mgr.getAppWidgetIds(new ComponentName(c, MusicWidget.class));
        if (ids.length > 0) mgr.updateAppWidget(ids, build(c));
    }

    public static boolean hasInstances(Context c) {
        Context app = c.getApplicationContext();
        return AppWidgetManager.getInstance(app).getAppWidgetIds(new ComponentName(app, MusicWidget.class)).length > 0;
    }

    /** Baris lirik yang sedang dinyanyikan (kosong bila tidak ada). */
    public static void setLyric(Context c, String line) {
        String l = line == null ? "" : line;
        if (l.equals(lyric)) return;
        lyric = l;
        push(c.getApplicationContext());
    }

    /** Dipanggil dari PlaybackService setiap status lagu berubah. */
    public static void refresh(final Context ctx, String t, String a, boolean isPlaying, String url) {
        final Context c = ctx.getApplicationContext();
        if (t != null && !t.equals(title)) lyric = "";
        title = t == null ? "" : t;
        artist = a == null ? "" : a;
        playing = isPlaying;
        push(c);
        String u = url == null ? "" : url;
        if (u.equals(artUrl)) return;
        artUrl = u;
        art = null;
        if (u.isEmpty()) return;
        final String requested = u;
        int px = Design.dp(c, 14);
        Glide.with(c).asBitmap().load(u).override(260, 260).disallowHardwareConfig()
                .transform(new CenterCrop(), new RoundedCorners(px))
                .into(new CustomTarget<Bitmap>() {
                    @Override
                    public void onResourceReady(@NonNull Bitmap bm, @Nullable Transition<? super Bitmap> tr) {
                        if (!requested.equals(artUrl)) return;
                        art = bm;
                        push(c);
                    }

                    @Override
                    public void onLoadCleared(@Nullable Drawable placeholder) {
                    }
                });
    }
}
