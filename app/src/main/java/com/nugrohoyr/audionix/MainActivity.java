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
import androidx.core.view.ViewCompat;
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
    private LensDock lensDock;
    private android.widget.ProgressBar miniProgress;
    private final android.os.Handler ui = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable progressTick = new Runnable() {
        @Override
        public void run() {
            long d = hub.duration();
            miniProgress.setProgress(d > 0 ? (int) (hub.position() * 1000 / d) : 0);
            ui.postDelayed(this, 500);
        }
    };

    private View[] tabViews;
    private ImageView[] tabIcons;
    private TextView[] tabLabels;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Design.window(this);
        setContentView(R.layout.activity_main);

        hub = PlayerHub.get(this);

        miniPlayer = findViewById(R.id.miniPlayer);
        miniProgress = findViewById(R.id.miniProgress);
        applyDock();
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
        ui.post(progressTick);
    }

    @Override
    protected void onStop() {
        ui.removeCallbacks(progressTick);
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

    /** Dock bawah mengikuti web: Crystal = dock kaca melayang, desain lain = bar datar Material 3. */
    private void applyDock() {
        Design.Tokens t = Design.tokens(this);
        View tabs = findViewById(R.id.tabs);
        View divider = findViewById(R.id.navDivider);
        android.view.ViewGroup.MarginLayoutParams tl = (android.view.ViewGroup.MarginLayoutParams) tabs.getLayoutParams();
        android.view.ViewGroup.MarginLayoutParams ml = (android.view.ViewGroup.MarginLayoutParams) miniPlayer.getLayoutParams();
        if (Design.isCrystal()) {
            // Dock kaca melayang di atas konten (konten bisa bergulir di bawahnya)
            android.view.ViewGroup overlay = findViewById(R.id.glassDock);
            android.view.ViewGroup miniParent = (android.view.ViewGroup) miniPlayer.getParent();
            if (miniParent != null) miniParent.removeView(miniPlayer);
            overlay.addView(miniPlayer);

            android.view.ViewGroup tabsParent = (android.view.ViewGroup) tabs.getParent();
            if (tabsParent != null) tabsParent.removeView(tabs);
            lensDock = new LensDock(this);
            lensDock.attachContent(tabs);
            lensDock.setListener(new LensDock.Listener() {
                @Override
                public void onPreview(int index) {
                    highlightTabs(index);
                }

                @Override
                public void onSelect(int index) {
                    select(index);
                }
            });
            android.widget.LinearLayout.LayoutParams dl = new android.widget.LinearLayout.LayoutParams(
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT, Design.dp(this, 62));
            int m = Design.dp(this, 12);
            dl.setMargins(m, 0, m, m);
            overlay.addView(lensDock, dl);
            tabs.setBackground(null);
            divider.setVisibility(View.GONE);
            Design.glass(lensDock, 31);
            ml.setMargins(m, 0, m, Design.dp(this, 10));
            miniPlayer.setLayoutParams(ml);
            Design.glass(miniPlayer, 29);
        } else {
            divider.setVisibility(View.VISIBLE);
            divider.setBackgroundColor(t.border == 0 || (t.border >>> 24) == 0
                    ? getResources().getColor(R.color.ax_text2, null) & 0x33FFFFFF : t.border);
            tl.setMargins(0, 0, 0, 0);
            tl.height = Design.dp(this, 64);
            tabs.setLayoutParams(tl);
            tabs.setBackgroundColor(t.surface | 0xFF000000);
            ViewCompat.setElevation(tabs, 0);
            int m = Design.dp(this, 10);
            ml.setMargins(m, 0, m, Design.dp(this, 8));
            miniPlayer.setLayoutParams(ml);
            Design.card(miniPlayer, false);
        }
        miniProgress.setProgressTintList(android.content.res.ColorStateList.valueOf(t.primary));
        miniProgress.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(
                (t.primary & 0x00FFFFFF) | 0x26000000));

        View gear = findViewById(R.id.btnSettings);
        Design.tonalCircle(gear);
    }

    private void updateTabs() {
        Design.Tokens t = Design.tokens(this);
        int normal = getResources().getColor(R.color.ax_text2, null);
        int strong = getResources().getColor(R.color.ax_text, null);
        boolean crystal = Design.isCrystal();
        for (int i = 0; i < tabViews.length; i++) {
            boolean on = i == current;
            if (crystal) {
                tabIcons[i].setBackground(null);
                tabIcons[i].setColorFilter(on ? t.primary : strong);
            } else {
                Design.tonalPill(tabIcons[i], on);
                tabIcons[i].setColorFilter(on ? t.onContainer : normal);
            }
            tabLabels[i].setTextColor(on ? strong : normal);
            tabLabels[i].setTypeface(null, on ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
        }
        ((ImageView) findViewById(R.id.btnSettings))
                .setColorFilter(current == TAB_SETTINGS ? t.primary : getResources().getColor(R.color.ax_text, null));
        if (crystal && lensDock != null) lensDock.setSelected(current < tabViews.length ? current : -1, true);
    }

    /** Saat kapsul diseret: tab di bawahnya ikut menyala sebelum jari dilepas. */
    private void highlightTabs(int index) {
        Design.Tokens t = Design.tokens(this);
        int strong = getResources().getColor(R.color.ax_text, null);
        for (int i = 0; i < tabViews.length; i++) {
            tabIcons[i].setColorFilter(i == index ? t.primary : strong);
            tabLabels[i].setTypeface(null, i == index ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
        }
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

    private boolean notifWarned = false;

    @Override
    protected void onResume() {
        super.onResume();
        if (!notifWarned && hub.hasTrack()
                && !androidx.core.app.NotificationManagerCompat.from(this).areNotificationsEnabled()) {
            notifWarned = true;
            new AlertDialog.Builder(this)
                    .setTitle("Notifikasi musik mati")
                    .setMessage("Kontrol musik tidak muncul di panel notifikasi karena notifikasi Audionix dimatikan. "
                            + "Nyalakan supaya musik bisa dikontrol dari panel notifikasi dan layar kunci.")
                    .setPositiveButton("Nyalakan", (d, w) -> {
                        try {
                            startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                    .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()));
                        } catch (Exception ignored) {
                            // pengaturan tidak tersedia
                        }
                    })
                    .setNegativeButton("Nanti", null)
                    .show();
        }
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
