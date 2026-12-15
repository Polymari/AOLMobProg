package com.bandingjalan.app.data;

import androidx.annotation.NonNull;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/** Curated starter preset: name/region/coordinates/tags only (never prefilled costs or crowd). */
public final class PresetDestination {
    @NonNull public final String name;
    @NonNull public final String admin1;
    public final double lat;
    public final double lng;
    @NonNull public final Set<String> tags;

    public PresetDestination(
            @NonNull String name,
            @NonNull String admin1,
            double lat,
            double lng,
            @NonNull Set<String> tags
    ) {
        this.name = name;
        this.admin1 = admin1;
        this.lat = lat;
        this.lng = lng;
        this.tags = Collections.unmodifiableSet(new LinkedHashSet<>(tags));
    }
}
