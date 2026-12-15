package com.bandingjalan.app.data.repository;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.bandingjalan.app.data.api.dto.GeocodingDtos;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/** Unified search result for any place, POI, landmark, or city (Photon / Open-Meteo / Map Picker). */
public final class PlaceSearchItem {
    @NonNull public final String name;
    @Nullable public final String admin1;
    @Nullable public final String country;
    public final double lat;
    public final double lng;
    @Nullable public final String osmKey;
    @Nullable public final String osmValue;
    @NonNull public final String typeLabel;
    @NonNull public final Set<String> suggestedTags;
    @Nullable public final String address;

    public PlaceSearchItem(
            @NonNull String name,
            @Nullable String admin1,
            @Nullable String country,
            double lat,
            double lng,
            @Nullable String osmKey,
            @Nullable String osmValue,
            @NonNull String typeLabel,
            @NonNull Set<String> suggestedTags,
            @Nullable String address
    ) {
        this.name = name;
        this.admin1 = admin1;
        this.country = country;
        this.lat = lat;
        this.lng = lng;
        this.osmKey = osmKey;
        this.osmValue = osmValue;
        this.typeLabel = typeLabel;
        this.suggestedTags = Collections.unmodifiableSet(new LinkedHashSet<>(suggestedTags));
        this.address = address;
    }

    public PlaceSearchItem(@NonNull String name, @Nullable String admin1, double lat, double lng, @NonNull String typeLabel) {
        this(name, admin1, null, lat, lng, null, null, typeLabel, Collections.emptySet(), null);
    }

    @NonNull
    public PlaceSearchItem withCoords(double newLat, double newLng) {
        return new PlaceSearchItem(name, admin1, country, newLat, newLng, osmKey, osmValue, typeLabel, suggestedTags, address);
    }

    @NonNull
    public String subtitle() {
        StringBuilder sb = new StringBuilder();
        if (admin1 != null && !admin1.trim().isEmpty()) {
            sb.append(admin1.trim());
        }
        if (country != null && !country.trim().isEmpty() && !country.equals(admin1)) {
            if (sb.length() > 0) sb.append(" · ");
            sb.append(country.trim());
        }
        return sb.toString();
    }

    @NonNull
    public GeocodingDtos.GeocodingPlace toGeocodingPlace() {
        return new GeocodingDtos.GeocodingPlace(name, lat, lng, admin1, null, country);
    }
}
