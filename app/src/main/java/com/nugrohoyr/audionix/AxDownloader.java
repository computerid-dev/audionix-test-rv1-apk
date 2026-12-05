package com.nugrohoyr.audionix;

import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.downloader.Request;
import org.schabi.newpipe.extractor.downloader.Response;
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.RequestBody;
import okhttp3.ResponseBody;

/** Implementasi Downloader (OkHttp) yang dibutuhkan pustaka pengambil stream. */
public final class AxDownloader extends Downloader {
    static final String USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:128.0) Gecko/20100101 Firefox/128.0";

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
