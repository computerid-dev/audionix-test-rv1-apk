package com.nugrohoyr.audionix;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import java.util.List;
import java.util.Locale;

/** Mode Fokus: Pomodoro dengan musik. */
public class FocusActivity extends AppCompatActivity {
    private static final int[][] PRESETS = {{25, 5}, {50, 10}, {15, 3}};

    private final Handler handler = new Handler(Looper.getMainLooper());
    private TextView phase, time, toggle, summary;
    private LinearLayout presetBox, musicBox;
    private int preset = 0;
    private String playlistId = null; // null = lanjutkan yang sedang main
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            refresh();
            handler.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Design.window(this);
        setContentView(R.layout.activity_focus);

        phase = findViewById(R.id.focusPhase);
        time = findViewById(R.id.focusTime);
        toggle = findViewById(R.id.btnFocusToggle);
        summary = findViewById(R.id.focusSummary);
        presetBox = findViewById(R.id.presetChips);
        musicBox = findViewById(R.id.musicChips);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        Design.card(findViewById(R.id.focusCard), true);

        int fm = FocusSession.focusMin(this);
        for (int i = 0; i < PRESETS.length; i++) {
            if (PRESETS[i][0] == fm) preset = i;
        }
        buildPresets();
        buildMusic();

        toggle.setOnClickListener(v -> {
            if (FocusSession.state(this) == FocusSession.State.IDLE) {
                FocusSession.start(this, PRESETS[preset][0], PRESETS[preset][1], playlistId);
                Toast.makeText(this, "Fokus mulai " + PRESETS[preset][0] + " menit", Toast.LENGTH_SHORT).show();
            } else {
                FocusSession.stop(this);
            }
            refresh();
        });
    }

    private void buildPresets() {
        presetBox.removeAllViews();
        for (int i = 0; i < PRESETS.length; i++) {
            final int idx = i;
            TextView c = Design.chipView(this, PRESETS[i][0] + " / " + PRESETS[i][1], i == preset);
            c.setOnClickListener(v -> {
                if (FocusSession.state(this) != FocusSession.State.IDLE) {
                    Toast.makeText(this, "Berhentikan sesi dulu untuk ganti preset", Toast.LENGTH_SHORT).show();
                    return;
                }
                preset = idx;
                buildPresets();
                refresh();
            });
            presetBox.addView(c);
        }
    }

    private void buildMusic() {
        musicBox.removeAllViews();
        TextView now = Design.chipView(this, "Yang sedang main", playlistId == null);
        now.setOnClickListener(v -> {
            playlistId = null;
            buildMusic();
        });
        musicBox.addView(now);
        List<Models.Playlist> all = PlaylistStore.all();
        for (final Models.Playlist p : all) {
            if (p.tracks.isEmpty()) continue;
            TextView c = Design.chipView(this, p.name, p.id.equals(playlistId));
            c.setOnClickListener(v -> {
                playlistId = p.id;
                buildMusic();
            });
            musicBox.addView(c);
        }
    }

    private void refresh() {
        if (FocusSession.isOverdue(this)) FocusSession.advance(this);
        FocusSession.State s = FocusSession.state(this);
        if (s == FocusSession.State.IDLE) {
            phase.setText("Siap mulai");
            time.setText(String.format(Locale.US, "%02d:00", PRESETS[preset][0]));
            toggle.setText("Mulai");
            Design.chip(toggle, true);
        } else {
            phase.setText(s == FocusSession.State.FOCUS ? "Lagi fokus" : "Istirahat dulu");
            long sec = FocusSession.remainingMs(this) / 1000;
            time.setText(String.format(Locale.US, "%02d:%02d", sec / 60, sec % 60));
            toggle.setText("Berhenti");
            Design.chip(toggle, false);
        }
        summary.setText("Hari ini: " + StatsStore.focusMinutesToday() + " menit fokus, "
                + StatsStore.focusSessionsToday() + " sesi");
    }

    @Override
    protected void onResume() {
        super.onResume();
        handler.post(tick);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(tick);
    }
}
