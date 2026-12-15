package com.nugrohoyr.audionix;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import androidx.core.app.NotificationManagerCompat;

/**
 * Chip status musik di bilah status (ala "notifikasi langsung" / promoted ongoing, Android 16).
 * Berisi baris lirik yang sedang dinyanyikan, atau judul lagu bila lirik tidak ada. Memakai
 * refleksi karena API-nya baru; di Android lama fungsi ini tidak melakukan apa-apa.
 */
public final class LiveStatus {
    private static final String CHANNEL = "audionix_live";
    private static final int ID = 1002;
    private static String lastText = "";
    private static boolean shown = false;
    private static String diag = "";

    private LiveStatus() {}

    /** Catatan masalah terakhir (kosong = tidak ada), ditampilkan di Pengaturan. */
    public static String diag() { return diag; }

    public static boolean supported() {
        return Build.VERSION.SDK_INT >= 36;
    }

    public static void update(Context c, String chipText, String title, String artist) {
        if (!supported() || !Prefs.statusChip()) {
            cancel(c);
            return;
        }
        String text = chipText == null || chipText.isEmpty() ? title : chipText;
        if (shown && text.equals(lastText)) return;
        if (!NotificationManagerCompat.from(c).areNotificationsEnabled()) return;
        try {
            NotificationManager nm = c.getSystemService(NotificationManager.class);
            if (nm == null) return;
            NotificationChannel ch = new NotificationChannel(CHANNEL, "Status musik", NotificationManager.IMPORTANCE_DEFAULT);
            ch.setSound(null, null);
            ch.enableVibration(false);
            ch.setShowBadge(false);
            nm.createNotificationChannel(ch);

            PendingIntent open = PendingIntent.getActivity(c, 7, new Intent(c, MainActivity.class),
                    PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            Notification.Builder b = new Notification.Builder(c, CHANNEL)
                    .setSmallIcon(R.drawable.ic_music)
                    .setContentTitle(title)
                    .setContentText(artist)
                    .setOngoing(true)
                    .setOnlyAlertOnce(true)
                    .setShowWhen(false)
                    .setCategory(Notification.CATEGORY_TRANSPORT)
                    .setContentIntent(open);
            diag = "";
            try {
                Notification.Builder.class.getMethod("setRequestPromotedOngoing", boolean.class).invoke(b, true);
            } catch (Throwable t) {
                diag = "API promoted tidak ditemukan di HP ini";
            }
            try {
                // di API 36 parameternya String (bukan CharSequence), jadi dicoba dua-duanya
                String shortText = text.length() > 24 ? text.substring(0, 24) : text;
                try {
                    Notification.Builder.class.getMethod("setShortCriticalText", String.class).invoke(b, shortText);
                } catch (NoSuchMethodException e) {
                    Notification.Builder.class.getMethod("setShortCriticalText", CharSequence.class).invoke(b, shortText);
                }
            } catch (Throwable t) {
                diag = diag.isEmpty() ? "teks chip tidak bisa dipasang" : diag;
            }
            Notification built = b.build();
            try {
                Object ok = Notification.class.getMethod("hasPromotableCharacteristics").invoke(built);
                if (Boolean.FALSE.equals(ok) && diag.isEmpty()) diag = "notifikasi belum memenuhi syarat promoted";
            } catch (Throwable ignored) {
                // method belum ada
            }
            try {
                Object allowed = NotificationManager.class.getMethod("canPostPromotedNotifications").invoke(nm);
                if (Boolean.FALSE.equals(allowed)) diag = "izin notifikasi langsung (promoted) belum aktif untuk Audionix";
            } catch (Throwable ignored) {
                // method belum ada
            }
            nm.notify(ID, built);
            lastText = text;
            shown = true;
        } catch (Throwable ignored) {
            // abaikan
        }
    }

    public static void cancel(Context c) {
        if (!shown) return;
        shown = false;
        lastText = "";
        try {
            NotificationManager nm = c.getSystemService(NotificationManager.class);
            if (nm != null) nm.cancel(ID);
        } catch (Throwable ignored) {
            // abaikan
        }
    }
}
