package com.nugrohoyr.audionix;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.widget.RemoteViews;

/** Widget kedua: daftar semua playlist, ketuk salah satu untuk langsung memutarnya. */
public class PlaylistWidget extends AppWidgetProvider {
    @Override
    public void onUpdate(Context context, AppWidgetManager mgr, int[] ids) {
        for (int id : ids) {
            Intent svc = new Intent(context, PlaylistWidgetService.class);
            svc.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id);
            svc.setData(Uri.parse(svc.toUri(Intent.URI_INTENT_SCHEME)));

            RemoteViews rv = new RemoteViews(context.getPackageName(), R.layout.widget_playlists);
            rv.setRemoteAdapter(R.id.wList, svc);
            rv.setEmptyView(R.id.wList, R.id.wEmpty);

            Intent tmpl = new Intent(context, WidgetActionReceiver.class).setAction(MusicWidget.ACTION_PLAY_PLAYLIST);
            int flags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0);
            rv.setPendingIntentTemplate(R.id.wList, PendingIntent.getBroadcast(context, 5, tmpl, flags));
            mgr.updateAppWidget(id, rv);
        }
    }

    /** Muat ulang daftar saat playlist berubah. */
    public static void refreshAll(Context c) {
        Context app = c.getApplicationContext();
        AppWidgetManager mgr = AppWidgetManager.getInstance(app);
        int[] ids = mgr.getAppWidgetIds(new ComponentName(app, PlaylistWidget.class));
        if (ids.length > 0) mgr.notifyAppWidgetViewDataChanged(ids, R.id.wList);
    }
}
