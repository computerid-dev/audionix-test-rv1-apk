package com.nugrohoyr.audionix;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.media.MediaCodec;
import android.media.MediaCodecInfo;
import android.media.MediaFormat;
import android.media.MediaMuxer;
import android.os.ParcelFileDescriptor;
import android.view.Surface;

import java.io.IOException;
import java.nio.ByteBuffer;

/**
 * Menyusun deretan gambar (bitmap) menjadi MP4 H.264. Waktu tiap frame ditetapkan sendiri
 * (frame ke-n = n/fps detik), jadi hasil selalu tepat berdurasi frame / fps walau proses
 * penggambarannya lambat.
 */
final class PosterVideoEncoder {
    private final int fps;
    private final MediaCodec codec;
    private final MediaMuxer muxer;
    private final Surface surface;
    private final ParcelFileDescriptor pfd;
    private final MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
    private int track = -1;
    private boolean started = false;
    private long outCount = 0;

    PosterVideoEncoder(int w, int h, int fps, ParcelFileDescriptor pfd) throws IOException {
        this.fps = fps;
        this.pfd = pfd;
        MediaFormat fmt = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, w, h);
        fmt.setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface);
        fmt.setInteger(MediaFormat.KEY_BIT_RATE, 7_000_000);
        fmt.setInteger(MediaFormat.KEY_FRAME_RATE, fps);
        fmt.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1);
        codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC);
        codec.configure(fmt, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE);
        surface = codec.createInputSurface();
        codec.start();
        muxer = new MediaMuxer(pfd.getFileDescriptor(), MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
    }

    void writeFrame(Bitmap bmp) {
        Canvas c = surface.lockCanvas(null);
        try {
            c.drawBitmap(bmp, 0, 0, null);
        } finally {
            surface.unlockCanvasAndPost(c);
        }
        drain(false);
    }

    void finish() {
        try {
            codec.signalEndOfInputStream();
            drain(true);
        } finally {
            release();
        }
    }

    void abort() {
        release();
    }

    private void drain(boolean end) {
        int idleTries = 0;
        while (true) {
            int idx = codec.dequeueOutputBuffer(info, end ? 10_000 : 0);
            if (idx == MediaCodec.INFO_TRY_AGAIN_LATER) {
                if (!end || ++idleTries > 300) break;
                continue;
            }
            if (idx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                track = muxer.addTrack(codec.getOutputFormat());
                muxer.start();
                started = true;
                continue;
            }
            if (idx < 0) continue;
            ByteBuffer out = codec.getOutputBuffer(idx);
            if ((info.flags & MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) info.size = 0;
            if (out != null && info.size > 0 && started) {
                info.presentationTimeUs = outCount * 1_000_000L / fps;
                outCount++;
                out.position(info.offset);
                out.limit(info.offset + info.size);
                muxer.writeSampleData(track, out, info);
            }
            boolean eos = (info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0;
            codec.releaseOutputBuffer(idx, false);
            if (eos) break;
        }
    }

    private void release() {
        try {
            codec.stop();
        } catch (Exception ignored) {
            // sudah berhenti
        }
        codec.release();
        surface.release();
        try {
            if (started) muxer.stop();
        } catch (Exception ignored) {
            // abaikan
        }
        muxer.release();
        try {
            pfd.close();
        } catch (IOException ignored) {
            // abaikan
        }
    }
}
