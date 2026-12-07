package com.nugrohoyr.audionix;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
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
        public int bg, surface, high, border, primary, onPrimary, container, onContainer;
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
            t.onContainer = Color.parseColor("#CFE9FF");
        } else {
            t.primary = Color.parseColor("#0B6FC9");
            t.onPrimary = Color.parseColor("#FFFFFF");
            t.container = Color.parseColor("#D3E9FF");
            t.onContainer = Color.parseColor("#001E36");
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
        if (isCrystal()) {
            a.getWindow().getDecorView().setBackground(crystalBackdrop(a, t));
        } else {
            a.getWindow().getDecorView().setBackgroundColor(t.bg);
        }
        a.getWindow().setStatusBarColor(t.bg);
        a.getWindow().setNavigationBarColor(t.bg);
        WindowInsetsControllerCompat c =
                WindowCompat.getInsetsController(a.getWindow(), a.getWindow().getDecorView());
        c.setAppearanceLightStatusBars(!Prefs.dark());
        c.setAppearanceLightNavigationBars(!Prefs.dark());
    }

    public static boolean isCrystal() {
        return "crystal".equals(Prefs.design());
    }

    private static GradientDrawable blob(int color, float cx, float cy, float radiusPx) {
        GradientDrawable g = new GradientDrawable();
        g.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        g.setGradientCenter(cx, cy);
        g.setGradientRadius(radiusPx);
        g.setColors(new int[]{color, color & 0x00FFFFFF});
        return g;
    }

    /** Latar Crystal: warna logo (biru dan oranye) samar di sudut, supaya kaca punya sesuatu untuk "dibiaskan". */
    private static LayerDrawable crystalBackdrop(Context c, Tokens t) {
        float r = c.getResources().getDisplayMetrics().widthPixels * 0.95f;
        boolean dark = Prefs.dark();
        int blue = Color.parseColor(dark ? "#5A1AA3FF" : "#451AA3FF");
        int orange = Color.parseColor(dark ? "#4DFF9F1C" : "#3DFF9F1C");
        int blueTop = Color.parseColor(dark ? "#331AA3FF" : "#261AA3FF");
        return new LayerDrawable(new android.graphics.drawable.Drawable[]{
                new ColorDrawable(t.bg),
                blob(blueTop, 0.95f, 0.02f, r * 0.8f),
                blob(blue, 0.05f, 0.97f, r),
                blob(orange, 0.97f, 0.93f, r)});
    }

    /** Kaca Crystal: isi tembus, kilau atas, tepi terang, bayangan lembut. */
    public static void glass(View v, float radiusDp) {
        if (Prefs.glassBlur() && GlassDrawable.attach(v, radiusDp)) return;
        glassSimple(v, radiusDp);
    }

    /** Ruang kosong di bawah daftar agar tidak tertutup dock kaca yang melayang. */
    public static void dockPad(View v) {
        if (!isCrystal()) return;
        int inset = dp(v.getContext(), 172);
        View target = v;
        if (v instanceof android.widget.ScrollView && ((android.widget.ScrollView) v).getChildCount() > 0) {
            target = ((android.widget.ScrollView) v).getChildAt(0);
        }
        target.setPadding(target.getPaddingLeft(), target.getPaddingTop(), target.getPaddingRight(),
                target.getPaddingBottom() + inset);
        if (target instanceof ViewGroup) ((ViewGroup) target).setClipToPadding(false);
    }

    /** Kaca sederhana tanpa blur (cadangan, atau untuk poster). */
    public static void glassSimple(View v, float radiusDp) {
        Context c = v.getContext();
        boolean dark = Prefs.dark();
        float r = dp(c, radiusDp);

        GradientDrawable base = new GradientDrawable();
        base.setColor(Color.parseColor(dark ? "#8C121620" : "#A6FFFFFF"));
        base.setCornerRadius(r);

        GradientDrawable sheen = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.parseColor(dark ? "#3DFFFFFF" : "#8CFFFFFF"),
                        Color.parseColor(dark ? "#05FFFFFF" : "#14FFFFFF")});
        sheen.setCornerRadius(r);

        GradientDrawable rim = new GradientDrawable();
        rim.setColor(Color.TRANSPARENT);
        rim.setCornerRadius(r);
        rim.setStroke(Math.max(1, dp(c, 1)), Color.parseColor(dark ? "#6BFFFFFF" : "#E6FFFFFF"));

        v.setBackground(new LayerDrawable(new android.graphics.drawable.Drawable[]{base, sheen, rim}));
        ViewCompat.setElevation(v, dp(c, 10));
    }

    /** Gelembung "lensa" di belakang tab aktif (Crystal). */
    public static void lens(View v) {
        Context c = v.getContext();
        boolean dark = Prefs.dark();
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.parseColor(dark ? "#52FFFFFF" : "#CCFFFFFF"),
                        Color.parseColor(dark ? "#1AFFFFFF" : "#66FFFFFF")});
        g.setCornerRadius(dp(c, 999));
        g.setStroke(Math.max(1, dp(c, 1)), Color.parseColor(dark ? "#80FFFFFF" : "#FFFFFFFF"));
        v.setBackground(g);
    }

    /** Pil tonal Material 3 di belakang ikon tab aktif (desain datar). */
    public static void tonalPill(View v, boolean active) {
        Context c = v.getContext();
        if (!active) {
            v.setBackground(null);
            return;
        }
        GradientDrawable g = new GradientDrawable();
        g.setColor(tokens(c).container);
        g.setCornerRadius(dp(c, 999));
        v.setBackground(g);
    }

    /** Lingkaran tonal untuk tombol ikon di header. */
    public static void tonalCircle(View v) {
        Context c = v.getContext();
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        int p = tokens(c).primary;
        g.setColor((p & 0x00FFFFFF) | 0x24000000);
        v.setBackground(g);
    }

    /** Tombol ikon bulat di header Now Playing: kaca (Crystal) atau permukaan sesuai desain. */
    public static void iconButton(View v) {
        if (isCrystal()) glass(v, 22);
        else card(v, true);
    }

    /** Pil tab: aktif = wadah tonal, tidak aktif = transparan. */
    public static void tabPill(TextView v, boolean active) {
        Context c = v.getContext();
        Tokens t = tokens(c);
        v.setBackground(null);
        if (active) {
            GradientDrawable g = new GradientDrawable();
            g.setColor(t.container);
            g.setCornerRadius(dp(c, Prefs.design().equals("neo") ? 4 : 999));
            v.setBackground(g);
        }
        int col = active ? t.onContainer : c.getResources().getColor(R.color.ax_text2, null);
        v.setTextColor(col);
        for (android.graphics.drawable.Drawable d : v.getCompoundDrawablesRelative()) {
            if (d != null) d.setTint(col);
        }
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
