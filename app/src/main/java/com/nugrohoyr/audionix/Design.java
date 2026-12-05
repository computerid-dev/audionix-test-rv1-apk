package com.nugrohoyr.audionix;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;

/**
 * Empat gaya desain, ukurannya mengikuti versi web:
 * neo (Neo Brutalism), crystal, glass (Glassmorphism), neu (Neumorphism).
 * Teks mengikuti tema siang/malam, sedangkan permukaan digambar dari token di sini.
 */
public final class Design {
    private Design() {}

    public static final class Tokens {
        public int bg, surface, high, border, primary, onPrimary, container;
    }

    public static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    public static Tokens tokens(Context c) {
        Tokens t = new Tokens();
        boolean dark = Prefs.dark();
        boolean black = dark && Prefs.pureBlack();
        String d = Prefs.design();

        switch (d) {
            case "crystal":
                if (!dark) set(t, "#F7F8FC", "#FFFFFF", "#EDF0F7", "#14152A3C");
                else if (black) set(t, "#000000", "#060608", "#0F0F13", "#14FFFFFF");
                else set(t, "#050609", "#0D0E12", "#15161B", "#12FFFFFF");
                break;
            case "glass":
                if (!dark) set(t, "#DCE5F4", "#94FFFFFF", "#C2FFFFFF", "#CCFFFFFF");
                else if (black) set(t, "#000000", "#9E0C0C10", "#B8141418", "#1AFFFFFF");
                else set(t, "#04060D", "#9E101422", "#B8181E32", "#1AFFFFFF");
                break;
            case "neu":
                if (!dark) set(t, "#E3E8F0", "#E3E8F0", "#D8DEE9", "#00000000");
                else if (black) set(t, "#030304", "#030304", "#000000", "#00000000");
                else set(t, "#0B0C10", "#0B0C10", "#07080B", "#00000000");
                break;
            default: // neo
                if (!dark) set(t, "#F3EFE4", "#FFFFFF", "#EAE4D2", "#111111");
                else if (black) set(t, "#000000", "#070707", "#101010", "#E9E6DE");
                else set(t, "#060606", "#0E0E0E", "#171717", "#E9E6DE");
                break;
        }

        if (dark) {
            t.primary = Color.parseColor("#5CBBFF");
            t.onPrimary = Color.parseColor("#00263F");
            t.container = Color.parseColor("#0A4F85");
        } else {
            t.primary = Color.parseColor("#0B6FC9");
            t.onPrimary = Color.parseColor("#FFFFFF");
            t.container = Color.parseColor("#D3E9FF");
        }
        return t;
    }

    private static void set(Tokens t, String bg, String surface, String high, String border) {
        t.bg = Color.parseColor(bg);
        t.surface = Color.parseColor(surface);
        t.high = Color.parseColor(high);
        t.border = Color.parseColor(border);
    }

    private static float cardRadius() {
        switch (Prefs.design()) {
            case "crystal": return 22;
            case "glass": return 24;
            case "neu": return 26;
            default: return 4;
        }
    }

    /** Latar jendela + warna bar sistem. */
    public static void window(Activity a) {
        Tokens t = tokens(a);
        a.getWindow().getDecorView().setBackgroundColor(t.bg);
        a.getWindow().setStatusBarColor(t.bg);
        a.getWindow().setNavigationBarColor(t.bg);
        WindowInsetsControllerCompat c =
                WindowCompat.getInsetsController(a.getWindow(), a.getWindow().getDecorView());
        c.setAppearanceLightStatusBars(!Prefs.dark());
        c.setAppearanceLightNavigationBars(!Prefs.dark());
    }

    /** Permukaan kartu sesuai desain aktif. */
    public static void card(View v, boolean high) {
        Context c = v.getContext();
        Tokens t = tokens(c);
        String d = Prefs.design();
        GradientDrawable g = new GradientDrawable();
        g.setColor(high ? t.high : t.surface);
        g.setCornerRadius(dp(c, cardRadius()));
        int stroke = d.equals("neo") ? dp(c, 2) : d.equals("neu") ? 0 : dp(c, 1);
        if (stroke > 0) g.setStroke(stroke, t.border);
        v.setBackground(g);
        ViewCompat.setElevation(v, d.equals("neu") ? dp(c, 5) : 0);
    }

    /** Latar chip: aktif = warna utama, tidak aktif = permukaan. */
    public static void chip(TextView v, boolean active) {
        Context c = v.getContext();
        Tokens t = tokens(c);
        String d = Prefs.design();
        GradientDrawable g = new GradientDrawable();
        g.setColor(active ? t.primary : t.surface);
        g.setCornerRadius(dp(c, d.equals("neo") ? 3 : 999));
        if (!active) {
            int stroke = d.equals("neo") ? dp(c, 2) : d.equals("neu") ? 0 : dp(c, 1);
            if (stroke > 0) g.setStroke(stroke, t.border);
        }
        v.setBackground(g);
        v.setTextColor(active ? t.onPrimary : c.getResources().getColor(R.color.ax_text, null));
    }

    public static TextView chipView(Context c, String label, boolean active) {
        TextView tv = new TextView(c);
        tv.setText(label);
        tv.setTextSize(13);
        tv.setTypeface(tv.getTypeface(), android.graphics.Typeface.BOLD);
        tv.setGravity(Gravity.CENTER);
        int h = dp(c, 14);
        tv.setPadding(h, 0, h, 0);
        LinearLayout.LayoutParams lp =
                new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(c, 36));
        lp.rightMargin = dp(c, 8);
        tv.setLayoutParams(lp);
        chip(tv, active);
        return tv;
    }
}
