package com.bandingjalan.app.data.repository;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/** Nearby Indonesian landmark from Wikipedia Geosearch. */
public final class NearbyLandmark {
    @NonNull public final String title;
    @Nullable public final String description;
    public final double lat;
    public final double lng;
    @Nullable public final String thumbnailUrl;

    public NearbyLandmark(
            @NonNull String title,
            @Nullable String description,
            double lat,
            double lng,
            @Nullable String thumbnailUrl
    ) {
        this.title = title;
        this.description = description;
        this.lat = lat;
        this.lng = lng;
        this.thumbnailUrl = thumbnailUrl;
    }
}
