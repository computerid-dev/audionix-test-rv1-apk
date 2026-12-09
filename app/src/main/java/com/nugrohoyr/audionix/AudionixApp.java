package com.nugrohoyr.audionix;

import android.app.Application;

import androidx.appcompat.app.AppCompatDelegate;

import org.schabi.newpipe.extractor.NewPipe;
import org.schabi.newpipe.extractor.localization.Localization;

public class AudionixApp extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        Prefs.init(this);
        PlaylistStore.init(this);
        Downloads.init(this);
        StatsStore.init(this);
        PosterStore.init(this);
        IslandController.init(this);
        LockScreenController.init(this);
        AppCompatDelegate.setDefaultNightMode(
                Prefs.dark() ? AppCompatDelegate.MODE_NIGHT_YES : AppCompatDelegate.MODE_NIGHT_NO);
        try {
            NewPipe.init(AxDownloader.get(), new Localization("en", "US"));
        } catch (Throwable ignored) {
            // resolver akan gagal dengan pesan jelas saat dipakai
        }
    }
}
