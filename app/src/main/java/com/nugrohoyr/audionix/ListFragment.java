package com.nugrohoyr.audionix;

import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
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

    private static final String[] LIB_LABELS = {"Disukai", "Riwayat", "Playlist", "Unduhan"};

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
    private View root;
    private View historyBox;
    private LinearLayout historyRows;
    private RecyclerView listView;
    private View tagScroll;
    private LinearLayout tagChips;
    private PlaylistsAdapter plAdapter;
    private RowAdapter offlineAdapter;
    private String tagFilter = "";
    private final Downloads.Listener dlListener = () -> {
        if (mode.equals(MODE_LIBRARY) && isAdded() && getView() != null && selected >= 2) showLibrary();
    };

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View v = inflater.inflate(R.layout.fragment_list, container, false);
        root = v;
        v.setFocusableInTouchMode(true);
        if (getArguments() != null) mode = getArguments().getString("mode", MODE_SEARCH);

        TextView title = v.findViewById(R.id.title);
        chips = v.findViewById(R.id.chips);
        progress = v.findViewById(R.id.progress);
        empty = v.findViewById(R.id.empty);
        searchBox = v.findViewById(R.id.searchBox);
        RecyclerView list = v.findViewById(R.id.list);
        historyBox = v.findViewById(R.id.historyBox);
        historyRows = v.findViewById(R.id.historyRows);
        listView = list;
        tagScroll = v.findViewById(R.id.tagScroll);
        tagChips = v.findViewById(R.id.tagChips);

        adapter = new RowAdapter((all, pos) -> HomeFragment.openItem(requireContext(), all, pos, mode.equals(MODE_LIBRARY)));
        list.setLayoutManager(new LinearLayoutManager(requireContext()));
        list.setAdapter(adapter);

        plAdapter = new PlaylistsAdapter(new PlaylistsAdapter.Actions() {
            @Override
            public void onOpen(Models.Playlist p) {
                PlaylistActivity.start(requireContext(), p.id);
            }

            @Override
            public void onLongClick(Models.Playlist p) {
                new AlertDialog.Builder(requireContext())
                        .setTitle(p.name)
                        .setItems(new String[]{"Ubah nama dan tag", "Hapus playlist"}, (d, which) -> {
                            if (which == 0) {
                                Dialogs.editPlaylist(requireContext(), p, () -> showLibrary());
                            } else {
                                new AlertDialog.Builder(requireContext())
                                        .setTitle("Hapus playlist?")
                                        .setMessage(p.name)
                                        .setPositiveButton("Hapus", (dd, w) -> {
                                            PlaylistStore.delete(p.id);
                                            showLibrary();
                                        })
                                        .setNegativeButton("Batal", null)
                                        .show();
                            }
                        })
                        .show();
            }
        });
        offlineAdapter = new RowAdapter((all, pos) -> {
            List<Models.Track> tracks = new ArrayList<>();
            for (Models.Item it : all) if (it.track != null) tracks.add(it.track);
            PlayerHub.get(requireContext()).playQueue(tracks, pos, true, true);
        });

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
                    boolean enterKey = ev != null && ev.getKeyCode() == android.view.KeyEvent.KEYCODE_ENTER
                            && ev.getAction() == android.view.KeyEvent.ACTION_DOWN;
                    if (actionId == EditorInfo.IME_ACTION_SEARCH || actionId == EditorInfo.IME_ACTION_DONE
                            || enterKey) {
                        lastQuery = searchBox.getText().toString().trim();
                        Keyboard.release(searchBox, root);
                        Prefs.addSearchQuery(lastQuery);
                        runSearch();
                        return true;
                    }
                    return false;
                });
                empty.setText("Ketik judul lagu, artis, atau album lalu tekan cari.");
                empty.setVisibility(View.VISIBLE);
                searchBox.addTextChangedListener(new android.text.TextWatcher() {
                    @Override
                    public void beforeTextChanged(CharSequence s, int a, int b, int c) {
                    }

                    @Override
                    public void onTextChanged(CharSequence s, int a, int b, int c) {
                        if (s.length() == 0) {
                            lastQuery = "";
                            adapter.set(new ArrayList<>());
                            showHistory();
                        } else {
                            hideHistory();
                        }
                    }

                    @Override
                    public void afterTextChanged(android.text.Editable s) {
                    }
                });
                v.findViewById(R.id.historyClear).setOnClickListener(x -> {
                    Prefs.clearSearchHistory();
                    showHistory();
                });
                showHistory();
                break;
        }

        Design.dockPad(list);
        buildChips();
        if (mode.equals(MODE_CHARTS)) runCharts();
        if (mode.equals(MODE_LIBRARY)) showLibrary();
        return v;
    }

    @Override
    public void onResume() {
        super.onResume();
        if (mode.equals(MODE_LIBRARY) && adapter != null) showLibrary();
        if (searchBox != null && searchBox.getVisibility() == View.VISIBLE) searchBox.clearFocus();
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
        if (mode.equals(MODE_LIBRARY)) {
            TextView imp = Design.chipView(c, "Impor YT", false);
            imp.setOnClickListener(x -> Dialogs.importYt(requireContext(), () -> {
                selected = 2;
                buildChips();
                showLibrary();
            }));
            chips.addView(imp);
            TextView add = Design.chipView(c, "+ Playlist", false);
            add.setOnClickListener(x -> Dialogs.newPlaylist(requireContext(), null, () -> {
                selected = 2;
                buildChips();
                showLibrary();
            }));
            chips.addView(add);
            TextView stats = Design.chipView(c, "Statistik", false);
            stats.setOnClickListener(x -> StatsActivity.start(requireContext()));
            chips.addView(stats);
        }
    }

    @Override
    public void onStart() {
        super.onStart();
        Downloads.addListener(dlListener);
    }

    @Override
    public void onStop() {
        Downloads.removeListener(dlListener);
        super.onStop();
    }

    @Override
    public void onPause() {
        super.onPause();
        // Keluar dari app: lepas fokus supaya keyboard tidak terbuka lagi saat kembali
        if (searchBox != null) Keyboard.release(searchBox, root);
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

    private void buildTagChips() {
        tagChips.removeAllViews();
        List<String> tags = PlaylistStore.tags();
        if (tags.isEmpty()) {
            tagScroll.setVisibility(View.GONE);
            tagFilter = "";
            return;
        }
        if (!tags.contains(tagFilter)) tagFilter = "";
        tagScroll.setVisibility(View.VISIBLE);
        addTagChip("Semua", "");
        for (String t : tags) addTagChip(t, t);
    }

    private void addTagChip(String label, String value) {
        TextView chip = Design.chipView(requireContext(), label, value.equals(tagFilter));
        chip.setOnClickListener(x -> {
            tagFilter = value;
            showLibrary();
        });
        tagChips.addView(chip);
    }

    private void showLibrary() {
        progress.setVisibility(View.GONE);
        if (selected == 2) {
            listView.setAdapter(plAdapter);
            buildTagChips();
            List<Models.Playlist> all = PlaylistStore.all();
            List<Models.Playlist> shown = new ArrayList<>();
            for (Models.Playlist p : all) {
                if (tagFilter.isEmpty() || tagFilter.equals(p.tag)) shown.add(p);
            }
            plAdapter.set(shown);
            if (shown.isEmpty()) {
                empty.setText(all.isEmpty()
                        ? "Belum ada playlist. Ketuk \"+ Playlist\" untuk membuat, \"Impor YT\" untuk memindahkan playlist dari YouTube, atau tahan lama pada lagu mana pun."
                        : "Tidak ada playlist dengan tag ini.");
                empty.setVisibility(View.VISIBLE);
            } else {
                empty.setVisibility(View.GONE);
            }
            return;
        }

        tagScroll.setVisibility(View.GONE);
        if (selected == 3) {
            listView.setAdapter(offlineAdapter);
            List<Models.Item> items = new ArrayList<>();
            for (Models.Track t : Downloads.downloadedTracks()) items.add(Models.Item.ofTrack(t));
            offlineAdapter.set(items);
            if (items.isEmpty()) {
                empty.setText("Belum ada lagu yang diunduh. Tahan lama pada lagu lalu pilih \"Unduh untuk offline\".");
                empty.setVisibility(View.VISIBLE);
            } else {
                empty.setVisibility(View.GONE);
            }
            return;
        }

        listView.setAdapter(adapter);
        List<Models.Track> src = selected == 0 ? Prefs.liked() : Prefs.history();
        List<Models.Item> items = new ArrayList<>();
        for (Models.Track t : src) items.add(Models.Item.ofTrack(t));
        adapter.set(items);
        if (items.isEmpty()) {
            empty.setText(selected == 0
                    ? "Belum ada lagu yang disukai. Ketuk ikon hati pada lagu untuk menyimpannya."
                    : "Riwayat putar masih kosong.");
            empty.setVisibility(View.VISIBLE);
        } else {
            empty.setVisibility(View.GONE);
        }
    }

    private void hideHistory() {
        historyBox.setVisibility(View.GONE);
    }

    /** Daftar pencarian terakhir: ketuk untuk mencari lagi, silang untuk menghapus satu. */
    private void showHistory() {
        if (!mode.equals(MODE_SEARCH) || historyBox == null) return;
        final List<String> history = Prefs.searchHistory();
        historyRows.removeAllViews();
        boolean show = Prefs.saveSearchHistory() && !history.isEmpty() && lastQuery.isEmpty();
        historyBox.setVisibility(show ? View.VISIBLE : View.GONE);
        empty.setVisibility(show ? View.GONE : empty.getVisibility());
        if (!show) return;
        Context c = requireContext();
        for (final String q : history) {
            LinearLayout row = new LinearLayout(c);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            row.setPadding(Design.dp(c, 4), 0, 0, 0);

            ImageView icon = new ImageView(c);
            icon.setImageResource(R.drawable.ic_search);
            icon.setAlpha(0.6f);
            row.addView(icon, new LinearLayout.LayoutParams(Design.dp(c, 18), Design.dp(c, 18)));

            TextView label = new TextView(c);
            label.setText(q);
            label.setTextSize(15);
            label.setSingleLine(true);
            label.setEllipsize(android.text.TextUtils.TruncateAt.END);
            label.setTextColor(getResources().getColor(R.color.ax_text, null));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Design.dp(c, 44), 1f);
            lp.leftMargin = Design.dp(c, 12);
            row.addView(label, lp);
            label.setGravity(android.view.Gravity.CENTER_VERTICAL);

            ImageView del = new ImageView(c);
            del.setImageResource(R.drawable.ic_close);
            del.setAlpha(0.6f);
            del.setPadding(Design.dp(c, 12), Design.dp(c, 12), Design.dp(c, 12), Design.dp(c, 12));
            del.setOnClickListener(x -> {
                Prefs.removeSearchQuery(q);
                showHistory();
            });
            row.addView(del, new LinearLayout.LayoutParams(Design.dp(c, 44), Design.dp(c, 44)));

            row.setOnClickListener(x -> {
                searchBox.setText(q);
                searchBox.setSelection(q.length());
                lastQuery = q;
                Keyboard.release(searchBox, root);
                Prefs.addSearchQuery(q);
                hideHistory();
                runSearch();
            });
            historyRows.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    Design.dp(c, 44)));
        }
    }

    private void begin() {
        adapter.set(new ArrayList<>());
        empty.setVisibility(View.GONE);
        hideHistory();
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
