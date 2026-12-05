package com.nugrohoyr.audionix;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

public class MainActivity extends AppCompatActivity implements PlayerHub.Listener {
    public static final int TAB_HOME = 0;
    public static final int TAB_CHARTS = 1;
    public static final int TAB_SEARCH = 2;
    public static final int TAB_LIBRARY = 3;
    public static final int TAB_SETTINGS = 4;

    private int current = TAB_HOME;
    private View miniPlayer;
    private ImageView miniArt, miniPlay;
    private TextView miniTitle, miniArtist;
    private PlayerHub hub;

    private View[] tabViews;
    private ImageView[] tabIcons;
    private TextView[] tabLabels;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Design.window(this);
        setContentView(R.layout.activity_main);

        hub = PlayerHub.get(this);

        Design.card(findViewById(R.id.tabs), false);
        miniPlayer = findViewById(R.id.miniPlayer);
        Design.card(miniPlayer, false);
        miniArt = findViewById(R.id.miniArt);
        miniPlay = findViewById(R.id.miniPlay);
        miniTitle = findViewById(R.id.miniTitle);
        miniArtist = findViewById(R.id.miniArtist);

        tabViews = new View[]{findViewById(R.id.tabHome), findViewById(R.id.tabCharts),
                findViewById(R.id.tabSearch), findViewById(R.id.tabLibrary)};
        tabIcons = new ImageView[]{findViewById(R.id.tabHomeIcon), findViewById(R.id.tabChartsIcon),
                findViewById(R.id.tabSearchIcon), findViewById(R.id.tabLibraryIcon)};
        tabLabels = new TextView[]{findViewById(R.id.tabHomeLabel), findViewById(R.id.tabChartsLabel),
                findViewById(R.id.tabSearchLabel), findViewById(R.id.tabLibraryLabel)};
        for (int i = 0; i < tabViews.length; i++) {
            final int idx = i;
            tabViews[i].setOnClickListener(v -> select(idx));
        }
        findViewById(R.id.btnSettings).setOnClickListener(v -> select(TAB_SETTINGS));

        miniPlayer.setOnClickListener(v -> startActivity(new Intent(this, NowPlayingActivity.class)));
        miniPlay.setOnClickListener(v -> hub.togglePlay());
        findViewById(R.id.miniNext).setOnClickListener(v -> hub.next());

        if (savedInstanceState != null) {
            current = savedInstanceState.getInt("tab", TAB_HOME);
            updateTabs();
        } else {
            select(TAB_HOME);
        }

        askNotificationPermission();
        askBatteryOnce();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("tab", current);
    }

    @Override
    protected void onStart() {
        super.onStart();
        hub.addListener(this);
        onPlayerChanged();
    }

    @Override
    protected void onStop() {
        hub.removeListener(this);
        super.onStop();
    }

    public void select(int tab) {
        current = tab;
        Fragment f;
        switch (tab) {
            case TAB_CHARTS: f = ListFragment.newInstance(ListFragment.MODE_CHARTS); break;
            case TAB_SEARCH: f = ListFragment.newInstance(ListFragment.MODE_SEARCH); break;
            case TAB_LIBRARY: f = ListFragment.newInstance(ListFragment.MODE_LIBRARY); break;
            case TAB_SETTINGS: f = new SettingsFragment(); break;
            default: f = new HomeFragment(); break;
        }
        getSupportFragmentManager().beginTransaction().replace(R.id.container, f).commit();
        updateTabs();
    }

    private void updateTabs() {
        Design.Tokens t = Design.tokens(this);
        int normal = getResources().getColor(R.color.ax_text2, null);
        for (int i = 0; i < tabViews.length; i++) {
            boolean on = i == current;
            tabIcons[i].setColorFilter(on ? t.primary : normal);
            tabLabels[i].setTextColor(on ? t.primary : normal);
        }
        ((ImageView) findViewById(R.id.btnSettings))
                .setColorFilter(current == TAB_SETTINGS ? t.primary : getResources().getColor(R.color.ax_text, null));
    }

    @Override
    public void onPlayerChanged() {
        Models.Track t = hub.currentTrack();
        if (t == null) {
            miniPlayer.setVisibility(View.GONE);
            return;
        }
        miniPlayer.setVisibility(View.VISIBLE);
        miniTitle.setText(t.title);
        miniArtist.setText(t.artist);
        Img.load(miniArt, t.thumbnail, false);
        miniPlay.setImageResource(hub.isPlaying() ? R.drawable.ic_pause : R.drawable.ic_play);
    }

    private void askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33
                && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
    }

    private void askBatteryOnce() {
        if (Prefs.askedBattery()) return;
        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        if (pm != null && pm.isIgnoringBatteryOptimizations(getPackageName())) {
            Prefs.setAskedBattery();
            return;
        }
        getWindow().getDecorView().postDelayed(() -> {
            if (isFinishing() || isDestroyed()) return;
            Prefs.setAskedBattery();
            new AlertDialog.Builder(this)
                    .setTitle("Musik tetap nyala di latar belakang")
                    .setMessage("Izinkan Audionix berjalan tanpa batasan baterai supaya musik tidak "
                            + "dihentikan sistem saat kamu buka aplikasi lain atau layar terkunci.")
                    .setPositiveButton("Izinkan", (d, w) -> {
                        try {
                            startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                    Uri.parse("package:" + getPackageName())));
                        } catch (Exception ignored) {
                            // pengaturan tidak tersedia di perangkat ini
                        }
                    })
                    .setNegativeButton("Nanti", null)
                    .show();
        }, 1200);
    }
}
