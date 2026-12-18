package com.bandingjalan.app.ui;

import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.bandingjalan.app.data.api.Apis;
import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.bumptech.glide.load.model.GlideUrl;
import com.bumptech.glide.load.model.LazyHeaders;
import com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions;

/** Glide image loader with Wikimedia User-Agent, disk caching, and bounded bitmap decode size. */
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
                .diskCacheStrategy(DiskCacheStrategy.AUTOMATIC)
                .override(960, 540)
                .centerCrop()
                .transition(DrawableTransitionOptions.withCrossFade(180))
                .into(target);
    }
}
