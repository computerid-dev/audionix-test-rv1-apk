package com.nugrohoyr.audionix;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.widget.Toast;

import java.util.ArrayList;

/** Sesi Pomodoro: status disimpan di Prefs supaya selamat kalau proses app mati. */
public final class FocusSession {
    private FocusSession() {}

    public enum State { IDLE, FOCUS, BREAK }

    private static final String FILE = "ax_focus";
    private static final int REQ = 7701;

    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    public static State state(Context c) {
        int s = sp(c).getInt("state", 0);
        return s == 1 ? State.FOCUS : s == 2 ? State.BREAK : State.IDLE;
    }

    public static long remainingMs(Context c) {
        if (state(c) == State.IDLE) return 0;
        return Math.max(0, sp(c).getLong("phaseEnd", 0) - System.currentTimeMillis());
    }

    public static boolean isOverdue(Context c) {
        return state(c) != State.IDLE && sp(c).getLong("phaseEnd", 0) <= System.currentTimeMillis();
    }

    public static int focusMin(Context c) { return sp(c).getInt("focusMin", 25); }

    public static int breakMin(Context c) { return sp(c).getInt("breakMin", 5); }

    /** playlistId boleh null: lanjutkan musik yang sedang main. */
    public static void start(Context c, int focusMin, int breakMin, String playlistId) {
        Context app = c.getApplicationContext();
        long now = System.currentTimeMillis();
        sp(app).edit()
                .putInt("state", 1)
                .putInt("focusMin", focusMin)
                .putInt("breakMin", breakMin)
                .putLong("phaseStart", now)
                .putLong("phaseEnd", now + focusMin * 60_000L)
                .apply();
        schedule(app, now + focusMin * 60_000L);
        if (playlistId != null) {
            Models.Playlist p = PlaylistStore.get(playlistId);
            if (p != null && !p.tracks.isEmpty()) {
                PlayerHub.get(app).playQueue(new ArrayList<>(p.tracks), 0, false, true);
                return;
            }
        }
        PlayerHub.get(app).play();
    }

    /** Dipanggil alarm: pindah fase. */
    public static void advance(Context c) {
        Context app = c.getApplicationContext();
        State s = state(app);
        if (s == State.IDLE) return;
        long now = System.currentTimeMillis();
        SharedPreferences p = sp(app);
        if (s == State.FOCUS) {
            StatsStore.addFocus(now - p.getLong("phaseStart", now));
            int bm = p.getInt("breakMin", 5);
            p.edit().putInt("state", 2).putLong("phaseStart", now)
                    .putLong("phaseEnd", now + bm * 60_000L).apply();
            schedule(app, now + bm * 60_000L);
            PlayerHub.get(app).pause();
            buzz(app);
            Toast.makeText(app, "Waktu istirahat " + bm + " menit", Toast.LENGTH_LONG).show();
        } else {
            int fm = p.getInt("focusMin", 25);
            p.edit().putInt("state", 1).putLong("phaseStart", now)
                    .putLong("phaseEnd", now + fm * 60_000L).apply();
            schedule(app, now + fm * 60_000L);
            PlayerHub.get(app).play();
            buzz(app);
            Toast.makeText(app, "Balik fokus " + fm + " menit", Toast.LENGTH_LONG).show();
        }
    }

    public static void stop(Context c) {
        Context app = c.getApplicationContext();
        SharedPreferences p = sp(app);
        if (state(app) == State.FOCUS) {
            StatsStore.addFocus(System.currentTimeMillis() - p.getLong("phaseStart", System.currentTimeMillis()));
        }
        p.edit().putInt("state", 0).apply();
        cancelAlarm(app);
    }

    private static PendingIntent pending(Context c) {
        Intent i = new Intent(c, FocusReceiver.class);
        return PendingIntent.getBroadcast(c, REQ, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static void schedule(Context c, long at) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending(c));
    }

    private static void cancelAlarm(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am != null) am.cancel(pending(c));
    }

    @SuppressWarnings("deprecation")
    private static void buzz(Context c) {
        try {
            Vibrator v = (Vibrator) c.getSystemService(Context.VIBRATOR_SERVICE);
            if (v == null) return;
            if (Build.VERSION.SDK_INT >= 26) {
                v.vibrate(VibrationEffect.createWaveform(new long[]{0, 250, 150, 250}, -1));
            } else {
                v.vibrate(new long[]{0, 250, 150, 250}, -1);
            }
        } catch (Exception ignored) {
            // getar tidak tersedia
        }
    }
}
