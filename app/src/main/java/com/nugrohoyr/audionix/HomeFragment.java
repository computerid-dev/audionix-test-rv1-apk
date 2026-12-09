package com.nugrohoyr.audionix;

import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

public class HomeFragment extends Fragment {
    private static final String[] MOOD_IDS = {"all", "relax", "energize", "focus", "workout", "commute", "party"};
    private static final String[] MOOD_LABELS =
            {"Semua", "Santai", "Semangat", "Fokus", "Olahraga", "Perjalanan", "Pesta"};

    private LinearLayout shelves, chips;
    private ProgressBar progress;
    private TextView error;
    private String mood = "all";

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View v = inflater.inflate(R.layout.fragment_home, container, false);
        shelves = v.findViewById(R.id.shelves);
        chips = v.findViewById(R.id.chips);
        progress = v.findViewById(R.id.progress);
        error = v.findViewById(R.id.error);

        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        String greet = hour < 11 ? "Selamat pagi" : hour < 15 ? "Selamat siang"
                : hour < 18 ? "Selamat sore" : "Selamat malam";
        ((TextView) v.findViewById(R.id.greeting)).setText(greet);

        View searchBar = v.findViewById(R.id.searchBar);
        Design.card(searchBar, false);
        searchBar.setOnClickListener(x -> ((MainActivity) requireActivity()).select(MainActivity.TAB_SEARCH));

        TextView pill = v.findViewById(R.id.streakPill);
        int streak = StatsStore.currentStreak();
        if (Prefs.streakHome() && streak > 0) {
            pill.setText("Streak " + streak + " hari · " + StatsStore.tierName(streak));
            Design.chip(pill, true);
            pill.setVisibility(View.VISIBLE);
            pill.setOnClickListener(x -> StatsActivity.start(requireContext()));
        }
        Design.dockPad(v);
        buildChips();
        load();
        return v;
    }

    private void buildChips() {
        chips.removeAllViews();
        Context c = requireContext();
        for (int i = 0; i < MOOD_IDS.length; i++) {
            final String id = MOOD_IDS[i];
            TextView chip = Design.chipView(c, MOOD_LABELS[i], id.equals(mood));
            chip.setOnClickListener(x -> {
                if (id.equals(mood)) return;
                mood = id;
                buildChips();
                load();
            });
            chips.addView(chip);
        }
    }

    private void load() {
        shelves.removeAllViews();
        error.setVisibility(View.GONE);
        progress.setVisibility(View.VISIBLE);
        Api.home(mood, (result, e) -> {
            if (!isAdded() || getView() == null) return;
            progress.setVisibility(View.GONE);
            if (e != null || result == null || result.isEmpty()) {
                error.setText(e != null
                        ? "Gagal memuat: " + e.getMessage()
                        : "Belum ada rekomendasi untuk ditampilkan.");
                error.setVisibility(View.VISIBLE);
                return;
            }
            for (Models.Shelf shelf : result) addShelf(shelf);
        });
    }

    private void addShelf(Models.Shelf shelf) {
        Context c = requireContext();
        TextView title = new TextView(c);
        title.setText(shelf.title);
        title.setTextSize(19);
        title.setTypeface(title.getTypeface(), android.graphics.Typeface.BOLD);
        title.setTextColor(getResources().getColor(R.color.ax_text, null));
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = Design.dp(c, 22);
        tlp.bottomMargin = Design.dp(c, 10);
        shelves.addView(title, tlp);

        RecyclerView rv = new RecyclerView(c);
        rv.setLayoutManager(new LinearLayoutManager(c, LinearLayoutManager.HORIZONTAL, false));
        rv.setAdapter(new CardAdapter(shelf.items, (all, pos) -> openItem(all, pos)));
        shelves.addView(rv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    static void openItem(Context c, List<Models.Item> all, int pos) {
        openItem(c, all, pos, false);
    }

    /** closed = true bila daftar ini playlist/koleksi: antrean hanya berisi lagu di daftar itu. */
    static void openItem(Context c, List<Models.Item> all, int pos, boolean closed) {
        Models.Item it = all.get(pos);
        if (it.track != null) {
            List<Models.Track> queue = new ArrayList<>();
            int start = 0;
            for (Models.Item other : all) {
                if (other.track == null) continue;
                if (other == it) start = queue.size();
                queue.add(other.track);
            }
            PlayerHub.get(c).playQueue(queue, start, false, closed);
        } else {
            DetailActivity.start(c, it.kind, it.id, it.title);
        }
    }

    private void openItem(List<Models.Item> all, int pos) {
        openItem(requireContext(), all, pos);
    }
}
