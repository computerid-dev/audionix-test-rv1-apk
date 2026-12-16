package com.nugrohoyr.audionix;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.appcompat.widget.SwitchCompat;
import androidx.fragment.app.Fragment;

public class SettingsFragment extends Fragment {
    private static final String[] DESIGN_IDS = {"neo", "crystal", "glass", "neu"};
    private static final String[] DESIGN_LABELS = {"Neo Brutalism", "Crystal", "GlassMorphism", "NeuMorphism"};

    private static final String WATERMARK =
            "© Audionix · @nugrohodev @nugrohoyr @Audionix @audionix @harappatuh\n"
                    + "Dilarang menjual-belikan source code tanpa izin pemilik beserta bukti izin dari chat "
                    + "maupun obrolan. Hanya nugrohodev / nugrohoyr (developer) yang boleh menjual; pembeli "
                    + "dilarang menjual kembali. Pelanggaran dapat diproses sesuai UU No. 28 Tahun 2014 "
                    + "tentang Hak Cipta. Dapatkan izin resmi lewat nomor CS.";

    private static final String HELP_URL =
            "https://wa.me/6281522851050?text=saya%20butuh%20bantuan%20pada%20aplikasi%20Audionix";

    private TextView batteryStatus;
    private TextView islandStatus;
    private TextView lockStatus;
    private TextView notifStatus;
    private android.widget.EditText serverField;
    private View rootView;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View v = inflater.inflate(R.layout.fragment_settings, container, false);
        rootView = v;
        v.setFocusableInTouchMode(true);
        Context c = requireContext();

        Design.card(v.findViewById(R.id.cardAppearance), false);
        Design.card(v.findViewById(R.id.cardPlayer), false);
        Design.card(v.findViewById(R.id.cardFeatures), false);
        Design.card(v.findViewById(R.id.cardExtra), false);
        Design.card(v.findViewById(R.id.cardServer), false);
        Design.card(v.findViewById(R.id.cardDev), false);
        Design.card(v.findViewById(R.id.cardAbout), false);

        // Mode tema
        LinearLayout themeChips = v.findViewById(R.id.themeChips);
        TextView dark = Design.chipView(c, "Gelap", Prefs.dark());
        TextView light = Design.chipView(c, "Terang", !Prefs.dark());
        dark.setOnClickListener(x -> setDark(true));
        light.setOnClickListener(x -> setDark(false));
        themeChips.addView(dark);
        themeChips.addView(light);

        // Desain aplikasi
        LinearLayout designChips = v.findViewById(R.id.designChips);
        for (int i = 0; i < DESIGN_IDS.length; i++) {
            final String id = DESIGN_IDS[i];
            TextView chip = Design.chipView(c, DESIGN_LABELS[i], id.equals(Prefs.design()));
            chip.setOnClickListener(x -> {
                if (id.equals(Prefs.design())) return;
                Prefs.setDesign(id);
                requireActivity().recreate();
            });
            designChips.addView(chip);
        }

        SwitchCompat pure = v.findViewById(R.id.swPureBlack);
        pure.setChecked(Prefs.pureBlack());
        pure.setEnabled(Prefs.dark());
        pure.setOnCheckedChangeListener((b, checked) -> {
            Prefs.setPureBlack(checked);
            requireActivity().recreate();
        });

        SwitchCompat radio = v.findViewById(R.id.swAutoRadio);
        radio.setChecked(Prefs.autoRadio());
        radio.setOnCheckedChangeListener((b, checked) -> Prefs.setAutoRadio(checked));

        SwitchCompat popout = v.findViewById(R.id.swAutoPopout);
        popout.setChecked(Prefs.autoPopout());
        popout.setOnCheckedChangeListener((b, checked) -> Prefs.setAutoPopout(checked));

        // --- Fitur tambahan ---
        islandStatus = v.findViewById(R.id.islandStatus);
        final TextView iconStatus = v.findViewById(R.id.iconStyleStatus);
        iconStatus.setText("Sekarang: " + IconStyles.label(Prefs.iconStyle()));
        v.findViewById(R.id.btnIconStyle).setOnClickListener(x ->
                IconStyles.showPicker(requireContext(),
                        () -> iconStatus.setText("Sekarang: " + IconStyles.label(Prefs.iconStyle()))));

        SwitchCompat blur = v.findViewById(R.id.swGlassBlur);
        blur.setChecked(Prefs.glassBlur());
        blur.setOnCheckedChangeListener((b, checked) -> {
            Prefs.setGlassBlur(checked);
            requireActivity().recreate();
        });

        SwitchCompat island = v.findViewById(R.id.swIsland);
        island.setChecked(Prefs.island());
        island.setOnCheckedChangeListener((b, checked) -> {
            Prefs.setIsland(checked);
            if (checked && !IslandController.hasPermission(c)) {
                Toast.makeText(c, "Izinkan \"Tampil di atas aplikasi lain\" untuk Audionix", Toast.LENGTH_LONG).show();
                try {
                    startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:" + c.getPackageName())));
                } catch (Exception ignored) {
                    // pengaturan tidak tersedia
                }
            }
            if (IslandController.get() != null) IslandController.get().refresh();
            refreshIslandStatus(c);
        });
        refreshIslandStatus(c);

        lockStatus = v.findViewById(R.id.lockStatus);
        SwitchCompat lock = v.findViewById(R.id.swLockLyrics);
        lock.setChecked(Prefs.lockLyrics());
        lock.setOnCheckedChangeListener((b, checked) -> {
            Prefs.setLockLyrics(checked);
            if (checked && !IslandController.hasPermission(c)) {
                Toast.makeText(c, "Izinkan \"Tampil di atas aplikasi lain\" agar layar kunci bisa menampilkan lirik",
                        Toast.LENGTH_LONG).show();
                try {
                    startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:" + c.getPackageName())));
                } catch (Exception ignored) {
                    // pengaturan tidak tersedia
                }
            }
            refreshLockStatus(c);
        });
        refreshLockStatus(c);
        v.findViewById(R.id.btnLockLyrics).setOnClickListener(x ->
                startActivity(new Intent(c, LockLyricsActivity.class)));
        v.findViewById(R.id.btnStats).setOnClickListener(x -> StatsActivity.start(c));
        v.findViewById(R.id.btnPoster).setOnClickListener(x -> startActivity(new Intent(c, PosterSetupActivity.class)));
        v.findViewById(R.id.btnWidgetHelp).setOnClickListener(x ->
                Toast.makeText(c, "Tahan lama di layar utama, pilih Widget, lalu Audionix", Toast.LENGTH_LONG).show());

        notifStatus = v.findViewById(R.id.notifStatus);
        v.findViewById(R.id.btnNotif).setOnClickListener(x -> {
            try {
                Intent i = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, c.getPackageName());
                startActivity(i);
            } catch (Exception e) {
                Toast.makeText(c, "Buka Pengaturan > Aplikasi > Audionix > Notifikasi", Toast.LENGTH_LONG).show();
            }
        });
        refreshNotifStatus(c);

        setupExtra(v, c);

        batteryStatus = v.findViewById(R.id.batteryStatus);
        v.findViewById(R.id.btnBattery).setOnClickListener(x -> requestBatteryExemption(c));
        refreshBatteryStatus(c);

        final android.widget.EditText etServer = v.findViewById(R.id.etServer);
        serverField = etServer;
        etServer.setOnEditorActionListener((tv, actionId, ev) -> {
            if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_DONE) {
                Keyboard.release(etServer, v);
                return true;
            }
            return false;
        });
        String saved = Prefs.apiUrl();
        etServer.setText(saved.contains("GANTI-DENGAN") ? "" : saved);
        TextView save = Design.chipView(c, "Simpan dan muat ulang", true);
        save.setOnClickListener(x -> {
            Keyboard.release(etServer, v);
            Prefs.setApiUrl(etServer.getText().toString());
            Toast.makeText(c, "Alamat server disimpan", Toast.LENGTH_SHORT).show();
            ((MainActivity) requireActivity()).select(MainActivity.TAB_HOME);
        });
        ((LinearLayout) v.findViewById(R.id.serverBtnBox)).addView(save);

        v.findViewById(R.id.btnTiktok).setOnClickListener(x ->
                open("https://www.tiktok.com/@nugroho.keren.cid"));
        v.findViewById(R.id.btnYoutube).setOnClickListener(x ->
                open("https://www.youtube.com/@NugrohoKeren_cid"));
        v.findViewById(R.id.btnHelp).setOnClickListener(x -> open(HELP_URL));

        ((TextView) v.findViewById(R.id.aboutInfo)).setText(
                "Versi app: " + BuildConfig.VERSION_NAME + " (Audionix 1.5 / 1.5.13)\n"
                        + "Type: Stream / #nyr-stream\n"
                        + "Developer: Nugroho Yuli Rahmadhani (Nugroho Y.R)");
        Design.dockPad(v);
        ((TextView) v.findViewById(R.id.watermark)).setText(WATERMARK);
        return v;
    }

    private void setupExtra(View v, Context c) {
        SwitchCompat chip = v.findViewById(R.id.swStatusChip);
        final TextView chipInfo = v.findViewById(R.id.statusChipInfo);
        chip.setChecked(Prefs.statusChip());
        chipInfo.setText(chipInfoText());
        chip.setOnCheckedChangeListener((b, checked) -> {
            Prefs.setStatusChip(checked);
            if (!checked) LiveStatus.cancel(c);
        });
        v.findViewById(R.id.btnPromoted).setOnClickListener(x -> {
            try {
                startActivity(new Intent("android.settings.MANAGE_APP_PROMOTED_NOTIFICATIONS")
                        .putExtra(Settings.EXTRA_APP_PACKAGE, c.getPackageName()));
            } catch (Exception e) {
                try {
                    startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, c.getPackageName()));
                } catch (Exception e2) {
                    Toast.makeText(c, "Buka Pengaturan > Aplikasi > Audionix > Notifikasi", Toast.LENGTH_LONG).show();
                }
            }
        });

        final TextView histInfo = v.findViewById(R.id.searchHistoryInfo);
        SwitchCompat hist = v.findViewById(R.id.swSearchHistory);
        hist.setChecked(Prefs.saveSearchHistory());
        hist.setOnCheckedChangeListener((b, checked) -> Prefs.setSaveSearchHistory(checked));
        refreshHistoryInfo(histInfo);
        v.findViewById(R.id.btnHistoryView).setOnClickListener(x -> showHistoryDialog(c, histInfo));
        v.findViewById(R.id.btnHistoryClear).setOnClickListener(x -> {
            Prefs.clearSearchHistory();
            refreshHistoryInfo(histInfo);
            Toast.makeText(c, "Riwayat pencarian dihapus", Toast.LENGTH_SHORT).show();
        });

        v.findViewById(R.id.btnErrLog).setOnClickListener(x -> {
            final String log = Downloads.errorLog();
            if (log.isEmpty()) {
                Toast.makeText(c, "Belum ada galat unduhan tercatat", Toast.LENGTH_SHORT).show();
                return;
            }
            new androidx.appcompat.app.AlertDialog.Builder(c)
                    .setTitle("Galat unduhan terakhir")
                    .setMessage(log)
                    .setPositiveButton("Salin", (d, w) -> {
                        android.content.ClipboardManager cm = (android.content.ClipboardManager)
                                c.getSystemService(Context.CLIPBOARD_SERVICE);
                        if (cm != null) {
                            cm.setPrimaryClip(android.content.ClipData.newPlainText("galat unduhan", log));
                            Toast.makeText(c, "Disalin", Toast.LENGTH_SHORT).show();
                        }
                    })
                    .setNeutralButton("Hapus catatan", (d, w) -> Downloads.clearErrorLog())
                    .setNegativeButton("Tutup", null)
                    .show();
        });
        v.findViewById(R.id.btnFocus).setOnClickListener(x -> startActivity(new Intent(c, FocusActivity.class)));
        v.findViewById(R.id.btnSleepMode).setOnClickListener(x -> startActivity(new Intent(c, SleepModeActivity.class)));
        final TextView mixBtn = v.findViewById(R.id.btnMix);
        mixBtn.setOnClickListener(x -> MixBuilder.buildAndShow(c, mixBtn));
    }

    private static String chipInfoText() {
        if (!LiveStatus.supported()) return "Hanya jalan di Android 16 ke atas. HP ini belum mendukung.";
        String d = LiveStatus.diag();
        return d.isEmpty() ? "Eksperimen Android 16: notifikasi tambahan berisi judul atau lirik. Chip bawaan Samsung muncul dari notifikasi pemutar biasa."
                : "Eksperimen Android 16 (notifikasi tambahan). Catatan: " + d + ".";
    }

    private static void refreshHistoryInfo(TextView t) {
        t.setText(Prefs.searchHistory().size() + " pencarian tersimpan");
    }

    private void showHistoryDialog(Context c, final TextView histInfo) {
        final java.util.List<String> list = Prefs.searchHistory();
        if (list.isEmpty()) {
            Toast.makeText(c, "Belum ada riwayat pencarian", Toast.LENGTH_SHORT).show();
            return;
        }
        new androidx.appcompat.app.AlertDialog.Builder(c)
                .setTitle("Ketuk satu untuk menghapus")
                .setItems(list.toArray(new String[0]), (d, which) -> {
                    Prefs.removeSearchQuery(list.get(which));
                    refreshHistoryInfo(histInfo);
                })
                .setNegativeButton("Tutup", null)
                .show();
    }

    @Override
    public void onPause() {
        super.onPause();
        if (serverField != null) Keyboard.release(serverField, rootView);
    }

    @Override
    public void onResume() {
        super.onResume();
        if (batteryStatus != null) refreshBatteryStatus(requireContext());
        if (rootView != null) {
            TextView ci = rootView.findViewById(R.id.statusChipInfo);
            if (ci != null) ci.setText(chipInfoText());
        }
        refreshIslandStatus(requireContext());
        refreshLockStatus(requireContext());
        refreshNotifStatus(requireContext());
        if (IslandController.get() != null) IslandController.get().refresh();
    }

    private void refreshNotifStatus(Context c) {
        if (notifStatus == null) return;
        boolean on = androidx.core.app.NotificationManagerCompat.from(c).areNotificationsEnabled();
        notifStatus.setText(on
                ? "Aktif. Kontrol musik muncul di panel notifikasi dan layar kunci."
                : "Notifikasi MATI, jadi kontrol musik tidak muncul di panel notifikasi. Ketuk untuk menyalakan.");
    }

    private void refreshLockStatus(Context c) {
        if (lockStatus == null) return;
        if (!Prefs.lockLyrics()) {
            lockStatus.setText("Mati: layar kunci normal.");
        } else if (!IslandController.hasPermission(c)) {
            lockStatus.setText("Izin \"Tampil di atas aplikasi lain\" belum diberikan.");
        } else {
            lockStatus.setText("Aktif permanen. Selama musik main, setiap layar mati akan menampilkan lirik di layar kunci. Buka kunci dengan geser, PIN, sidik jari, atau wajah.");
        }
    }

    private void refreshIslandStatus(Context c) {
        if (islandStatus == null) return;
        if (!Prefs.island()) {
            islandStatus.setText("Kapsul kecil muncul di atas app lain saat musik main. Ketuk untuk membuka kartu.");
        } else if (!IslandController.hasPermission(c)) {
            islandStatus.setText("Izin \"Tampil di atas aplikasi lain\" belum diberikan.");
        } else {
            islandStatus.setText("Aktif. Tahan lama pada kapsul untuk menyembunyikannya sampai lagu berikutnya.");
        }
    }

    private void setDark(boolean dark) {
        if (dark == Prefs.dark()) return;
        Prefs.setDark(dark);
        AppCompatDelegate.setDefaultNightMode(
                dark ? AppCompatDelegate.MODE_NIGHT_YES : AppCompatDelegate.MODE_NIGHT_NO);
        requireActivity().recreate();
    }

    private boolean ignoringBattery(Context c) {
        PowerManager pm = (PowerManager) c.getSystemService(Context.POWER_SERVICE);
        return pm != null && pm.isIgnoringBatteryOptimizations(c.getPackageName());
    }

    private void refreshBatteryStatus(Context c) {
        batteryStatus.setText(ignoringBattery(c)
                ? "Aktif: musik tetap jalan di latar belakang dan saat layar terkunci."
                : "Belum diizinkan. Ketuk untuk mengizinkan agar musik tidak dihentikan sistem.");
    }

    private void requestBatteryExemption(Context c) {
        try {
            Intent i;
            if (ignoringBattery(c)) {
                i = new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS);
            } else {
                i = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        Uri.parse("package:" + c.getPackageName()));
            }
            startActivity(i);
        } catch (Exception e) {
            Toast.makeText(c, "Buka Pengaturan > Aplikasi > Audionix > Baterai > Tanpa batasan", Toast.LENGTH_LONG).show();
        }
    }

    private void open(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception e) {
            Toast.makeText(requireContext(), "Tidak ada aplikasi untuk membuka tautan", Toast.LENGTH_SHORT).show();
        }
    }
}
