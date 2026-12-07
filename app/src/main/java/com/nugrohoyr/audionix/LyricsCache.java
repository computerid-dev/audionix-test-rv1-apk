package com.nugrohoyr.audionix;

import java.util.LinkedHashMap;
import java.util.Map;

/** Cache lirik kecil agar layar kunci, pulau musik, dan pemutar tidak mengunduh ulang. */
public final class LyricsCache {
    private static final Map<String, Models.Lyrics> CACHE = new LinkedHashMap<String, Models.Lyrics>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Models.Lyrics> eldest) {
            return size() > 24;
        }
    };

    private LyricsCache() {}

    public static void get(Models.Track t, Api.Callback<Models.Lyrics> cb) {
        final Models.Lyrics hit;
        synchronized (CACHE) {
            hit = CACHE.get(t.videoId);
        }
        if (hit != null) {
            cb.onResult(hit, null);
            return;
        }
        Api.lyrics(t, (res, e) -> {
            if (res != null && !res.isEmpty()) {
                synchronized (CACHE) {
                    CACHE.put(t.videoId, res);
                }
            }
            cb.onResult(res, e);
        });
    }

    /** Indeks baris lirik sinkron yang sedang aktif, atau -1. */
    public static int activeIndex(Models.Lyrics l, long posMs) {
        if (l == null || !l.synced) return -1;
        int idx = -1;
        for (int i = 0; i < l.timesMs.length; i++) {
            if (l.timesMs[i] <= posMs + 150) idx = i;
            else break;
        }
        return idx;
    }
}
