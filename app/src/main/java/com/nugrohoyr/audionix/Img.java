package com.nugrohoyr.audionix;

import android.widget.ImageView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.resource.bitmap.CenterCrop;
import com.bumptech.glide.load.resource.bitmap.CircleCrop;
import com.bumptech.glide.load.resource.bitmap.RoundedCorners;

/** Pemuat gambar sampul dengan sudut mengikuti desain aktif. */
public final class Img {
    private Img() {}

    public static int cornerDp() {
        switch (Prefs.design()) {
            case "crystal": return 14;
            case "glass": return 16;
            case "neu": return 18;
            default: return 3;
        }
    }

    public static void loadRounded(ImageView iv, String url, int radiusDp) {
        if (url == null || url.isEmpty()) {
            iv.setImageResource(R.drawable.ic_music);
            return;
        }
        int px = Design.dp(iv.getContext(), radiusDp);
        Glide.with(iv).load(url).disallowHardwareConfig().transform(new CenterCrop(), new RoundedCorners(px))
                .placeholder(R.drawable.ic_music).into(iv);
    }

    public static void load(ImageView iv, String url, boolean circle) {
        if (url == null || url.isEmpty()) {
            Glide.with(iv).clear(iv);
            iv.setImageResource(R.drawable.ic_music);
            return;
        }
        if (circle) {
            Glide.with(iv).load(url).disallowHardwareConfig().transform(new CircleCrop())
                    .placeholder(R.drawable.ic_music).into(iv);
        } else {
            int px = Design.dp(iv.getContext(), cornerDp());
            Glide.with(iv).load(url).disallowHardwareConfig().transform(new CenterCrop(), new RoundedCorners(px))
                    .placeholder(R.drawable.ic_music).into(iv);
        }
    }
}
