package com.nugrohoyr.audionix;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/** Statistik: streak harian, tingkat, lagu dan artis teratas per rentang waktu, recap tahunan. */
public class StatsActivity extends AppCompatActivity {
    private static final String[] RANGE_LABELS = {"1 minggu", "1 bulan", "3 bulan", "1 tahun", "Semua"};
    private static final int[] RANGE_DAYS = {7, 30, 90, 365, 0};

    public static void start(Context c) {
        c.startActivity(new Intent(c, StatsActivity.class));
    }

    private LinearLayout rangeChips, songsBox, artistsBox;
    private TextView rangeSummary, statsEmpty;
    private int range = 0;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Design.window(this);
        setContentView(R.layout.activity_stats);

        rangeChips = findViewById(R.id.rangeChips);
        songsBox = findViewById(R.id.songsBox);
        artistsBox = findViewById(R.id.artistsBox);
        rangeSummary = findViewById(R.id.rangeSummary);
        statsEmpty = findViewById(R.id.statsEmpty);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        Design.card(findViewById(R.id.recapCard), false);
        Design.card(findViewById(R.id.streakCard), false);
        Design.card(findViewById(R.id.miniStats), true);

        final int year = Calendar.getInstance().get(Calendar.YEAR);
        ((TextView) findViewById(R.id.recapTitle)).setText("Recap kamu " + year);
        findViewById(R.id.recapCard).setOnClickListener(v -> showRecap(year));

        final TextView mixBtn = findViewById(R.id.btnMix);
        Design.chip(mixBtn, true);
        mixBtn.setOnClickListener(v -> MixBuilder.buildAndShow(this, mixBtn));

        TextView share = findViewById(R.id.btnShare);
        Design.chip(share, true);
        share.setOnClickListener(v -> shareStreak());

        SwitchCompat sw = findViewById(R.id.swStreakHome);
        sw.setChecked(Prefs.streakHome());
        sw.setOnCheckedChangeListener((b, on) -> Prefs.setStreakHome(on));

        renderStreak();
        buildRangeChips();
        renderRange();
    }

    private void renderStreak() {
        int streak = StatsStore.currentStreak();
        Design.Tokens t = Design.tokens(this);
        ((TextView) findViewById(R.id.tierName)).setText(StatsStore.tierName(streak));
        ((TextView) findViewById(R.id.streakNum)).setText(String.valueOf(streak));
        ((TextView) findViewById(R.id.statLongest)).setText(String.valueOf(StatsStore.longestStreak()));
        ((TextView) findViewById(R.id.statDays)).setText(String.valueOf(StatsStore.totalDays()));
        long weekAgo = System.currentTimeMillis() - 7L * 86_400_000L;
        ((TextView) findViewById(R.id.statWeek)).setText(String.valueOf(StatsStore.minutesSince(weekAgo)));

        TextView next = findViewById(R.id.nextTier);
        ProgressBar bar = findViewById(R.id.tierProgress);
        int[] nt = StatsStore.nextTier(streak);
        if (nt == null) {
            next.setText("Tingkat tertinggi tercapai");
            bar.setProgress(100);
        } else {
            next.setText(StatsStore.TIER_NAMES[nt[0]] + " · " + nt[1] + " hari lagi");
            int base = nt[0] == 0 ? 0 : StatsStore.TIER_DAYS[nt[0] - 1];
            int span = StatsStore.TIER_DAYS[nt[0]] - base;
            bar.setProgress(Math.max(4, (streak - base) * 100 / Math.max(1, span)));
        }
        bar.setProgressTintList(android.content.res.ColorStateList.valueOf(t.primary));
        bar.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf((t.primary & 0x00FFFFFF) | 0x26000000));
        if (!StatsStore.listenedToday() && streak > 0) {
            ((TextView) findViewById(R.id.streakLabel)).setText("hari berturut-turut · dengarkan hari ini agar tidak putus");
        }
    }

    private void buildRangeChips() {
        rangeChips.removeAllViews();
        for (int i = 0; i < RANGE_LABELS.length; i++) {
            final int idx = i;
            TextView chip = Design.chipView(this, RANGE_LABELS[i], i == range);
            chip.setOnClickListener(v -> {
                range = idx;
                buildRangeChips();
                renderRange();
            });
            rangeChips.addView(chip);
        }
    }

    private long fromTs() {
        return RANGE_DAYS[range] == 0 ? 0 : System.currentTimeMillis() - RANGE_DAYS[range] * 86_400_000L;
    }

    private void renderRange() {
        long from = fromTs();
        long minutes = StatsStore.minutesSince(from);
        int plays = StatsStore.playsSince(from);
        rangeSummary.setText(minutes + " menit mendengar · " + plays + " lagu diputar");

        songsBox.removeAllViews();
        artistsBox.removeAllViews();
        List<StatsStore.SongStat> songs = StatsStore.topSongs(from, 8);
        List<StatsStore.ArtistStat> artists = StatsStore.topArtists(from, 8);
        statsEmpty.setVisibility(songs.isEmpty() ? View.VISIBLE : View.GONE);

        final List<Models.Track> queue = new ArrayList<>();
        for (StatsStore.SongStat s : songs) queue.add(s.track);
        for (int i = 0; i < songs.size(); i++) {
            final int idx = i;
            StatsStore.SongStat s = songs.get(i);
            View row = row((i + 1) + ".  " + s.track.title, s.track.artist + " · " + s.count + "x", s.track.thumbnail, false);
            row.setOnClickListener(v -> PlayerHub.get(this).playQueue(queue, idx, false, true));
            songsBox.addView(row);
        }
        for (int i = 0; i < artists.size(); i++) {
            StatsStore.ArtistStat a = artists.get(i);
            artistsBox.addView(row((i + 1) + ".  " + a.artist, a.count + " putaran", a.thumbnail, true));
        }
    }

    private View row(String title, String subtitle, String thumb, boolean circle) {
        View v = LayoutInflater.from(this).inflate(R.layout.item_row, songsBox, false);
        Design.card(v, false);
        ((TextView) v.findViewById(R.id.title)).setText(title);
        ((TextView) v.findViewById(R.id.subtitle)).setText(subtitle);
        v.findViewById(R.id.like).setVisibility(View.GONE);
        Img.load((ImageView) v.findViewById(R.id.img), thumb, circle);
        return v;
    }

    private String recapText(int year) {
        long from = year == 0 ? 0 : startOfYear(year);
        StringBuilder sb = new StringBuilder();
        sb.append("Recap Audionix ").append(year).append("\n");
        sb.append(StatsStore.minutesSince(from)).append(" menit mendengar · ")
                .append(StatsStore.playsSince(from)).append(" lagu diputar\n\nLagu teratas:\n");
        List<StatsStore.SongStat> songs = StatsStore.topSongs(from, 5);
        for (int i = 0; i < songs.size(); i++) {
            sb.append(i + 1).append(". ").append(songs.get(i).track.title).append(" - ")
                    .append(songs.get(i).track.artist).append("\n");
        }
        sb.append("\nArtis teratas:\n");
        List<StatsStore.ArtistStat> artists = StatsStore.topArtists(from, 5);
        for (int i = 0; i < artists.size(); i++) sb.append(i + 1).append(". ").append(artists.get(i).artist).append("\n");
        return sb.toString();
    }

    private static long startOfYear(int year) {
        Calendar c = Calendar.getInstance();
        c.set(year, Calendar.JANUARY, 1, 0, 0, 0);
        return c.getTimeInMillis();
    }

    private void showRecap(final int year) {
        final String text = recapText(year);
        new AlertDialog.Builder(this)
                .setTitle("Recap kamu " + year)
                .setMessage(text)
                .setPositiveButton("Bagikan", (d, w) -> send(text))
                .setNegativeButton("Tutup", null)
                .show();
    }

    private void shareStreak() {
        int streak = StatsStore.currentStreak();
        send("Streak Audionix saya: " + streak + " hari berturut-turut (" + StatsStore.tierName(streak)
                + "). Terpanjang " + StatsStore.longestStreak() + " hari, total " + StatsStore.totalDays()
                + " hari mendengar. #Audionix");
    }

    private void send(String text) {
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_TEXT, text);
        startActivity(Intent.createChooser(i, "Bagikan"));
    }
}
