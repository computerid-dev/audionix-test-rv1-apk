package com.nugrohoyr.audionix;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;

import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.segmentation.Segmentation;
import com.google.mlkit.vision.segmentation.SegmentationMask;
import com.google.mlkit.vision.segmentation.Segmenter;
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions;

import java.nio.FloatBuffer;

/**
 * Memisahkan objek (orang) dari latar foto memakai ML Kit Selfie Segmentation (offline).
 * Hasilnya bitmap transparan seukuran masukan, jadi bisa ditumpuk persis di atas foto aslinya.
 * Model dilatih untuk orang; karakter game atau ilustrasi bisa kurang rapi.
 */
public final class PosterCutout {
    public interface Callback {
        void onDone(Bitmap cutout, Exception error);
    }

    private static Segmenter segmenter;

    private PosterCutout() {}

    private static Bitmap scaleDown(Bitmap src, int max) {
        int m = Math.max(src.getWidth(), src.getHeight());
        if (m <= max) return src;
        float f = max / (float) m;
        return Bitmap.createScaledBitmap(src, Math.round(src.getWidth() * f), Math.round(src.getHeight() * f), true);
    }

    /** @param photo foto asli; bitmap hasil punya rasio sama (maks 960 px) sehingga sejajar dengan foto. */
    public static void cut(Bitmap photo, final Callback cb) {
        try {
            if (segmenter == null) {
                SelfieSegmenterOptions options = new SelfieSegmenterOptions.Builder()
                        .setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE)
                        .enableRawSizeMask()
                        .build();
                segmenter = Segmentation.getClient(options);
            }
            final Bitmap work = scaleDown(photo, 960);
            InputImage image = InputImage.fromBitmap(work, 0);
            segmenter.process(image)
                    .addOnSuccessListener(mask -> {
                        try {
                            cb.onDone(apply(work, mask), null);
                        } catch (Exception e) {
                            cb.onDone(null, e);
                        }
                    })
                    .addOnFailureListener(e -> cb.onDone(null, e));
        } catch (Throwable t) {
            cb.onDone(null, new Exception(t));
        }
    }

    private static float smooth(float c) {
        float x = Math.max(0f, Math.min(1f, (c - 0.35f) / 0.4f));
        return x * x * (3f - 2f * x);
    }

    private static Bitmap apply(Bitmap work, SegmentationMask mask) {
        int mw = mask.getWidth(), mh = mask.getHeight();
        FloatBuffer fb = mask.getBuffer().asFloatBuffer();
        int[] px = new int[mw * mh];
        for (int i = 0; i < px.length; i++) {
            int a = (int) (smooth(fb.get()) * 255f);
            px[i] = (a << 24) | 0x00FFFFFF;
        }
        Bitmap maskBmp = Bitmap.createBitmap(mw, mh, Bitmap.Config.ARGB_8888);
        maskBmp.setPixels(px, 0, mw, 0, 0, mw, mh);

        Bitmap out = Bitmap.createBitmap(work.getWidth(), work.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        c.drawBitmap(work, 0, 0, null);
        Paint p = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
        p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
        c.drawBitmap(maskBmp, null, new Rect(0, 0, work.getWidth(), work.getHeight()), p);
        return out;
    }
}
