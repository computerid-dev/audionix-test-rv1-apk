package com.nugrohoyr.audionix;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;

/** Menjaga proses app tetap hidup selama ada unduhan berjalan (notifikasi progres). */
public class DownloadService extends Service implements Downloads.Listener {
    private static final String CHANNEL = "audionix_downloads";
    private static final int NOTIF_ID = 2001;

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(CHANNEL, "Unduhan",
                    NotificationManager.IMPORTANCE_LOW);
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null) nm.createNotificationChannel(ch);
        }
        Notification n = build();
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);
        } else {
            startForeground(NOTIF_ID, n);
        }
        Downloads.removeListener(this);
        Downloads.addListener(this);
        onDownloadsChanged();
        return START_NOT_STICKY;
    }

    private Notification build() {
        int count = Downloads.activeCount();
        String title = count > 1 ? "Mengunduh " + count + " lagu" : "Mengunduh lagu";
        String text = Downloads.currentTitle().isEmpty() ? "Menyiapkan…" : Downloads.currentTitle();
        NotificationCompat.Builder b = new NotificationCompat.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.ic_download)
                .setContentTitle(title)
                .setContentText(text)
                .setOnlyAlertOnce(true)
                .setOngoing(true);
        int p = Downloads.currentProgress();
        b.setProgress(100, p, p <= 0);
        return b.build();
    }

    @Override
    public void onDownloadsChanged() {
        if (Downloads.activeCount() == 0) {
            Downloads.removeListener(this);
            stopForeground(true);
            stopSelf();
            return;
        }
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm != null) nm.notify(NOTIF_ID, build());
    }

    @Override
    public void onDestroy() {
        Downloads.removeListener(this);
        super.onDestroy();
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
