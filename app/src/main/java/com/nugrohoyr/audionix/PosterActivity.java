package com.nugrohoyr.audionix;

import android.animation.ValueAnimator;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ImageDecoder;
import android.graphics.drawable.GradientDrawable;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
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
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;

import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Poster musik. Lagu diambil dari list poster (1 sampai 6, dicentang di PosterSetupActivity).
 * Foto sendiri dipisah otomatis jadi dua lapisan: foto asli di belakang dan objek tanpa latar di depan,
 * sehingga objek menutupi sebagian kartu album. Nama "Audionix" ada di tengah, di belakang objek.
 * Mode Live: video MP4 3 detik. Mode Biasa: satu gambar PNG.
 */
public class PosterActivity extends AppCompatActivity implements SensorEventListener {
    private static final int VIDEO_FPS = 30;
    private static final int VIDEO_SECONDS = 3;

    // {fx, fy, rotasi, rotasiY, rotasiX} per jumlah kartu
    private static final float[][][] SPEC = {
            {},
            {{0.50f, 0.42f, -6f, -14f, 5f}},
            {{0.40f, 0.30f, -8f, -16f, 5f}, {0.72f, 0.64f, 6f, 14f, 4f}},
            {{0.62f, 0.25f, -9f, -16f, 6f}, {0.26f, 0.52f, -6f, 18f, 4f}, {0.74f, 0.68f, 5f, -12f, 4f}},
            {{0.62f, 0.22f, -9f, -16f, 6f}, {0.80f, 0.50f, 5f, -14f, 4f}, {0.24f, 0.52f, -6f, 18f, 4f}, {0.26f, 0.80f, 8f, 20f, 5f}},
            {{0.28f, 0.17f, -7f, 16f, 5f}, {0.74f, 0.14f, 6f, -14f, 4f}, {0.80f, 0.44f, -5f, -14f, 4f},
                    {0.22f, 0.46f, 6f, 16f, 4f}, {0.62f, 0.76f, 7f, -12f, 4f}},
            {{0.27f, 0.15f, -7f, 16f, 5f}, {0.75f, 0.13f, 6f, -14f, 4f}, {0.24f, 0.42f, 5f, 16f, 4f},
                    {0.78f, 0.44f, -5f, -14f, 4f}, {0.27f, 0.73f, 7f, 18f, 5f}, {0.74f, 0.73f, -6f, -12f, 4f}},
    };
    private static final float[] CARD_WIDTH_FACTOR = {0f, 0.60f, 0.56f, 0.52f, 0.50f, 0.44f, 0.42f};

    private PlayerHub hub;
    private FrameLayout posterRoot, cardsLayer, sparkLayer;
    private ImageView bgPhoto, cutoutView;
    private View nameBox;
    private LinearLayout rowOptions, rowActions;
    private final List<View> cards = new ArrayList<>();
    private final List<TextView> sparks = new ArrayList<>();
    private List<Models.Track> tracks = new ArrayList<>();
    private final float[] baseX = new float[6], baseY = new float[6];
    private boolean live = true;
    private boolean nameFront = false;
    private boolean hasCutout = false;
    private Bitmap photoBitmap = null;
    private ValueAnimator animator;
    private SensorManager sensors;
    private float tiltX = 0f, tiltY = 0f;

    private final ActivityResultLauncher<String> photoPicker = registerForActivityResult(
            new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) onPhotoPicked(uri);
            });
    private final ActivityResultLauncher<String> objectPicker = registerForActivityResult(
            new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) onObjectPicked(uri);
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
        cutoutView = findViewById(R.id.cutoutView);
        nameBox = findViewById(R.id.nameBox);
        rowOptions = findViewById(R.id.rowOptions);
        rowActions = findViewById(R.id.rowActions);

        findViewById(R.id.posterScrim).setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x33000000, 0x14000000, 0x8C000000}));

        tracks = PosterStore.checkedTracks();
        if (tracks.isEmpty()) {
            Toast.makeText(this, "Centang minimal 1 lagu di list poster dulu", Toast.LENGTH_LONG).show();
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

        TextView nameChip = Design.chipView(this, nameFront ? "Nama: depan" : "Nama: belakang objek", false);
        nameChip.setOnClickListener(v -> {
            nameFront = !nameFront;
            applyNameOrder();
            buildControls();
        });
        rowOptions.addView(nameChip);

        TextView pick = Design.chipView(this, "Pilih foto (objek otomatis)", false);
        pick.setOnClickListener(v -> photoPicker.launch("image/*"));
        TextView obj = Design.chipView(this, "Objek PNG", false);
        obj.setOnClickListener(v -> objectPicker.launch("image/*"));
        TextView cover = Design.chipView(this, "Latar sampul", false);
        cover.setOnClickListener(v -> resetBackground());
        TextView save = Design.chipView(this,
                live ? "Simpan video " + VIDEO_SECONDS + " detik" : "Simpan gambar", true);
        save.setOnClickListener(v -> export(false));
        TextView share = Design.chipView(this, "Bagikan", true);
        share.setOnClickListener(v -> export(true));
        rowActions.addView(pick);
        rowActions.addView(obj);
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

    /** Urutan lapisan: nama di belakang kartu dan objek (default), atau di paling depan. */
    private void applyNameOrder() {
        ViewGroup parent = (ViewGroup) nameBox.getParent();
        parent.removeView(nameBox);
        if (nameFront) {
            parent.addView(nameBox, parent.indexOfChild(sparkLayer));
        } else {
            parent.addView(nameBox, parent.indexOfChild(findViewById(R.id.posterScrim)) + 1);
        }
    }

    private void applyBackground() {
        if (photoBitmap != null) {
            bgPhoto.setImageBitmap(photoBitmap);
            return;
        }
        String url = tracks.isEmpty() ? "" : tracks.get(0).thumbnail;
        if (!url.isEmpty()) Glide.with(this).load(url).disallowHardwareConfig().centerCrop().into(bgPhoto);
    }

    private void resetBackground() {
        photoBitmap = null;
        hasCutout = false;
        cutoutView.setImageDrawable(null);
        cutoutView.setVisibility(View.GONE);
        applyBackground();
    }

    // ---- foto + pemisahan objek ----
    private Bitmap decode(Uri uri, final int max) {
        try {
            if (Build.VERSION.SDK_INT >= 28) {
                ImageDecoder.Source src = ImageDecoder.createSource(getContentResolver(), uri);
                return ImageDecoder.decodeBitmap(src, (decoder, info, s) -> {
                    decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                    int m = Math.max(info.getSize().getWidth(), info.getSize().getHeight());
                    if (m > max) {
                        float f = max / (float) m;
                        decoder.setTargetSize(Math.round(info.getSize().getWidth() * f),
                                Math.round(info.getSize().getHeight() * f));
                    }
                });
            }
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            try (InputStream in = getContentResolver().openInputStream(uri)) {
                BitmapFactory.decodeStream(in, null, bounds);
            }
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inSampleSize = Math.max(1, Math.max(bounds.outWidth, bounds.outHeight) / max);
            try (InputStream in = getContentResolver().openInputStream(uri)) {
                return BitmapFactory.decodeStream(in, null, o);
            }
        } catch (Exception e) {
            return null;
        }
    }

    private void onPhotoPicked(Uri uri) {
        Bitmap bmp = decode(uri, 1280);
        if (bmp == null) {
            Toast.makeText(this, "Foto tidak bisa dibuka", Toast.LENGTH_SHORT).show();
            return;
        }
        photoBitmap = bmp;
        bgPhoto.setImageBitmap(bmp);
        hasCutout = false;
        cutoutView.setVisibility(View.GONE);
        Toast.makeText(this, "Memisahkan objek dari latar…", Toast.LENGTH_SHORT).show();
        PosterCutout.cut(bmp, (cut, e) -> {
            if (isDestroyed()) return;
            if (e != null || cut == null) {
                Toast.makeText(this, "Gagal memisahkan objek. Pakai \"Objek PNG\" kalau punya hasil potongan sendiri.",
                        Toast.LENGTH_LONG).show();
                return;
            }
            cutoutView.setImageBitmap(cut);
            cutoutView.setVisibility(View.VISIBLE);
            hasCutout = true;
            Toast.makeText(this, "Objek terpisah dan menutupi sebagian kartu", Toast.LENGTH_SHORT).show();
        });
    }

    /** Objek yang sudah dipotong sendiri (PNG transparan) dipakai sebagai lapisan depan. */
    private void onObjectPicked(Uri uri) {
        Bitmap bmp = decode(uri, 1280);
        if (bmp == null) {
            Toast.makeText(this, "Gambar tidak bisa dibuka", Toast.LENGTH_SHORT).show();
            return;
        }
        cutoutView.setImageBitmap(bmp);
        cutoutView.setVisibility(View.VISIBLE);
        hasCutout = true;
    }

    // ---- kartu ----
    private void rebuildCards() {
        stopMotion();
        cardsLayer.removeAllViews();
        sparkLayer.removeAllViews();
        cards.clear();
        sparks.clear();

        final int n = tracks.size();
        for (int i = 0; i < n; i++) {
            View card = LayoutInflater.from(this).inflate(R.layout.view_poster_card, cardsLayer, false);
            Models.Track t = tracks.get(i);
            ((TextView) card.findViewById(R.id.pTitle)).setText(t.title);
            ((TextView) card.findViewById(R.id.pArtist)).setText(t.artist);
            Img.loadRounded((ImageView) card.findViewById(R.id.pArt), t.thumbnail, 14);
            ProgressBar pr = card.findViewById(R.id.pProg);
            pr.setProgressTintList(android.content.res.ColorStateList.valueOf(Color.WHITE));
            pr.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(0x55FFFFFF));
            Models.Track cur = hub.currentTrack();
            boolean isCur = cur != null && cur.videoId.equals(t.videoId) && hub.duration() > 0;
            pr.setProgress(isCur ? (int) (hub.position() * 1000 / hub.duration()) : 220 + (i * 170) % 520);
            Design.glassSimple(card, 26);
            card.setElevation(0);
            card.setCameraDistance(9000f * getResources().getDisplayMetrics().density);
            cardsLayer.addView(card, new FrameLayout.LayoutParams(1, ViewGroup.LayoutParams.WRAP_CONTENT));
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
                if (cardsLayer.getWidth() == 0) return;
                cardsLayer.getViewTreeObserver().removeOnGlobalLayoutListener(this);
                sizeCards();
            }
        });
    }

    /** Lebar kartu menyesuaikan jumlah kartu; setelah itu tinggi diukur dan kartu ditempatkan. */
    private void sizeCards() {
        int w = cardsLayer.getWidth();
        int n = cards.size();
        int cardW = Math.round(w * CARD_WIDTH_FACTOR[Math.min(n, 6)]);
        int pad = Design.dp(this, 24);
        for (View c : cards) {
            ViewGroup.LayoutParams lp = c.getLayoutParams();
            lp.width = cardW;
            c.setLayoutParams(lp);
            ViewGroup.LayoutParams ap = c.findViewById(R.id.pArt).getLayoutParams();
            ap.height = cardW - pad;
            c.findViewById(R.id.pArt).setLayoutParams(ap);
        }
        cardsLayer.getViewTreeObserver().addOnGlobalLayoutListener(new ViewTreeObserver.OnGlobalLayoutListener() {
            @Override
            public void onGlobalLayout() {
                if (cards.isEmpty() || cards.get(0).getHeight() == 0) return;
                cardsLayer.getViewTreeObserver().removeOnGlobalLayoutListener(this);
                placeCards();
                applyMotion();
            }
        });
    }

    private void placeCards() {
        float w = cardsLayer.getWidth(), h = cardsLayer.getHeight();
        int n = cards.size();
        float[][] spec = SPEC[Math.min(n, 6)];
        for (int i = 0; i < n; i++) {
            View c = cards.get(i);
            baseX[i] = spec[i][0] * w - c.getWidth() / 2f;
            baseY[i] = spec[i][1] * h - c.getHeight() / 2f;
            c.setPivotX(c.getWidth() / 2f);
            c.setPivotY(c.getHeight() / 2f);
            applyCardTransform(i, 0f);
        }
        float[][] sp = {{0.86f, 0.10f}, {0.50f, 0.16f}, {0.10f, 0.66f}, {0.88f, 0.58f}, {0.16f, 0.30f}};
        for (int i = 0; i < sparks.size(); i++) {
            sparks.get(i).setX(sp[i][0] * w);
            sparks.get(i).setY(sp[i][1] * h);
        }
        applyNameOrder();
    }

    private void applyCardTransform(int i, float t) {
        int n = cards.size();
        float[] s = SPEC[Math.min(n, 6)][i];
        View c = cards.get(i);
        float dp = getResources().getDisplayMetrics().density;
        float depth = (n - i) / (float) n;
        float dx = live ? (float) Math.sin(t + i * 1.3) * 5 * dp + tiltX * 22 * dp * depth : 0f;
        float dy = live ? (float) Math.cos(t + i * 0.9) * 7 * dp + tiltY * 16 * dp * depth : 0f;
        c.setTranslationX(baseX[i] + dx);
        c.setTranslationY(baseY[i] + dy);
        c.setRotation(s[2] + (live ? (float) Math.sin(t + i) * 1.2f : 0f));
        c.setRotationY(s[3] + (live ? (float) Math.sin(t + i) * 3f + tiltX * 7f : 0f));
        c.setRotationX(s[4] + (live ? (float) Math.cos(t + i) * 2f - tiltY * 5f : 0f));
    }

    /** Foto dan objek bergerak bersama (satu gambar), kartu bergerak lebih jauh: efek kedalaman. */
    private void applyBackdropMotion(boolean motion) {
        float dp = getResources().getDisplayMetrics().density;
        float scale = motion ? 1.1f : 1f;
        float tx = motion ? -tiltX * 10 * dp : 0f;
        bgPhoto.setScaleX(scale);
        bgPhoto.setScaleY(scale);
        bgPhoto.setTranslationX(tx);
        cutoutView.setScaleX(scale);
        cutoutView.setScaleY(scale);
        cutoutView.setTranslationX(tx);
    }

    private void applySparks(float t) {
        for (int i = 0; i < sparks.size(); i++) {
            float p = (float) (0.5 + 0.5 * Math.sin(t * 2 + i * 1.7));
            sparks.get(i).setAlpha(0.25f + 0.75f * p);
            sparks.get(i).setScaleX(0.8f + 0.5f * p);
            sparks.get(i).setScaleY(0.8f + 0.5f * p);
        }
    }

    private void applyMotion() {
        stopMotion();
        if (cards.isEmpty()) return;
        if (!live) {
            tiltX = 0f;
            tiltY = 0f;
            for (int i = 0; i < cards.size(); i++) applyCardTransform(i, 0f);
            applyBackdropMotion(false);
            for (TextView s : sparks) {
                s.setAlpha(0.9f);
                s.setScaleX(1f);
                s.setScaleY(1f);
            }
            return;
        }
        applyBackdropMotion(true);
        Sensor acc = sensors == null ? null : sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        if (acc != null) sensors.registerListener(this, acc, SensorManager.SENSOR_DELAY_GAME);

        animator = ValueAnimator.ofFloat(0f, (float) (Math.PI * 2));
        animator.setDuration(7000);
        animator.setRepeatCount(ValueAnimator.INFINITE);
        animator.setInterpolator(new LinearInterpolator());
        animator.addUpdateListener(a -> {
            float t = (float) a.getAnimatedValue();
            for (int i = 0; i < cards.size(); i++) applyCardTransform(i, t);
            applyBackdropMotion(true);
            applySparks(t);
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
        if (!cards.isEmpty() && live && animator == null && cards.get(0).getHeight() > 0) applyMotion();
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

    // ---- ekspor gambar ----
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
        if (live) {
            exportVideo(share);
            return;
        }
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

    // ---- ekspor video 3 detik (mode Live) ----
    private static int even(float v) {
        int i = Math.round(v);
        return i % 2 == 0 ? i : i - 1;
    }

    private void exportVideo(final boolean share) {
        if (Build.VERSION.SDK_INT < 29) {
            Toast.makeText(this, "Simpan video butuh Android 10 atau lebih baru. Gunakan rekam layar.",
                    Toast.LENGTH_LONG).show();
            return;
        }
        stopMotion();
        final int w = posterRoot.getWidth(), h = posterRoot.getHeight();
        final float scale = Math.min(1f, 1280f / Math.max(w, h));
        final int vw = even(w * scale), vh = even(h * scale);
        final int total = VIDEO_FPS * VIDEO_SECONDS;

        final Uri uri;
        final PosterVideoEncoder encoder;
        try {
            ContentValues cv = new ContentValues();
            cv.put(MediaStore.Video.Media.DISPLAY_NAME, "Audionix_poster_" + System.currentTimeMillis() + ".mp4");
            cv.put(MediaStore.Video.Media.MIME_TYPE, "video/mp4");
            cv.put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/Audionix");
            cv.put(MediaStore.Video.Media.IS_PENDING, 1);
            uri = getContentResolver().insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, cv);
            if (uri == null) throw new IllegalStateException("Galeri menolak berkas baru");
            ParcelFileDescriptor pfd = getContentResolver().openFileDescriptor(uri, "w");
            if (pfd == null) throw new IllegalStateException("Tidak bisa menulis berkas");
            encoder = new PosterVideoEncoder(vw, vh, VIDEO_FPS, pfd);
        } catch (Exception e) {
            Toast.makeText(this, "Gagal memulai render video: " + e.getMessage(), Toast.LENGTH_LONG).show();
            applyMotion();
            return;
        }

        final AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Merender video " + VIDEO_SECONDS + " detik")
                .setMessage("Frame 0/" + total)
                .setCancelable(false)
                .show();
        final Bitmap frame = Bitmap.createBitmap(vw, vh, Bitmap.Config.ARGB_8888);
        final Canvas fc = new Canvas(frame);
        final android.os.Handler handler = new android.os.Handler(android.os.Looper.getMainLooper());

        handler.post(new Runnable() {
            int k = 0;

            @Override
            public void run() {
                try {
                    // satu putaran penuh gerak = tepat durasi video, jadi video bisa diulang mulus
                    float t = (float) (Math.PI * 2 * k / total);
                    tiltX = 0.5f * (float) Math.sin(t);
                    tiltY = 0.3f * (float) Math.cos(t);
                    for (int i = 0; i < cards.size(); i++) applyCardTransform(i, t);
                    applyBackdropMotion(true);
                    applySparks(t);

                    frame.eraseColor(Color.BLACK);
                    fc.save();
                    fc.scale(vw / (float) w, vh / (float) h);
                    posterRoot.draw(fc);
                    fc.restore();
                    encoder.writeFrame(frame);

                    k++;
                    if (k < total) {
                        dialog.setMessage("Frame " + k + "/" + total);
                        handler.post(this);
                    } else {
                        encoder.finish();
                        ContentValues done = new ContentValues();
                        done.put(MediaStore.Video.Media.IS_PENDING, 0);
                        getContentResolver().update(uri, done, null, null);
                        dialog.dismiss();
                        tiltX = 0f;
                        tiltY = 0f;
                        applyMotion();
                        if (share) {
                            Intent i = new Intent(Intent.ACTION_SEND);
                            i.setType("video/mp4");
                            i.putExtra(Intent.EXTRA_STREAM, uri);
                            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                            startActivity(Intent.createChooser(i, "Bagikan video poster"));
                        } else {
                            Toast.makeText(PosterActivity.this,
                                    "Video " + VIDEO_SECONDS + " detik disimpan di Galeri (Movies/Audionix)",
                                    Toast.LENGTH_LONG).show();
                        }
                    }
                } catch (Exception e) {
                    encoder.abort();
                    getContentResolver().delete(uri, null, null);
                    dialog.dismiss();
                    applyMotion();
                    Toast.makeText(PosterActivity.this, "Gagal merender video: " + e.getMessage(),
                            Toast.LENGTH_LONG).show();
                }
            }
        });
    }
}
