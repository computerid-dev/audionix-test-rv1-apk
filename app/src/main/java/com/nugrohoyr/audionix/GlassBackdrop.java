package com.nugrohoyr.audionix;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewTreeObserver;

import java.util.ArrayList;
import java.util.List;
import java.util.WeakHashMap;

/**
 * Menangkap isi jendela (diperkecil) lalu memburamkannya, supaya permukaan kaca bisa menampilkan
 * latar yang benar-benar buram di belakangnya (backdrop blur). Satu tangkapan dipakai bersama
 * oleh semua permukaan kaca di satu Activity. Tangkapan diulang hanya saat isi layar berubah.
 */
public final class GlassBackdrop {
    private static final int SCALE = 8;
    private static final WeakHashMap<Activity, GlassBackdrop> CACHE = new WeakHashMap<>();

    /** true selama menangkap: permukaan kaca tidak menggambar diri sendiri (cegah rekursi). */
    static volatile boolean capturing = false;

    public static synchronized GlassBackdrop of(Activity a) {
        GlassBackdrop b = CACHE.get(a);
        if (b == null) {
            b = new GlassBackdrop(a);
            CACHE.put(a, b);
        }
        return b;
    }

    private final Activity activity;
    private final View decor;
    private final List<View> hosts = new ArrayList<>();
    private Bitmap bmp;
    private Canvas canvas;
    private int[] px;
    private int[] tmp;
    private int lastHash = 0;
    private boolean listening = false;
    private int decorW = 1, decorH = 1;

    private final ViewTreeObserver.OnPreDrawListener preDraw = () -> {
        if (!hosts.isEmpty() && capture()) {
            for (View h : hosts) h.invalidate();
        }
        return true;
    };

    private GlassBackdrop(Activity a) {
        activity = a;
        decor = a.getWindow().getDecorView();
    }

    public void register(final View host) {
        if (!hosts.contains(host)) hosts.add(host);
        if (!listening) {
            decor.getViewTreeObserver().addOnPreDrawListener(preDraw);
            listening = true;
        }
        host.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override
            public void onViewAttachedToWindow(View v) {
            }

            @Override
            public void onViewDetachedFromWindow(View v) {
                hosts.remove(host);
                if (hosts.isEmpty() && listening && decor.getViewTreeObserver().isAlive()) {
                    decor.getViewTreeObserver().removeOnPreDrawListener(preDraw);
                    listening = false;
                }
            }
        });
        host.post(() -> {
            if (capture()) host.invalidate();
        });
    }

    public Bitmap bitmap() {
        return bmp;
    }

    public int windowWidth() {
        return decorW;
    }

    public int windowHeight() {
        return decorH;
    }

    /** @return true bila isi tangkapan berubah dibanding sebelumnya */
    private boolean capture() {
        int w = decor.getWidth();
        int h = decor.getHeight();
        if (w <= 0 || h <= 0) return false;
        decorW = w;
        decorH = h;
        int sw = Math.max(1, w / SCALE);
        int sh = Math.max(1, h / SCALE);
        if (bmp == null || bmp.getWidth() != sw || bmp.getHeight() != sh) {
            bmp = Bitmap.createBitmap(sw, sh, Bitmap.Config.ARGB_8888);
            canvas = new Canvas(bmp);
            px = new int[sw * sh];
            tmp = new int[sw * sh];
            lastHash = 0;
        }
        bmp.eraseColor(0xFF000000);
        canvas.save();
        canvas.scale((float) sw / w, (float) sh / h);
        capturing = true;
        try {
            decor.draw(canvas);
        } catch (Throwable ignored) {
            // gambar tertentu tidak bisa digambar ke kanvas software: lewati
        } finally {
            capturing = false;
            canvas.restore();
        }
        bmp.getPixels(px, 0, sw, 0, 0, sw, sh);
        boxBlur(px, tmp, sw, sh, 3);
        boxBlur(px, tmp, sw, sh, 3);
        bmp.setPixels(px, 0, sw, 0, 0, sw, sh);

        int hash = 17;
        for (int i = 0; i < px.length; i += 11) hash = hash * 31 + px[i];
        boolean changed = hash != lastHash;
        lastHash = hash;
        return changed;
    }

    /** Box blur horizontal lalu vertikal dengan jumlah berjalan. */
    private static void boxBlur(int[] src, int[] tmp, int w, int h, int r) {
        int div = r * 2 + 1;
        for (int y = 0; y < h; y++) {
            int row = y * w;
            int rs = 0, gs = 0, bs = 0;
            for (int i = -r; i <= r; i++) {
                int p = src[row + clamp(i, w - 1)];
                rs += (p >> 16) & 0xFF;
                gs += (p >> 8) & 0xFF;
                bs += p & 0xFF;
            }
            for (int x = 0; x < w; x++) {
                tmp[row + x] = 0xFF000000 | ((rs / div) << 16) | ((gs / div) << 8) | (bs / div);
                int add = src[row + clamp(x + r + 1, w - 1)];
                int sub = src[row + clamp(x - r, w - 1)];
                rs += ((add >> 16) & 0xFF) - ((sub >> 16) & 0xFF);
                gs += ((add >> 8) & 0xFF) - ((sub >> 8) & 0xFF);
                bs += (add & 0xFF) - (sub & 0xFF);
            }
        }
        for (int x = 0; x < w; x++) {
            int rs = 0, gs = 0, bs = 0;
            for (int i = -r; i <= r; i++) {
                int p = tmp[clamp(i, h - 1) * w + x];
                rs += (p >> 16) & 0xFF;
                gs += (p >> 8) & 0xFF;
                bs += p & 0xFF;
            }
            for (int y = 0; y < h; y++) {
                src[y * w + x] = 0xFF000000 | ((rs / div) << 16) | ((gs / div) << 8) | (bs / div);
                int add = tmp[clamp(y + r + 1, h - 1) * w + x];
                int sub = tmp[clamp(y - r, h - 1) * w + x];
                rs += ((add >> 16) & 0xFF) - ((sub >> 16) & 0xFF);
                gs += ((add >> 8) & 0xFF) - ((sub >> 8) & 0xFF);
                bs += (add & 0xFF) - (sub & 0xFF);
            }
        }
    }

    private static int clamp(int v, int max) {
        return v < 0 ? 0 : Math.min(v, max);
    }
}
