package com.nugrohoyr.audionix;

import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import java.util.Locale;

/** Mode Tidur: layar hitam, jam redup, kecerahan minimum, sleep timer dengan fade-out. */
public class SleepModeActivity extends AppCompatActivity {
    private static final int[] MINUTES = {15, 30, 45, 60};

    private final Handler handler = new Handler(Looper.getMainLooper());
    private PlayerHub hub;
    private TextView track, remain;
    private View controls, exit;
    private boolean controlsShown = true;
    private final PlayerHub.Listener listener = this::refreshTrack;
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            refreshRemain();
            handler.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_sleep_mode);
        hub = PlayerHub.get(this);

        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        WindowManager.LayoutParams lp = getWindow().getAttributes();
        lp.screenBrightness = 0.01f;
        getWindow().setAttributes(lp);
        getWindow().getDecorView().setBackgroundColor(Color.BLACK);
        getWindow().setStatusBarColor(Color.BLACK);
        getWindow().setNavigationBarColor(Color.BLACK);
        hideBars();

        track = findViewById(R.id.sleepTrack);
        remain = findViewById(R.id.sleepRemain);
        controls = findViewById(R.id.sleepControls);
        exit = findViewById(R.id.sleepExit);
        exit.setOnClickListener(v -> finish());
        findViewById(R.id.sleepRoot).setOnClickListener(v -> {
            controlsShown = !controlsShown;
            controls.setVisibility(controlsShown ? View.VISIBLE : View.INVISIBLE);
            exit.setVisibility(controlsShown ? View.VISIBLE : View.INVISIBLE);
        });

        buildChips();
        refreshTrack();
        refreshRemain();
    }

    private void buildChips() {
        LinearLayout box = findViewById(R.id.sleepChips);
        box.removeAllViews();
        for (final int m : MINUTES) {
            box.addView(chip(m + " menit", v -> {
                hub.setSleepMinutes(m);
                refreshRemain();
            }));
        }
        box.addView(chip("Matikan", v -> {
            hub.clearSleep();
            refreshRemain();
        }));
    }

    private TextView chip(String label, View.OnClickListener l) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(13);
        tv.setTextColor(Color.argb(160, 255, 255, 255));
        tv.setGravity(Gravity.CENTER);
        int h = Design.dp(this, 16);
        tv.setPadding(h, 0, h, 0);
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(Design.dp(this, 999));
        g.setStroke(Design.dp(this, 1), Color.argb(70, 255, 255, 255));
        g.setColor(Color.TRANSPARENT);
        tv.setBackground(g);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, Design.dp(this, 38));
        p.rightMargin = Design.dp(this, 8);
        tv.setLayoutParams(p);
        tv.setOnClickListener(l);
        return tv;
    }

    private void hideBars() {
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        WindowInsetsControllerCompat c =
                WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        c.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        c.hide(WindowInsetsCompat.Type.systemBars());
    }

    private void refreshTrack() {
        Models.Track t = hub.currentTrack();
        track.setText(t == null ? "" : t.title + (t.artist.isEmpty() ? "" : "  -  " + t.artist));
    }

    private void refreshRemain() {
        long ms = hub.sleepRemainingMs();
        if (ms <= 0) {
            remain.setText("Sleep timer mati");
        } else {
            long min = (ms + 59_999L) / 60_000L;
            remain.setText(String.format(Locale.US, "Tidur dalam %d menit", min));
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        hub.addListener(listener);
        handler.post(tick);
        hideBars();
    }

    @Override
    protected void onPause() {
        super.onPause();
        hub.removeListener(listener);
        handler.removeCallbacks(tick);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        WindowManager.LayoutParams lp = getWindow().getAttributes();
        lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE;
        getWindow().setAttributes(lp);
    }
}
