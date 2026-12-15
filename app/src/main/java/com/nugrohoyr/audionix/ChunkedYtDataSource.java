package com.nugrohoyr.audionix;

import android.net.Uri;

import androidx.annotation.Nullable;
import androidx.media3.common.C;
import androidx.media3.datasource.DataSource;
import androidx.media3.datasource.DataSpec;
import androidx.media3.datasource.TransferListener;

import java.io.IOException;
import java.util.Collections;
import java.util.Map;

/**
 * Membaca stream audio per potongan (range) alih-alih satu aliran panjang.
 *
 * Server video YouTube memperlambat unduhan yang diminta sebagai satu aliran panjang, sehingga
 * pemutaran macet lalu jalan lagi. Dengan meminta potongan kecil lewat parameter "range" di URL,
 * setiap potongan datang dengan kecepatan penuh.
 *
 * URL dari {@link PlaybackService#STREAM_HOST} diubah jadi alamat stream asli lewat
 * {@link StreamResolver}. URL lain diteruskan apa adanya.
 */
public final class ChunkedYtDataSource implements DataSource {
    private static final long CHUNK = 1024L * 1024L; // 1 MB per permintaan

    private final DataSource upstream;
    private boolean passthrough = false;
    private boolean chunkOpen = false;
    private DataSpec spec;
    private String videoId;
    private String baseUrl;
    private long position;
    private long end; // batas akhir (eksklusif)
    private int requestCounter = 0;

    public ChunkedYtDataSource(DataSource upstream) {
        this.upstream = upstream;
    }

    @Override
    public void addTransferListener(TransferListener listener) {
        upstream.addTransferListener(listener);
    }

    @Override
    public long open(DataSpec dataSpec) throws IOException {
        spec = dataSpec;
        passthrough = false;
        String id = dataSpec.uri.getQueryParameter("v");
        if (id == null || !dataSpec.uri.toString().startsWith(PlaybackService.STREAM_HOST)) {
            passthrough = true;
            return upstream.open(dataSpec);
        }
        videoId = id;
        boolean refetched = false;
        String url = StreamResolver.resolve(id);
        IOException failure = null;
        for (int attempt = 0; attempt < 8; attempt++) {
            baseUrl = url;
            long total = parseClen(baseUrl);
            if (total <= 0) {
                // Panjang tidak diketahui: tidak bisa dipotong, pakai aliran biasa
                passthrough = true;
                return upstream.open(dataSpec.buildUpon()
                        .setUri(Uri.parse(baseUrl))
                        .setHttpRequestHeaders(AxDownloader.streamHeaders(baseUrl))
                        .build());
            }

            position = dataSpec.position;
            long remaining = total - position;
            if (remaining <= 0) return 0;
            if (dataSpec.length != C.LENGTH_UNSET) remaining = Math.min(remaining, dataSpec.length);
            end = position + remaining;

            try {
                openChunk();
                return remaining;
            } catch (IOException e) {
                failure = e;
                closeUpstreamQuietly();
                // Alamat ditolak (misalnya 403) atau kedaluwarsa: coba kandidat berikutnya
                String next = StreamResolver.markBad(videoId, baseUrl);
                if (next == null) {
                    if (refetched) break;
                    refetched = true;
                    StreamResolver.invalidate(videoId);
                    next = StreamResolver.resolve(videoId);
                }
                url = next;
            }
        }
        throw failure != null ? failure : new IOException("Gagal membuka stream");
    }

    private void openChunk() throws IOException {
        long len = Math.min(CHUNK, end - position);
        String url = baseUrl + "&range=" + position + "-" + (position + len - 1)
                + "&rn=" + (++requestCounter);
        DataSpec chunk = new DataSpec.Builder()
                .setUri(Uri.parse(url))
                .setFlags(spec.flags)
                .setHttpRequestHeaders(AxDownloader.streamHeaders(baseUrl))
                .build();
        upstream.open(chunk);
        chunkOpen = true;
    }

    @Override
    public int read(byte[] buffer, int offset, int length) throws IOException {
        if (passthrough) return upstream.read(buffer, offset, length);
        if (length == 0) return 0;
        if (position >= end) return C.RESULT_END_OF_INPUT;
        while (true) {
            if (!chunkOpen) {
                try {
                    openChunk();
                } catch (IOException e) {
                    StreamResolver.markBad(videoId, baseUrl); // percobaan berikutnya pakai kandidat lain
                    throw e;
                }
            }
            int n = upstream.read(buffer, offset, length);
            if (n == C.RESULT_END_OF_INPUT) {
                upstream.close();
                chunkOpen = false;
                if (position >= end) return C.RESULT_END_OF_INPUT;
                continue; // potongan habis, buka potongan berikutnya
            }
            position += n;
            return n;
        }
    }

    @Nullable
    @Override
    public Uri getUri() {
        if (passthrough) return upstream.getUri();
        return spec == null ? null : spec.uri;
    }

    @Override
    public Map<String, java.util.List<String>> getResponseHeaders() {
        return chunkOpen || passthrough ? upstream.getResponseHeaders() : Collections.emptyMap();
    }

    @Override
    public void close() throws IOException {
        try {
            if (chunkOpen || passthrough) upstream.close();
        } finally {
            chunkOpen = false;
            passthrough = false;
            spec = null;
        }
    }

    private void closeUpstreamQuietly() {
        try {
            upstream.close();
        } catch (IOException ignored) {
            // abaikan
        }
        chunkOpen = false;
    }

    private static long parseClen(String url) {
        try {
            String v = Uri.parse(url).getQueryParameter("clen");
            return v == null ? -1 : Long.parseLong(v);
        } catch (Exception e) {
            return -1;
        }
    }
}
