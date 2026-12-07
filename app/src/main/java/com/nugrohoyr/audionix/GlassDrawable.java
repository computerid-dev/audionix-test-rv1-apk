package com.nugrohoyr.audionix;

import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.ViewCompat;

/**
 * Latar kaca cair: latar buram sungguhan (dari {@link GlassBackdrop}), sedikit diperbesar seperti
 * lensa, warna dipertajam, lalu kilau atas dan tepi terang di atasnya.
 */
public final class GlassDrawable extends Drawable {
    public static Activity activityOf(Context c) {
        while (c instanceof ContextWrapper) {
            if (c instanceof Activity) return (Activity) c;
            c = ((ContextWrapper) c).getBaseContext();
        }
        return null;
    }

    /** Pasang sebagai latar view. @return false kalau tidak ada Activity (pakai tampilan sederhana). */
    public static boolean attach(View host, float radiusDp) {
        Activity a = activityOf(host.getContext());
        if (a == null) return false;
        GlassBackdrop backdrop = GlassBackdrop.of(a);
        host.setBackground(new GlassDrawable(host, backdrop, Design.dp(host.getContext(), radiusDp)));
        backdrop.register(host);
        ViewCompat.setElevation(host, Design.dp(host.getContext(), 8));
        return true;
    }

    private final View host;
    private final GlassBackdrop backdrop;
    private final float radius;
    private final boolean dark = Prefs.dark();
    private final Paint bmpPaint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    private final Paint tint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sheen = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path clip = new Path();
    private final RectF rect = new RectF();
    private final Rect src = new Rect();
    private final int[] loc = new int[2];

    private GlassDrawable(View host, GlassBackdrop backdrop, float radius) {
        this.host = host;
        this.backdrop = backdrop;
        this.radius = radius;

        ColorMatrix cm = new ColorMatrix();
        cm.setSaturation(dark ? 1.5f : 1.35f);
        float b = dark ? 1.12f : 1.04f;
        ColorMatrix scale = new ColorMatrix(new float[]{b, 0, 0, 0, 0, 0, b, 0, 0, 0, 0, 0, b, 0, 0, 0, 0, 0, 1, 0});
        cm.postConcat(scale);
        bmpPaint.setColorFilter(new ColorMatrixColorFilter(cm));

        tint.setColor(dark ? Color.parseColor("#4D0E1220") : Color.parseColor("#5CFFFFFF"));
        rim.setStyle(Paint.Style.STROKE);
        rim.setStrokeWidth(Math.max(1f, host.getResources().getDisplayMetrics().density * 1.2f));
        rim.setColor(dark ? Color.parseColor("#73FFFFFF") : Color.parseColor("#F2FFFFFF"));
    }

    @Override
    protected void onBoundsChange(Rect bounds) {
        super.onBoundsChange(bounds);
        rect.set(bounds);
        float r = Math.min(radius, Math.min(bounds.width(), bounds.height()) / 2f);
        clip.reset();
        clip.addRoundRect(rect, r, r, Path.Direction.CW);
        sheen.setShader(new LinearGradient(0, bounds.top, 0, bounds.bottom,
                new int[]{dark ? Color.parseColor("#47FFFFFF") : Color.parseColor("#99FFFFFF"),
                        dark ? Color.parseColor("#0DFFFFFF") : Color.parseColor("#1AFFFFFF"),
                        dark ? Color.parseColor("#1FFFFFFF") : Color.parseColor("#33FFFFFF")},
                new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
    }

    @Override
    public void draw(@NonNull Canvas c) {
        if (GlassBackdrop.capturing) return;
        Rect b = getBounds();
        if (b.isEmpty()) return;
        float r = Math.min(radius, Math.min(b.width(), b.height()) / 2f);

        c.save();
        c.clipPath(clip);

        Bitmap bm = backdrop.bitmap();
        if (bm != null) {
            host.getLocationInWindow(loc);
            float sx = bm.getWidth() / (float) backdrop.windowWidth();
            float sy = bm.getHeight() / (float) backdrop.windowHeight();
            float l = loc[0] * sx, t = loc[1] * sy;
            float rr = (loc[0] + b.width()) * sx, bb = (loc[1] + b.height()) * sy;
            // Perbesar sedikit di tengah, seperti lensa
            float cx = (l + rr) / 2f, cy = (t + bb) / 2f;
            float hw = (rr - l) / 2f * 0.94f, hh = (bb - t) / 2f * 0.94f;
            src.set(Math.max(0, Math.round(cx - hw)), Math.max(0, Math.round(cy - hh)),
                    Math.min(bm.getWidth(), Math.round(cx + hw)), Math.min(bm.getHeight(), Math.round(cy + hh)));
            if (src.width() > 0 && src.height() > 0) c.drawBitmap(bm, src, rect, bmpPaint);
        }
        c.drawRect(rect, tint);
        c.drawRect(rect, sheen);
        c.restore();

        RectF edge = new RectF(rect);
        float half = rim.getStrokeWidth() / 2f;
        edge.inset(half, half);
        c.drawRoundRect(edge, r, r, rim);
    }

    @Override
    public void setAlpha(int alpha) {
    }

    @Override
    public void setColorFilter(@Nullable ColorFilter colorFilter) {
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }

    @Override
    public void getOutline(@NonNull android.graphics.Outline outline) {
        Rect b = getBounds();
        outline.setRoundRect(b, Math.min(radius, Math.min(b.width(), b.height()) / 2f));
        outline.setAlpha(0.6f);
    }
}
