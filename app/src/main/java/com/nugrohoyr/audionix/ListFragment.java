package com.nugrohoyr.audionix;

import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

/**
 * Satu fragment untuk tiga layar berbentuk daftar: Cari, Top, dan Koleksi.
 * Mode dipilih lewat argumen "mode".
 */
public class ListFragment extends Fragment {
    public static final String MODE_SEARCH = "search";
    public static final String MODE_CHARTS = "charts";
    public static final String MODE_LIBRARY = "library";

    private static final String[] SEARCH_TYPES = {"songs", "albums", "artists", "playlists"};
    private static final String[] SEARCH_LABELS = {"Lagu", "Album", "Artis", "Playlist"};

    private static final String[] CHART_QUERIES = {
            "top hits indonesia terbaru", "pop hits terbaru", "hip hop hits", "r&b hits",
            "electronic dance hits", "chill lofi hits", "party hits"};
    private static final String[] CHART_LABELS =
            {"Indonesia", "Pop", "Hip-Hop", "R&B", "Elektronik", "Santai", "Pesta"};

    private static final String[] LIB_LABELS = {"Disukai", "Riwayat"};

    public static ListFragment newInstance(String mode) {
        ListFragment f = new ListFragment();
        Bundle b = new Bundle();
        b.putString("mode", mode);
        f.setArguments(b);
        return f;
    }

    private String mode = MODE_SEARCH;
    private int selected = 0;
    private String lastQuery = "";

    private LinearLayout chips;
    private ProgressBar progress;
    private TextView empty;
    private EditText searchBox;
    private RowAdapter adapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View v = inflater.inflate(R.layout.fragment_list, container, false);
        if (getArguments() != null) mode = getArguments().getString("mode", MODE_SEARCH);

        TextView title = v.findViewById(R.id.title);
        chips = v.findViewById(R.id.chips);
        progress = v.findViewById(R.id.progress);
        empty = v.findViewById(R.id.empty);
        searchBox = v.findViewById(R.id.searchBox);
        RecyclerView list = v.findViewById(R.id.list);

        adapter = new RowAdapter((all, pos) -> HomeFragment.openItem(requireContext(), all, pos));
        list.setLayoutManager(new LinearLayoutManager(requireContext()));
        list.setAdapter(adapter);

        switch (mode) {
            case MODE_CHARTS:
                title.setText("Top Charts");
                break;
            case MODE_LIBRARY:
                title.setText("Koleksi");
                break;
            default:
                title.setText("Cari");
                searchBox.setVisibility(View.VISIBLE);
                Design.card(searchBox, false);
                searchBox.setOnEditorActionListener((tv, actionId, ev) -> {
                    if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                        lastQuery = searchBox.getText().toString().trim();
                        hideKeyboard();
                        runSearch();
                        return true;
                    }
                    return false;
                });
                empty.setText("Ketik judul lagu, artis, atau album lalu tekan cari.");
                empty.setVisibility(View.VISIBLE);
                break;
        }

        buildChips();
        if (mode.equals(MODE_CHARTS)) runCharts();
        if (mode.equals(MODE_LIBRARY)) showLibrary();
        return v;
    }

    @Override
    public void onResume() {
        super.onResume();
        if (mode.equals(MODE_LIBRARY) && adapter != null) showLibrary();
    }

    private String[] labels() {
        switch (mode) {
            case MODE_CHARTS: return CHART_LABELS;
            case MODE_LIBRARY: return LIB_LABELS;
            default: return SEARCH_LABELS;
        }
    }

    private void buildChips() {
        chips.removeAllViews();
        Context c = requireContext();
        String[] labels = labels();
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            TextView chip = Design.chipView(c, labels[i], i == selected);
            chip.setOnClickListener(x -> {
                if (idx == selected) return;
                selected = idx;
                buildChips();
                if (mode.equals(MODE_CHARTS)) runCharts();
                else if (mode.equals(MODE_LIBRARY)) showLibrary();
                else if (!lastQuery.isEmpty()) runSearch();
            });
            chips.addView(chip);
        }
    }

    private void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) requireContext().getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(searchBox.getWindowToken(), 0);
    }

    private void runSearch() {
        if (lastQuery.isEmpty()) return;
        begin();
        Api.search(lastQuery, SEARCH_TYPES[selected], (result, e) -> finish(result, e));
    }

    private void runCharts() {
        begin();
        Api.search(CHART_QUERIES[selected], "songs", (result, e) -> finish(result, e));
    }

    private void showLibrary() {
        List<Models.Track> src = selected == 0 ? Prefs.liked() : Prefs.history();
        List<Models.Item> items = new ArrayList<>();
        for (Models.Track t : src) items.add(Models.Item.ofTrack(t));
        adapter.set(items);
        progress.setVisibility(View.GONE);
        if (items.isEmpty()) {
            empty.setText(selected == 0
                    ? "Belum ada lagu yang disukai. Ketuk ikon hati pada lagu untuk menyimpannya."
                    : "Riwayat putar masih kosong.");
            empty.setVisibility(View.VISIBLE);
        } else {
            empty.setVisibility(View.GONE);
        }
    }

    private void begin() {
        adapter.set(new ArrayList<>());
        empty.setVisibility(View.GONE);
        progress.setVisibility(View.VISIBLE);
    }

    private void finish(List<Models.Item> result, Exception e) {
        if (!isAdded() || getView() == null) return;
        progress.setVisibility(View.GONE);
        if (e != null) {
            empty.setText("Gagal memuat: " + e.getMessage());
            empty.setVisibility(View.VISIBLE);
            return;
        }
        adapter.set(result);
        if (result == null || result.isEmpty()) {
            empty.setText("Tidak ada hasil.");
            empty.setVisibility(View.VISIBLE);
        } else {
            empty.setVisibility(View.GONE);
        }
    }
}
