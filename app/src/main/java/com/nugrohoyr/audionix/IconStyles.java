package com.nugrohoyr.audionix;

import android.content.ComponentName;
import android.content.Context;
import android.content.pm.PackageManager;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

/** Ganti ikon launcher lewat activity-alias (Bawaan, Malam, Kaca, Emas, dan lain-lain). */
public final class IconStyles {
    private IconStyles() {}

    public static final String[] IDS = {"default", "night", "glass", "gold", "forest", "ocean", "sunset", "mono"};
    private static final String[] CLASSES = {"IconDefault", "IconNight", "IconGlass", "IconGold",
            "IconForest", "IconOcean", "IconSunset", "IconMono"};
    private static final String[] LABELS = {"Bawaan", "Malam", "Kaca", "Emas", "Hutan", "Samudra", "Senja", "Mono"};
    private static final int[] PREVIEW = {R.drawable.preview_style_default, R.drawable.preview_style_night,
            R.drawable.preview_style_glass, R.drawable.preview_style_gold, R.drawable.preview_style_forest,
            R.drawable.preview_style_ocean, R.drawable.preview_style_sunset, R.drawable.preview_style_mono};

    public static String label(String id) {
        for (int i = 0; i < IDS.length; i++) if (IDS[i].equals(id)) return LABELS[i];
        return LABELS[0];
    }

    public static void apply(Context c, String id) {
        PackageManager pm = c.getPackageManager();
        for (int i = 0; i < IDS.length; i++) {
            ComponentName cn = new ComponentName(c.getPackageName(), "com.nugrohoyr.audionix." + CLASSES[i]);
            int state = IDS[i].equals(id) ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                    : PackageManager.COMPONENT_ENABLED_STATE_DISABLED;
            pm.setComponentEnabledSetting(cn, state, PackageManager.DONT_KILL_APP);
        }
        Prefs.setIconStyle(id);
    }

    /** Dialog pemilih gaya ikon (grid 4 kolom). */
    public static void showPicker(final Context c, final Runnable onDone) {
        final String[] chosen = {Prefs.iconStyle()};
        final GridLayout grid = new GridLayout(c);
        grid.setColumnCount(4);
        int pad = Design.dp(c, 12);
        grid.setPadding(pad, pad, pad, 0);
        final View[] cells = new View[IDS.length];

        for (int i = 0; i < IDS.length; i++) {
            final int idx = i;
            LinearLayout cell = new LinearLayout(c);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER_HORIZONTAL);
            int p = Design.dp(c, 6);
            cell.setPadding(p, p, p, p);
            ImageView iv = new ImageView(c);
            iv.setImageResource(PREVIEW[i]);
            cell.addView(iv, new LinearLayout.LayoutParams(Design.dp(c, 56), Design.dp(c, 56)));
            TextView tv = new TextView(c);
            tv.setText(LABELS[i]);
            tv.setTextSize(11.5f);
            tv.setGravity(Gravity.CENTER);
            tv.setTextColor(c.getResources().getColor(R.color.ax_text, null));
            cell.addView(tv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = Design.dp(c, 76);
            lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
            grid.addView(cell, lp);
            cells[i] = cell;
            cell.setOnClickListener(v -> {
                chosen[0] = IDS[idx];
                mark(c, cells, chosen[0]);
            });
        }
        mark(c, cells, chosen[0]);

        new AlertDialog.Builder(c)
                .setTitle("Gaya ikon aplikasi")
                .setView(grid)
                .setMessage("Ikon baru bisa muncul beberapa detik kemudian.")
                .setNegativeButton("Batal", null)
                .setPositiveButton("Oke", (d, w) -> {
                    apply(c, chosen[0]);
                    Toast.makeText(c, "Ikon diganti: " + label(chosen[0]), Toast.LENGTH_SHORT).show();
                    if (onDone != null) onDone.run();
                })
                .show();
    }

    private static void mark(Context c, View[] cells, String id) {
        Design.Tokens t = Design.tokens(c);
        for (int i = 0; i < cells.length; i++) {
            boolean on = IDS[i].equals(id);
            android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
            g.setCornerRadius(Design.dp(c, 14));
            if (on) {
                g.setColor((t.primary & 0x00FFFFFF) | 0x26000000);
                g.setStroke(Design.dp(c, 2), t.primary);
            } else {
                g.setColor(android.graphics.Color.TRANSPARENT);
            }
            cells[i].setBackground(g);
        }
    }
}
