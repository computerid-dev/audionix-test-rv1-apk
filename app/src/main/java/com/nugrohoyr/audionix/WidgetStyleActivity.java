package com.nugrohoyr.audionix;

import android.appwidget.AppWidgetManager;
import android.content.Intent;
import android.os.Bundle;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

/** Memilih gaya widget (kaca, gelap, terang, warna cover) saat widget ditambahkan atau diatur ulang. */
public class WidgetStyleActivity extends AppCompatActivity {
    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        final int widgetId = getIntent().getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,
                AppWidgetManager.INVALID_APPWIDGET_ID);
        setResult(RESULT_CANCELED);
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish();
            return;
        }
        int current = 0;
        for (int i = 0; i < MusicWidget.STYLE_IDS.length; i++) {
            if (MusicWidget.STYLE_IDS[i].equals(Prefs.widgetStyle(widgetId))) current = i;
        }
        new AlertDialog.Builder(this)
                .setTitle("Gaya widget")
                .setSingleChoiceItems(MusicWidget.STYLE_LABELS, current, (d, which) -> {
                    Prefs.setWidgetStyle(widgetId, MusicWidget.STYLE_IDS[which]);
                    Intent result = new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId);
                    setResult(RESULT_OK, result);
                    MusicWidget.pushAll(this);
                    d.dismiss();
                })
                .setNegativeButton("Batal", (d, w) -> finish())
                .setOnDismissListener(d -> finish())
                .show();
    }
}
