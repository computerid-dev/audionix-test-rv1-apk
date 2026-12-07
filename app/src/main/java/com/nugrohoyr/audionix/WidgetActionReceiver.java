package com.nugrohoyr.audionix;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

/** Menjalankan tombol widget (prev, play/pause, next) lewat pemutar yang sama dengan app. */
public class WidgetActionReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(final Context context, Intent intent) {
        final String action = intent.getAction();
        if (action == null) return;
        final PendingResult pending = goAsync();
        final PlayerHub hub = PlayerHub.get(context);
        hub.runWhenReady(() -> {
            if (!hub.hasTrack()) {
                Toast.makeText(context, "Belum ada lagu. Buka Audionix dan pilih lagu dulu.", Toast.LENGTH_SHORT).show();
            } else if (MusicWidget.ACTION_PLAY.equals(action)) {
                hub.togglePlay();
            } else if (MusicWidget.ACTION_NEXT.equals(action)) {
                hub.next();
            } else if (MusicWidget.ACTION_PREV.equals(action)) {
                hub.previous();
            }
        });
        new Handler(Looper.getMainLooper()).postDelayed(pending::finish, 2500);
    }
}
