package com.nugrohoyr.audionix;

import org.schabi.newpipe.extractor.MediaFormat;
import org.schabi.newpipe.extractor.ServiceList;
import org.schabi.newpipe.extractor.stream.AudioStream;
import org.schabi.newpipe.extractor.stream.DeliveryMethod;
import org.schabi.newpipe.extractor.stream.StreamInfo;

import java.io.IOException;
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
        final String url;
        final long expiresAt;

        Entry(String url, long expiresAt) {
            this.url = url;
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
            return cached.url;
        }
        try {
            StreamInfo info = StreamInfo.getInfo(ServiceList.YouTube,
                    "https://www.youtube.com/watch?v=" + videoId);
            AudioStream best = null;
            for (AudioStream a : info.getAudioStreams()) {
                if (a.getDeliveryMethod() != DeliveryMethod.PROGRESSIVE_HTTP) continue;
                if (!a.isUrl()) continue;
                if (best == null || score(a) > score(best)) best = a;
            }
            if (best == null) throw new IOException("Tidak ada stream audio untuk lagu ini");
            String url = best.getContent();
            CACHE.put(videoId, new Entry(url, System.currentTimeMillis() + TTL_MS));
            return url;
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

    private static long score(AudioStream a) {
        long s = Math.max(0, a.getAverageBitrate());
        if (a.getFormat() == MediaFormat.M4A) s += 1_000_000L; // M4A paling kompatibel
        return s;
    }
}
