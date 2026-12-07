package com.nugrohoyr.audionix;

import android.animation.ValueAnimator;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;

import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Poster musik: kartu pemutar kaca miring di atas foto. Mode "Live" bergerak halus (melayang dan
 * mengikuti kemiringan HP), mode "Biasa" gambar diam. Hasilnya bisa disimpan atau dibagikan sebagai PNG.
 */
public class PosterActivity extends AppCompatActivity implements SensorEventListener {
    // {fx, fy, rotasi, rotasiY, rotasiX} per jumlah kartu
    private static final float[][][] SPEC = {
            {},
            {{0.50f, 0.40f, -6f, -14f, 5f}},
            {{0.40f, 0.30f, -8f, -16f, 5f}, {0.72f, 0.64f, 6f, 14f, 4f}},
            {{0.62f, 0.25f, -9f, -16f, 6f}, {0.26f, 0.52f, -6f, 18f, 4f}, {0.74f, 0.68f, 5f, -12f, 4f}},
            {{0.62f, 0.22f, -9f, -16f, 6f}, {0.80f, 0.50f, 5f, -14f, 4f}, {0.24f, 0.52f, -6f, 18f, 4f}, {0.26f, 0.80f, 8f, 20f, 5f}},
    };

    private PlayerHub hub;
    private FrameLayout posterRoot, cardsLayer, sparkLayer;
    private ImageView bgPhoto;
    private LinearLayout rowOptions, rowActions;
    private final List<View> cards = new ArrayList<>();
    private final List<TextView> sparks = new ArrayList<>();
    private float[] baseX = new float[4], baseY = new float[4];
    private int count = 3;
    private boolean live = true;
    private Uri photo = null;
    private ValueAnimator animator;
    private SensorManager sensors;
    private float tiltX = 0f, tiltY = 0f;

    private final ActivityResultLauncher<String> picker = registerForActivityResult(
            new ActivityResultContracts.GetContent(), uri -> {
                if (uri == null) return;
                photo = uri;
                applyBackground();
            });

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Design.window(this);
        getWindow().setStatusBarColor(Color.BLACK);
        setContentView(R.layout.activity_poster);
        hub = PlayerHub.get(this);
        sensors = (SensorManager) getSystemService(Context.SENSOR_SERVICE);

        posterRoot = findViewById(R.id.posterRoot);
        cardsLayer = findViewById(R.id.cardsLayer);
        sparkLayer = findViewById(R.id.sparkLayer);
        bgPhoto = findViewById(R.id.bgPhoto);
        rowOptions = findViewById(R.id.rowOptions);
        rowActions = findViewById(R.id.rowActions);

        findViewById(R.id.posterScrim).setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x33000000, 0x14000000, 0x99000000}));

        if (!hub.hasTrack()) {
            Toast.makeText(this, "Putar sebuah lagu dulu untuk membuat poster", Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        buildControls();
        applyBackground();
        rebuildCards();
    }

    private void buildControls() {
        rowOptions.removeAllViews();
        rowActions.removeAllViews();

        TextView modeLive = Design.chipView(this, "Live", live);
        TextView modeStatic = Design.chipView(this, "Biasa", !live);
        modeLive.setOnClickListener(v -> setLive(true));
        modeStatic.setOnClickListener(v -> setLive(false));
        rowOptions.addView(modeLive);
        rowOptions.addView(modeStatic);
        for (int n = 1; n <= 4; n++) {
            final int nn = n;
            TextView chip = Design.chipView(this, n + " kartu", n == count);
            chip.setOnClickListener(v -> {
                count = nn;
                buildControls();
                rebuildCards();
            });
            rowOptions.addView(chip);
        }

        TextView pick = Design.chipView(this, "Pilih foto", false);
        pick.setOnClickListener(v -> picker.launch("image/*"));
        TextView cover = Design.chipView(this, "Latar sampul", false);
        cover.setOnClickListener(v -> {
            photo = null;
            applyBackground();
        });
        TextView save = Design.chipView(this, "Simpan gambar", true);
        save.setOnClickListener(v -> export(false));
        TextView share = Design.chipView(this, "Bagikan", true);
        share.setOnClickListener(v -> export(true));
        rowActions.addView(pick);
        rowActions.addView(cover);
        rowActions.addView(save);
        rowActions.addView(share);
    }

    private void setLive(boolean on) {
        if (live == on) return;
        live = on;
        buildControls();
        applyMotion();
    }

    private void applyBackground() {
        Models.Track cur = hub.currentTrack();
        String url = photo != null ? photo.toString() : (cur == null ? "" : cur.thumbnail);
        if (url.isEmpty()) return;
        Glide.with(this).load(photo != null ? photo : (Object) url).disallowHardwareConfig()
                .centerCrop().into(bgPhoto);
    }

    private List<Models.Track> pickTracks(int n) {
        List<Models.Track> out = new ArrayList<>();
        Models.Track cur = hub.currentTrack();
        if (cur != null) out.add(cur);
        List<Models.Track> q = hub.queue();
        for (int i = hub.currentIndex() + 1; i < q.size() && out.size() < n; i++) addUnique(out, q.get(i));
        for (Models.Track t : Prefs.liked()) {
            if (out.size() >= n) break;
            addUnique(out, t);
        }
        for (Models.Track t : Prefs.history()) {
            if (out.size() >= n) break;
            addUnique(out, t);
        }
        return out;
    }

    private static void addUnique(List<Models.Track> list, Models.Track t) {
        for (Models.Track e : list) if (e.videoId.equals(t.videoId)) return;
        list.add(t);
    }

    private void rebuildCards() {
        stopMotion();
        cardsLayer.removeAllViews();
        sparkLayer.removeAllViews();
        cards.clear();
        sparks.clear();

        final List<Models.Track> tracks = pickTracks(count);
        final int n = tracks.size();
        if (n == 0) return;

        for (int i = 0; i < n; i++) {
            View card = LayoutInflater.from(this).inflate(R.layout.view_poster_card, cardsLayer, false);
            Models.Track t = tracks.get(i);
            ((TextView) card.findViewById(R.id.pTitle)).setText(t.title);
            ((TextView) card.findViewById(R.id.pArtist)).setText(t.artist);
            Img.loadRounded((ImageView) card.findViewById(R.id.pArt), t.thumbnail, 14);
            ProgressBar pr = card.findViewById(R.id.pProg);
            pr.setProgressTintList(android.content.res.ColorStateList.valueOf(Color.WHITE));
            pr.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(0x55FFFFFF));
            long d = hub.duration();
            pr.setProgress(i == 0 && d > 0 ? (int) (hub.position() * 1000 / d) : 250 + (i * 170) % 500);
            Design.glassSimple(card, 26);
            card.setElevation(0);
            card.setCameraDistance(9000f * getResources().getDisplayMetrics().density);
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(Design.dp(this, 210),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            cardsLayer.addView(card, lp);
            cards.add(card);
        }
        String[] glyphs = {"✦", "✦", "✧", "✦", "✧"};
        for (int i = 0; i < 5; i++) {
            TextView s = new TextView(this);
            s.setText(glyphs[i]);
            s.setTextColor(Color.WHITE);
            s.setTextSize(i % 2 == 0 ? 30 : 20);
            s.setAlpha(0.9f);
            sparkLayer.addView(s, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            sparks.add(s);
        }

        cardsLayer.getViewTreeObserver().addOnGlobalLayoutListener(new ViewTreeObserver.OnGlobalLayoutListener() {
            @Override
            public void onGlobalLayout() {
                if (cardsLayer.getWidth() == 0 || cards.get(0).getHeight() == 0) return;
                cardsLayer.getViewTreeObserver().removeOnGlobalLayoutListener(this);
                placeCards();
                applyMotion();
            }
        });
    }

    private void placeCards() {
        float w = cardsLayer.getWidth(), h = cardsLayer.getHeight();
        int n = cards.size();
        float[][] spec = SPEC[Math.min(n, 4)];
        for (int i = 0; i < n; i++) {
            View c = cards.get(i);
            baseX[i] = spec[i][0] * w - c.getWidth() / 2f;
            baseY[i] = spec[i][1] * h - c.getHeight() / 2f;
            c.setPivotX(c.getWidth() / 2f);
            c.setPivotY(c.getHeight() / 2f);
            applyCardTransform(i, 0f);
        }
        // Kilau di sekitar sudut kartu
        float[][] sp = {{0.86f, 0.12f}, {0.50f, 0.18f}, {0.12f, 0.70f}, {0.88f, 0.60f}, {0.18f, 0.32f}};
        for (int i = 0; i < sparks.size(); i++) {
            sparks.get(i).setX(sp[i][0] * w);
            sparks.get(i).setY(sp[i][1] * h);
        }
    }

    private void applyCardTransform(int i, float t) {
        int n = cards.size();
        float[] s = SPEC[Math.min(n, 4)][i];
        View c = cards.get(i);
        float dp = getResources().getDisplayMetrics().density;
        float depth = (n - i) / (float) n; // kartu depan bergeser lebih jauh
        float dx = live ? (float) Math.sin(t + i * 1.3) * 5 * dp + tiltX * 22 * dp * depth : 0f;
        float dy = live ? (float) Math.cos(t + i * 0.9) * 7 * dp + tiltY * 16 * dp * depth : 0f;
        c.setTranslationX(baseX[i] + dx);
        c.setTranslationY(baseY[i] + dy);
        c.setRotation(s[2] + (live ? (float) Math.sin(t * 0.7 + i) * 1.2f : 0f));
        c.setRotationY(s[3] + (live ? (float) Math.sin(t + i) * 3f + tiltX * 7f : 0f));
        c.setRotationX(s[4] + (live ? (float) Math.cos(t + i) * 2f - tiltY * 5f : 0f));
    }

    private void applyMotion() {
        stopMotion();
        if (cards.isEmpty()) return;
        if (!live) {
            for (int i = 0; i < cards.size(); i++) applyCardTransform(i, 0f);
            bgPhoto.setScaleX(1f);
            bgPhoto.setScaleY(1f);
            bgPhoto.setTranslationX(0f);
            for (TextView s : sparks) s.setAlpha(0.9f);
            return;
        }
        bgPhoto.setScaleX(1.1f);
        bgPhoto.setScaleY(1.1f);
        Sensor acc = sensors == null ? null : sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        if (acc != null) sensors.registerListener(this, acc, SensorManager.SENSOR_DELAY_GAME);

        animator = ValueAnimator.ofFloat(0f, (float) (Math.PI * 2));
        animator.setDuration(7000);
        animator.setRepeatCount(ValueAnimator.INFINITE);
        animator.setInterpolator(new LinearInterpolator());
        animator.addUpdateListener(a -> {
            float t = (float) a.getAnimatedValue();
            for (int i = 0; i < cards.size(); i++) applyCardTransform(i, t);
            bgPhoto.setTranslationX(-tiltX * 10 * getResources().getDisplayMetrics().density);
            for (int i = 0; i < sparks.size(); i++) {
                float p = (float) (0.5 + 0.5 * Math.sin(t * 2 + i * 1.7));
                sparks.get(i).setAlpha(0.25f + 0.75f * p);
                sparks.get(i).setScaleX(0.8f + 0.5f * p);
                sparks.get(i).setScaleY(0.8f + 0.5f * p);
            }
        });
        animator.start();
    }

    private void stopMotion() {
        if (animator != null) {
            animator.cancel();
            animator = null;
        }
        if (sensors != null) sensors.unregisterListener(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!cards.isEmpty() && live && animator == null) applyMotion();
    }

    @Override
    protected void onPause() {
        stopMotion();
        super.onPause();
    }

    @Override
    public void onSensorChanged(SensorEvent ev) {
        float tx = Math.max(-1f, Math.min(1f, -ev.values[0] / 6f));
        float ty = Math.max(-1f, Math.min(1f, (6.5f - ev.values[1]) / 4f));
        tiltX += (tx - tiltX) * 0.12f;
        tiltY += (ty - tiltY) * 0.12f;
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {
    }

    // ---- ekspor ----
    private Bitmap render() {
        int w = posterRoot.getWidth(), h = posterRoot.getHeight();
        float scale = Math.min(2f, 2400f / Math.max(w, h));
        Bitmap bmp = Bitmap.createBitmap((int) (w * scale), (int) (h * scale), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        c.scale(scale, scale);
        posterRoot.draw(c);
        return bmp;
    }

    private Uri saveToGallery(Bitmap bmp) {
        if (Build.VERSION.SDK_INT < 29) {
            Toast.makeText(this, "Simpan gambar butuh Android 10 atau lebih baru. Gunakan tangkapan layar.",
                    Toast.LENGTH_LONG).show();
            return null;
        }
        try {
            ContentValues cv = new ContentValues();
            cv.put(MediaStore.Images.Media.DISPLAY_NAME, "Audionix_poster_" + System.currentTimeMillis() + ".png");
            cv.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
            cv.put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Audionix");
            Uri uri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv);
            if (uri == null) return null;
            try (OutputStream os = getContentResolver().openOutputStream(uri)) {
                if (os == null) return null;
                bmp.compress(Bitmap.CompressFormat.PNG, 100, os);
            }
            return uri;
        } catch (Exception e) {
            Toast.makeText(this, "Gagal menyimpan: " + e.getMessage(), Toast.LENGTH_LONG).show();
            return null;
        }
    }

    private void export(boolean share) {
        if (cards.isEmpty()) return;
        Uri uri = saveToGallery(render());
        if (uri == null) return;
        if (!share) {
            Toast.makeText(this, "Poster disimpan di Galeri (Pictures/Audionix)", Toast.LENGTH_LONG).show();
            return;
        }
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("image/png");
        i.putExtra(Intent.EXTRA_STREAM, uri);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivity(Intent.createChooser(i, "Bagikan poster"));
    }
}
