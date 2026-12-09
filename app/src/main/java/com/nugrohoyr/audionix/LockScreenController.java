package com.nugrohoyr.audionix;

import android.app.Application;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Handler;
import android.os.Looper;

import androidx.core.content.ContextCompat;

/**
 * Lirik layar kunci permanen. Selama fitur aktif dan musik sedang main, setiap kali layar mati
 * (tombol power atau layar timeout) tampilan lirik dipasang di atas layar kunci, jadi saat layar
 * dinyalakan lagi yang muncul adalah lirik. Membuka kunci (geser, PIN, sidik jari, atau wajah)
 * menutupnya otomatis.
 *
 * Android memblokir app memunculkan layar dari latar belakang, kecuali app punya izin
 * "Tampil di atas aplikasi lain". Karena itu fitur ini meminta izin tersebut.
 */
public final class LockScreenController extends BroadcastReceiver {
    private static LockScreenController instance;

    public static synchronized void init(Application app) {
        if (instance != null) return;
        instance = new LockScreenController();
        ContextCompat.registerReceiver(app, instance, new IntentFilter(Intent.ACTION_SCREEN_OFF),
                ContextCompat.RECEIVER_NOT_EXPORTED);
    }

    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override
    public void onReceive(final Context context, Intent intent) {
        if (!Intent.ACTION_SCREEN_OFF.equals(intent.getAction())) return;
        if (!Prefs.lockLyrics() || !IslandController.hasPermission(context)) return;
        final PlayerHub hub = PlayerHub.get(context);
        if (!hub.hasTrack() || !hub.isPlaying()) return;
        handler.postDelayed(() -> {
            try {
                Intent i = new Intent(context, LockLyricsActivity.class);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP
                        | Intent.FLAG_ACTIVITY_NO_ANIMATION);
                i.putExtra("auto", true);
                context.startActivity(i);
            } catch (Exception ignored) {
                // sistem menolak membuka layar dari latar belakang
            }
        }, 350);
    }
}
