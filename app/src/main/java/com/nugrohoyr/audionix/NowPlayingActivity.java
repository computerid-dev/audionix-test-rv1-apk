package com.nugrohoyr.audionix;

import android.app.PictureInPictureParams;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.RenderEffect;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Rational;
import android.view.View;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;

import java.util.Locale;

/** Layar Now Playing: tab Playing, Lirik, Antrean, mengikuti versi web. */
public class NowPlayingActivity extends AppCompatActivity implements PlayerHub.Listener, Downloads.Listener {
    private static final int TAB_PLAYING = 0, TAB_LYRICS = 1, TAB_QUEUE = 2;
    private static final String[] HEADER = {"SEDANG DIPUTAR", "LIRIK SINKRON", "BERIKUTNYA"};
    private static final float[] SPEEDS = {0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f};
    private static final int[] SLEEP_MINUTES = {5, 15, 30, 45, 60};

    private PlayerHub hub;
    private AudioManager audio;

    private ImageView art, bgArt, btnPlay, btnLike, btnRepeat, btnShuffle, btnMute, pipArt;
    private TextView title, artist, tCur, tDur, lyricsEmpty, headerLabel, btnSleep, btnSpeed, btnRadio;
    private TextView btnAddPlaylist, btnDownload, btnLockScreen, btnPoster;
    private TextView pipTitle, pipLine, aodTitle, aodArtist;
    private TextView[] tabs;
    private View pagePlayer, pageLyrics, pageQueue, mainBox, pipBox, aodBox;
    private SeekBar seek, volSeek;
    private EditText queueFilter;
    private RecyclerView lyricsList, queueList;
    private LinearLayoutManager lyricsLm;
    private final LyricsAdapter lyricsAdapter = new LyricsAdapter();
    private QueueAdapter queueAdapter;

    private int tab = TAB_PLAYING;
    private boolean dragging = false;
    private boolean inPip = false;
    private int lastVolume = 5;
    private String lyricsFor = "";
    private String artFor = "";
    private Models.Lyrics lyrics;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            updateProgress();
            handler.postDelayed(this, 400);
        }
    };

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Design.window(this);
        setContentView(R.layout.activity_now_playing);
        hub = PlayerHub.get(this);
        audio = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        Design.Tokens t = Design.tokens(this);

        bgArt = findViewById(R.id.bgArt);
        art = findViewById(R.id.art);
        title = findViewById(R.id.title);
        artist = findViewById(R.id.artist);
        tCur = findViewById(R.id.tCur);
        tDur = findViewById(R.id.tDur);
        seek = findViewById(R.id.seek);
        volSeek = findViewById(R.id.volSeek);
        btnPlay = findViewById(R.id.btnPlay);
        btnLike = findViewById(R.id.btnLike);
        btnRepeat = findViewById(R.id.btnRepeat);
        btnShuffle = findViewById(R.id.btnShuffle);
        btnMute = findViewById(R.id.btnMute);
        btnSleep = findViewById(R.id.btnSleep);
        btnSpeed = findViewById(R.id.btnSpeed);
        btnRadio = findViewById(R.id.btnRadio);
        btnAddPlaylist = findViewById(R.id.btnAddPlaylist);
        btnDownload = findViewById(R.id.btnDownload);
        btnLockScreen = findViewById(R.id.btnLockScreen);
        btnPoster = findViewById(R.id.btnPoster);
        headerLabel = findViewById(R.id.headerLabel);
        lyricsEmpty = findViewById(R.id.lyricsEmpty);
        lyricsList = findViewById(R.id.lyrics);
        queueList = findViewById(R.id.queueList);
        queueFilter = findViewById(R.id.queueFilter);
        pagePlayer = findViewById(R.id.pagePlayer);
        pageLyrics = findViewById(R.id.pageLyrics);
        pageQueue = findViewById(R.id.pageQueue);
        mainBox = findViewById(R.id.mainBox);
        pipBox = findViewById(R.id.pipBox);
        pipArt = findViewById(R.id.pipArt);
        pipTitle = findViewById(R.id.pipTitle);
        pipLine = findViewById(R.id.pipLine);
        aodBox = findViewById(R.id.aodBox);
        aodTitle = findViewById(R.id.aodTitle);
        aodArtist = findViewById(R.id.aodArtist);
        tabs = new TextView[]{findViewById(R.id.tabPlaying), findViewById(R.id.tabLyrics), findViewById(R.id.tabQueue)};

        // Latar: sampul diburam + scrim ke warna latar
        View scrim = findViewById(R.id.bgScrim);
        scrim.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{(t.bg & 0x00FFFFFF) | 0x33000000, (t.bg & 0x00FFFFFF) | 0xE6000000, t.bg}));
        if (Build.VERSION.SDK_INT >= 31) {
            bgArt.setRenderEffect(RenderEffect.createBlurEffect(70f, 70f, Shader.TileMode.CLAMP));
        } else {
            bgArt.setAlpha(0.3f);
        }

        // Tombol header bergaya desain aktif
        for (int id : new int[]{R.id.btnClose, R.id.btnAod, R.id.btnPip}) Design.iconButton(findViewById(id));
        Design.card(btnLike, true);
        Design.card(btnPlay, true);
        for (TextView chip : new TextView[]{btnRadio, btnSleep, btnSpeed, btnAddPlaylist, btnDownload, btnLockScreen, btnPoster}) {
            Design.card(chip, false);
            chip.setTextColor(getResources().getColor(R.color.ax_text, null));
        }
        Design.card(queueFilter, false);
        btnRadio.setTextColor(getResources().getColor(R.color.ax_text, null));
        btnSleep.setTextColor(getResources().getColor(R.color.ax_text, null));
        btnSpeed.setTextColor(getResources().getColor(R.color.ax_text, null));
        tintChipIcons(t.primary);

        Img.loadRounded(art, "", 0);
        lyricsLm = new LinearLayoutManager(this);
        lyricsList.setLayoutManager(lyricsLm);
        lyricsList.setAdapter(lyricsAdapter);
        queueList.setLayoutManager(new LinearLayoutManager(this));
        queueAdapter = new QueueAdapter(new QueueAdapter.Actions() {
            @Override
            public void onPlay(int index) {
                hub.jumpTo(index);
            }

            @Override
            public void onRemove(int index) {
                hub.removeAt(index);
            }

            @Override
            public void onMove(int from, int to) {
                hub.move(from, to);
            }
        });
        queueList.setAdapter(queueAdapter);
        queueFilter.setOnEditorActionListener((tv, actionId, ev) -> {
            if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_DONE) {
                Keyboard.release(queueFilter, mainBox);
                return true;
            }
            return false;
        });
        queueFilter.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {
                renderQueue();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        for (int i = 0; i < tabs.length; i++) {
            final int idx = i;
            tabs[i].setOnClickListener(v -> {
                if (idx == TAB_LYRICS && hub.currentIsOffline()) {
                    Toast.makeText(this, "Mode offline: lirik dimatikan", Toast.LENGTH_SHORT).show();
                    return;
                }
                showTab(idx);
            });
        }

        findViewById(R.id.btnClose).setOnClickListener(v -> finish());
        findViewById(R.id.btnPip).setOnClickListener(v -> enterPip());
        findViewById(R.id.btnAod).setOnClickListener(v -> setAod(true));
        aodBox.setOnClickListener(v -> setAod(false));

        btnPlay.setOnClickListener(v -> hub.togglePlay());
        findViewById(R.id.btnNext).setOnClickListener(v -> hub.next());
        findViewById(R.id.btnPrev).setOnClickListener(v -> hub.previous());
        findViewById(R.id.btnRewind).setOnClickListener(v -> hub.seekBy(-10_000));
        findViewById(R.id.btnForward).setOnClickListener(v -> hub.seekBy(10_000));
        btnRepeat.setOnClickListener(v -> showRepeatDialog());
        btnShuffle.setOnClickListener(v -> hub.toggleShuffle());
        btnRadio.setOnClickListener(v -> hub.startRadio());
        btnLockScreen.setOnClickListener(v -> startActivity(new Intent(this, LockLyricsActivity.class)));
        btnPoster.setOnClickListener(v -> {
            Models.Track cur = hub.currentTrack();
            if (cur != null) Dialogs.addToPoster(this, cur);
        });
        btnAddPlaylist.setOnClickListener(v -> {
            Models.Track cur = hub.currentTrack();
            if (cur != null) Dialogs.pickPlaylist(this, cur);
        });
        btnDownload.setOnClickListener(v -> {
            final Models.Track cur = hub.currentTrack();
            if (cur == null) return;
            if (Downloads.isDownloaded(cur.videoId)) {
                new AlertDialog.Builder(this)
                        .setTitle("Hapus unduhan?")
                        .setMessage(cur.title)
                        .setPositiveButton("Hapus", (d, w) -> Downloads.remove(cur.videoId))
                        .setNegativeButton("Batal", null)
                        .show();
            } else if (Downloads.progress(cur.videoId) == -2) {
                Downloads.enqueue(this, cur);
                Toast.makeText(this, "Mulai mengunduh…", Toast.LENGTH_SHORT).show();
            }
        });
        btnSleep.setOnClickListener(v -> showSleepDialog());
        btnSpeed.setOnClickListener(v -> showSpeedDialog());
        btnLike.setOnClickListener(v -> {
            Models.Track cur = hub.currentTrack();
            if (cur == null) return;
            boolean now = Prefs.toggleLike(cur);
            btnLike.setImageResource(now ? R.drawable.ic_heart : R.drawable.ic_heart_outline);
            btnLike.setColorFilter(now ? Design.tokens(this).primary : getResources().getColor(R.color.ax_text, null));
        });

        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int progress, boolean fromUser) {
                if (fromUser) tCur.setText(fmt(progress));
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {
                dragging = true;
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
                dragging = false;
                hub.seekTo(s.getProgress());
            }
        });

        // Volume sistem (aliran musik)
        volSeek.setMax(audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
        volSeek.setProgress(audio.getStreamVolume(AudioManager.STREAM_MUSIC));
        volSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int progress, boolean fromUser) {
                if (!fromUser) return;
                audio.setStreamVolume(AudioManager.STREAM_MUSIC, progress, 0);
                if (progress > 0) lastVolume = progress;
                updateMuteIcon();
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
            }
        });
        btnMute.setOnClickListener(v -> {
            int cur = audio.getStreamVolume(AudioManager.STREAM_MUSIC);
            int target = cur == 0 ? Math.max(1, lastVolume) : 0;
            if (cur > 0) lastVolume = cur;
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0);
            volSeek.setProgress(target);
            updateMuteIcon();
        });

        showTab(TAB_PLAYING);
    }

    private void tintChipIcons(int color) {
        for (TextView chip : new TextView[]{btnRadio, btnSleep, btnSpeed, btnAddPlaylist, btnDownload, btnLockScreen, btnPoster}) {
            for (android.graphics.drawable.Drawable d : chip.getCompoundDrawablesRelative()) {
                if (d != null) d.setTint(color);
            }
        }
    }

    private void showTab(int idx) {
        tab = idx;
        pagePlayer.setVisibility(idx == TAB_PLAYING ? View.VISIBLE : View.GONE);
        pageLyrics.setVisibility(idx == TAB_LYRICS ? View.VISIBLE : View.GONE);
        pageQueue.setVisibility(idx == TAB_QUEUE ? View.VISIBLE : View.GONE);
        headerLabel.setText(HEADER[idx]);
        for (int i = 0; i < tabs.length; i++) Design.tabPill(tabs[i], i == idx);
        if (idx == TAB_QUEUE) renderQueue();
    }

    private void renderQueue() {
        if (queueAdapter == null) return;
        queueAdapter.set(hub.queue(), hub.currentIndex(), queueFilter.getText().toString());
        findViewById(R.id.queueEmpty).setVisibility(queueAdapter.getItemCount() == 0 ? View.VISIBLE : View.GONE);
    }

    private void showSleepDialog() {
        String[] items = new String[SLEEP_MINUTES.length + 3];
        for (int i = 0; i < SLEEP_MINUTES.length; i++) items[i] = SLEEP_MINUTES[i] + " menit";
        items[SLEEP_MINUTES.length] = "Akhir lagu ini";
        items[SLEEP_MINUTES.length + 1] = "Matikan sleep timer";
        items[SLEEP_MINUTES.length + 2] = "Mode tidur (layar malam)";
        new AlertDialog.Builder(this)
                .setTitle("Sleep timer")
                .setItems(items, (d, which) -> {
                    if (which < SLEEP_MINUTES.length) hub.setSleepMinutes(SLEEP_MINUTES[which]);
                    else if (which == SLEEP_MINUTES.length) hub.setSleepEndOfTrack();
                    else if (which == SLEEP_MINUTES.length + 1) hub.clearSleep();
                    else startActivity(new android.content.Intent(this, SleepModeActivity.class));
                })
                .show();
    }

    private void showRepeatDialog() {
        final String[] items = {
                "Off (ikuti antrean)",
                "Ulangi playlist",
                "1× (ulangi lagu ini sekali, lalu lanjut)",
                "Hanya lagu ini (ulangi terus)"};
        new AlertDialog.Builder(this)
                .setTitle("Ulangi")
                .setSingleChoiceItems(items, hub.repeatState(), (d, which) -> {
                    hub.setRepeat(which);
                    d.dismiss();
                })
                .setNegativeButton("Tutup", null)
                .show();
    }

    private void showSpeedDialog() {
        String[] items = new String[SPEEDS.length];
        for (int i = 0; i < SPEEDS.length; i++) items[i] = fmtSpeed(SPEEDS[i]);
        new AlertDialog.Builder(this)
                .setTitle("Kecepatan putar")
                .setItems(items, (d, which) -> hub.setSpeed(SPEEDS[which]))
                .show();
    }

    private static String fmtSpeed(float s) {
        return (s == (int) s ? String.valueOf((int) s) : String.valueOf(s)) + "x";
    }

    // ---- Video mengambang (Picture-in-Picture) ----
    private void enterPip() {
        if (Build.VERSION.SDK_INT < 26) {
            Toast.makeText(this, "Video mengambang butuh Android 8 atau lebih baru", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            PictureInPictureParams params = new PictureInPictureParams.Builder()
                    .setAspectRatio(new Rational(16, 9)).build();
            enterPictureInPictureMode(params);
        } catch (Exception e) {
            Toast.makeText(this, "Video mengambang tidak tersedia: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onUserLeaveHint() {
        super.onUserLeaveHint();
        if (Prefs.autoPopout() && hub.isPlaying() && !aodBox.isShown()) enterPip();
    }

    @Override
    public void onPictureInPictureModeChanged(boolean isInPictureInPictureMode, Configuration newConfig) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig);
        inPip = isInPictureInPictureMode;
        mainBox.setVisibility(inPip ? View.GONE : View.VISIBLE);
        pipBox.setVisibility(inPip ? View.VISIBLE : View.GONE);
        if (inPip) updateProgress();
    }

    // ---- Layar ambient (Always-On) ----
    private void setAod(boolean on) {
        aodBox.setVisibility(on ? View.VISIBLE : View.GONE);
        if (on) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    @Override
    public void onBackPressed() {
        if (aodBox.getVisibility() == View.VISIBLE) {
            setAod(false);
            return;
        }
        super.onBackPressed();
    }

    @Override
    protected void onStart() {
        super.onStart();
        hub.addListener(this);
        Downloads.addListener(this);
        handler.post(tick);
        onPlayerChanged();
    }

    @Override
    protected void onStop() {
        Keyboard.release(queueFilter, mainBox);
        Downloads.removeListener(this);
        hub.removeListener(this);
        handler.removeCallbacks(tick);
        super.onStop();
    }

    @Override
    public void onDownloadsChanged() {
        updateDownloadButton();
    }

    private void updateDownloadButton() {
        Models.Track cur = hub.currentTrack();
        if (cur == null) return;
        int p = Downloads.progress(cur.videoId);
        boolean done = Downloads.isDownloaded(cur.videoId);
        btnDownload.setText(done ? "Diunduh" : p == -2 ? "Unduh" : p < 0 ? "Antre" : p + "%");
        btnDownload.setCompoundDrawablesRelativeWithIntrinsicBounds(
                done ? R.drawable.ic_check_circle : R.drawable.ic_download, 0, 0, 0);
        int color = Design.tokens(this).primary;
        for (android.graphics.drawable.Drawable d : btnDownload.getCompoundDrawablesRelative()) {
            if (d != null) d.setTint(color);
        }
        btnDownload.setTextColor(done || p > -2 ? color : getResources().getColor(R.color.ax_text, null));
    }

    private void updateMuteIcon() {
        boolean muted = audio.getStreamVolume(AudioManager.STREAM_MUSIC) == 0;
        btnMute.setImageResource(muted ? R.drawable.ic_volume_off : R.drawable.ic_volume);
    }

    @Override
    public void onPlayerChanged() {
        Models.Track tr = hub.currentTrack();
        if (tr == null) return;
        Design.Tokens tk = Design.tokens(this);
        int normal = getResources().getColor(R.color.ax_text, null);

        title.setText(tr.title);
        artist.setText(tr.artist);
        pipTitle.setText(tr.title);
        aodTitle.setText(tr.title);
        aodArtist.setText(tr.artist);

        if (!tr.thumbnail.equals(artFor)) {
            artFor = tr.thumbnail;
            Img.loadRounded(art, tr.thumbnail, Prefs.design().equals("neo") ? 6 : 26);
            Img.loadRounded(pipArt, tr.thumbnail, 8);
            if (!tr.thumbnail.isEmpty()) Glide.with(this).load(tr.thumbnail).disallowHardwareConfig().centerCrop().into(bgArt);
        }

        btnPlay.setImageResource(hub.isPlaying() ? R.drawable.ic_pause : R.drawable.ic_play);
        boolean liked = Prefs.isLiked(tr.videoId);
        btnLike.setImageResource(liked ? R.drawable.ic_heart : R.drawable.ic_heart_outline);
        btnLike.setColorFilter(liked ? tk.primary : normal);
        int rs = hub.repeatState();
        btnRepeat.setImageResource(rs == PlayerHub.REPEAT_ONCE || rs == PlayerHub.REPEAT_ONE
                ? R.drawable.ic_repeat_one : R.drawable.ic_repeat);
        btnRepeat.setColorFilter(rs == PlayerHub.REPEAT_OFF ? normal : tk.primary);
        btnRepeat.setAlpha(rs == PlayerHub.REPEAT_ONCE ? 0.75f : 1f);
        btnShuffle.setColorFilter(hub.shuffle() ? tk.primary : normal);

        btnSleep.setText(hub.sleepLabel());
        btnSleep.setTextColor(hub.sleepActive() ? tk.primary : normal);
        btnSpeed.setText(fmtSpeed(hub.speed()));
        updateMuteIcon();

        if (tab == TAB_QUEUE) renderQueue();

        updateDownloadButton();
        boolean offline = hub.currentIsOffline();
        tabs[TAB_LYRICS].setAlpha(offline ? 0.4f : 1f);
        if (tab == TAB_PLAYING) headerLabel.setText(offline ? "SEDANG DIPUTAR · OFFLINE" : HEADER[TAB_PLAYING]);
        if (offline && tab == TAB_LYRICS) showTab(TAB_PLAYING);

        if (offline) {
            // Playlist offline: tanpa lirik
            lyricsFor = "";
            lyrics = null;
            lyricsAdapter.set(null);
            lyricsEmpty.setText("Mode offline: lirik dimatikan.");
            lyricsEmpty.setVisibility(View.VISIBLE);
        } else if (!tr.videoId.equals(lyricsFor)) {
            lyricsFor = tr.videoId;
            lyrics = null;
            lyricsAdapter.set(null);
            lyricsEmpty.setText("Memuat lirik…");
            lyricsEmpty.setVisibility(View.VISIBLE);
            pipLine.setText("");
            final String forId = tr.videoId;
            Api.lyrics(tr, (res, e) -> {
                if (isDestroyed() || !forId.equals(lyricsFor)) return;
                lyrics = res;
                if (e != null || res == null || res.isEmpty()) {
                    lyricsEmpty.setText("Lirik tidak tersedia untuk lagu ini.");
                    lyricsEmpty.setVisibility(View.VISIBLE);
                } else if (res.synced) {
                    lyricsEmpty.setVisibility(View.GONE);
                    lyricsAdapter.set(res.lines);
                } else {
                    lyricsEmpty.setVisibility(View.GONE);
                    lyricsAdapter.set(res.plain.split("\n"));
                }
            });
        }
    }

    private void updateProgress() {
        long dur = hub.duration();
        long pos = hub.position();
        if (dur > 0 && seek.getMax() != (int) dur) seek.setMax((int) dur);
        if (!dragging) {
            seek.setProgress((int) pos);
            tCur.setText(fmt(pos));
        }
        tDur.setText(fmt(dur));

        if (lyrics != null && lyrics.synced) {
            int idx = -1;
            for (int i = 0; i < lyrics.timesMs.length; i++) {
                if (lyrics.timesMs[i] <= pos + 150) idx = i;
                else break;
            }
            if (idx != lyricsAdapter.getActive()) {
                lyricsAdapter.setActive(idx);
                if (idx >= 0 && tab == TAB_LYRICS) {
                    lyricsLm.scrollToPositionWithOffset(idx, lyricsList.getHeight() / 3);
                }
            }
            if (inPip) pipLine.setText(idx >= 0 ? lyrics.lines[idx] : "♪");
        } else if (inPip) {
            pipLine.setText(hub.currentIsOffline() ? "Offline" : hub.isPlaying() ? "♪" : "Dijeda");
        }
    }

    private static String fmt(long ms) {
        long s = Math.max(0, ms) / 1000;
        return String.format(Locale.US, "%d:%02d", s / 60, s % 60);
    }
}
