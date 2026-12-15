package com.nugrohoyr.audionix;

import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.downloader.Request;
import org.schabi.newpipe.extractor.downloader.Response;
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException;

import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.RequestBody;
import okhttp3.ResponseBody;

/** Implementasi Downloader (OkHttp) yang dibutuhkan pustaka pengambil stream. */
public final class AxDownloader extends Downloader {
    static final String USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:128.0) Gecko/20100101 Firefox/128.0";

    private static final String ANDROID_UA_FALLBACK =
            "com.google.android.youtube/20.10.38 (Linux; U; Android 11) gzip";
    private static final String IOS_UA_FALLBACK =
            "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)";
    private static final String VR_UA_FALLBACK =
            "com.google.android.apps.youtube.vr.oculus/1.60.19 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip";

    /** Nama klien YouTube yang membuat URL stream (parameter c=), huruf besar; kosong bila tidak ada. */
    static String clientOf(String url) {
        try {
            String c = android.net.Uri.parse(url).getQueryParameter("c");
            return c == null ? "" : c.toUpperCase(Locale.ROOT);
        } catch (Exception e) {
            return "";
        }
    }

    /** URL dari klien Android/iOS ditolak (HTTP 403) kalau User-Agent-nya bukan milik klien itu. */
    static String streamUserAgent(String url) {
        String c = clientOf(url);
        if (c.equals("IOS")) return extractorUa("getIosUserAgent", IOS_UA_FALLBACK);
        if (c.equals("ANDROID")) return extractorUa("getAndroidUserAgent", ANDROID_UA_FALLBACK);
        if (c.equals("ANDROID_VR")) return VR_UA_FALLBACK;
        return USER_AGENT;
    }

    /** Hanya URL klien web yang memakai header Origin. */
    static boolean isWebLike(String url) {
        String c = clientOf(url);
        return !(c.equals("IOS") || c.equals("ANDROID") || c.equals("ANDROID_VR"));
    }

    static java.util.Map<String, String> streamHeaders(String url) {
        java.util.Map<String, String> h = new java.util.HashMap<>();
        h.put("User-Agent", streamUserAgent(url));
        if (isWebLike(url)) h.put("Origin", "https://www.youtube.com");
        return h;
    }

    private static String extractorUa(String method, String fallback) {
        try {
            Class<?> k = Class.forName("org.schabi.newpipe.extractor.services.youtube.YoutubeParsingHelper");
            Class<?> loc = Class.forName("org.schabi.newpipe.extractor.localization.Localization");
            Object r = k.getMethod(method, loc).invoke(null, new Object[]{null});
            if (r instanceof String && !((String) r).isEmpty()) return (String) r;
        } catch (Throwable ignored) {
            // versi pustaka beda: pakai UA bawaan
        }
        return fallback;
    }

    private static AxDownloader instance;
    private final OkHttpClient client;

    private AxDownloader() {
        client = new OkHttpClient.Builder()
                .readTimeout(30, TimeUnit.SECONDS)
                .connectTimeout(15, TimeUnit.SECONDS)
                .build();
    }

    public static synchronized AxDownloader get() {
        if (instance == null) instance = new AxDownloader();
        return instance;
    }

    @Override
    public Response execute(Request request) throws IOException, ReCaptchaException {
        final String httpMethod = request.httpMethod();
        final String url = request.url();
        final Map<String, List<String>> headers = request.headers();
        final byte[] dataToSend = request.dataToSend();

        RequestBody body = null;
        if (dataToSend != null) {
            body = RequestBody.create(dataToSend, null);
        }

        okhttp3.Request.Builder builder = new okhttp3.Request.Builder()
                .method(httpMethod, body)
                .url(url)
                .addHeader("User-Agent", USER_AGENT);

        for (Map.Entry<String, List<String>> entry : headers.entrySet()) {
            final String name = entry.getKey();
            builder.removeHeader(name);
            for (String value : entry.getValue()) {
                builder.addHeader(name, value);
            }
        }

        try (okhttp3.Response response = client.newCall(builder.build()).execute()) {
            if (response.code() == 429) {
                throw new ReCaptchaException("reCaptcha diminta", url);
            }
            ResponseBody responseBody = response.body();
            String text = responseBody == null ? null : responseBody.string();
            String latestUrl = response.request().url().toString();
            return new Response(response.code(), response.message(),
                    response.headers().toMultimap(), text, latestUrl);
        }
    }
}
