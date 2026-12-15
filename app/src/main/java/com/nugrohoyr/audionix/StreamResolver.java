package com.nugrohoyr.audionix;

import org.schabi.newpipe.extractor.MediaFormat;
import org.schabi.newpipe.extractor.ServiceList;
import org.schabi.newpipe.extractor.stream.AudioStream;
import org.schabi.newpipe.extractor.stream.DeliveryMethod;
import org.schabi.newpipe.extractor.stream.StreamInfo;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Mengubah videoId menjadi alamat stream audio. Dipanggil dari thread pemuat ExoPlayer
 * (bukan thread utama), jadi boleh memblokir.
 *
 * Seluruh logika sumber audio ada di kelas ini supaya gampang diganti kalau sumbernya berubah.
 */
public final class StreamResolver {
    private static final long TTL_MS = 90L * 60L * 1000L;
    private static final Map<String, Entry> CACHE = new ConcurrentHashMap<>();

    private static final class Entry {
        final List<String> urls;
        final long expiresAt;
        int idx = 0;

        Entry(List<String> urls, long expiresAt) {
            this.urls = urls;
            this.expiresAt = expiresAt;
        }
    }

    private StreamResolver() {}

    public static void invalidate(String videoId) {
        CACHE.remove(videoId);
    }

    public static String resolve(String videoId) throws IOException {
        Entry cached = CACHE.get(videoId);
        if (cached != null && cached.expiresAt > System.currentTimeMillis()) {
            synchronized (cached) {
                if (cached.idx < cached.urls.size()) return cached.urls.get(cached.idx);
            }
        }
        try {
            StreamInfo info = StreamInfo.getInfo(ServiceList.YouTube,
                    "https://www.youtube.com/watch?v=" + videoId);
            final List<AudioStream> found = new ArrayList<>();
            for (AudioStream a : info.getAudioStreams()) {
                if (a.getDeliveryMethod() != DeliveryMethod.PROGRESSIVE_HTTP) continue;
                if (!a.isUrl()) continue;
                found.add(a);
            }
            if (found.isEmpty()) throw new IOException("Tidak ada stream audio untuk lagu ini");
            // Urut dari yang paling mungkin lolos: klien iOS/Android dulu, klien web terakhir
            Collections.sort(found, (x, y) -> Long.compare(score(y), score(x)));
            List<String> urls = new ArrayList<>();
            for (AudioStream a : found) {
                String u = a.getContent();
                if (!urls.contains(u)) urls.add(u);
            }
            CACHE.put(videoId, new Entry(urls, System.currentTimeMillis() + TTL_MS));
            return urls.get(0);
        } catch (IOException e) {
            throw e;
        } catch (Exception e) {
            String m = String.valueOf(e.getMessage());
            String low = m.toLowerCase(java.util.Locale.ROOT);
            if (low.contains("not a bot") || low.contains("confirm you")) {
                throw new IOException("YouTube meminta verifikasi (bukan bot) untuk jaringan ini. "
                        + "Coba ganti jaringan (Wi-Fi atau data seluler), lalu putar lagi.", e);
            }
            if (low.contains("age") && low.contains("restrict")) {
                throw new IOException("Lagu ini dibatasi usia sehingga tidak bisa diputar.", e);
            }
            throw new IOException("Gagal mengambil stream: " + m, e);
        }
    }

    /**
     * Dipanggil saat sebuah alamat ditolak server (misalnya HTTP 403). Mengembalikan alamat
     * kandidat berikutnya, atau null bila semua kandidat sudah dicoba.
     */
    public static String markBad(String videoId, String badUrl) {
        Entry e = CACHE.get(videoId);
        if (e == null) return null;
        synchronized (e) {
            if (e.idx < e.urls.size() && e.urls.get(e.idx).equals(badUrl)) e.idx++;
            return e.idx < e.urls.size() ? e.urls.get(e.idx) : null;
        }
    }

    private static long score(AudioStream a) {
        long s = Math.max(0, a.getAverageBitrate());
        if (a.getFormat() == MediaFormat.M4A) s += 1_000_000L; // M4A paling kompatibel
        String c = AxDownloader.clientOf(a.getContent());
        if (c.equals("IOS")) s += 4_000_000_000L;
        else if (c.equals("ANDROID_VR")) s += 3_000_000_000L;
        else if (c.equals("ANDROID")) s += 2_000_000_000L;
        return s;
    }
}
