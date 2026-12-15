package com.bandingjalan.app.data.repository;

import androidx.annotation.Nullable;

/** Destination cover photo + extract from Indonesian Wikipedia. */
public final class DestinationMedia {
    @Nullable public final String photoUrl;
    @Nullable public final String description;

    public DestinationMedia(@Nullable String photoUrl, @Nullable String description) {
        this.photoUrl = photoUrl;
        this.description = description;
    }
}
