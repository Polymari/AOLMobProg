package com.bandingjalan.app.ui;

import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.bandingjalan.app.data.api.Apis;
import com.bumptech.glide.Glide;
import com.bumptech.glide.load.model.GlideUrl;
import com.bumptech.glide.load.model.LazyHeaders;

/** Glide image loader that includes the Wikimedia-compliant User-Agent header. */
public final class ImageHelper {

    private ImageHelper() {}

    private static final LazyHeaders HEADERS = new LazyHeaders.Builder()
            .addHeader("User-Agent", Apis.USER_AGENT)
            .build();

    public static void loadRemoteImage(@NonNull ImageView target, @Nullable String url) {
        if (url == null || url.trim().isEmpty()) {
            Glide.with(target).clear(target);
            target.setImageDrawable(null);
            return;
        }
        GlideUrl glideUrl = new GlideUrl(url.trim(), HEADERS);
        Glide.with(target)
                .load(glideUrl)
                .centerCrop()
                .into(target);
    }
}
