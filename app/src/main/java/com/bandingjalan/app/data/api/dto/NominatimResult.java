package com.bandingjalan.app.data.api.dto;

import androidx.annotation.Nullable;

import com.google.gson.annotations.SerializedName;

/** Nominatim search DTO: GET /search?format=jsonv2. */
public class NominatimResult {
    @SerializedName("display_name")
    @Nullable public String displayName;
    @Nullable public String lat;
    @Nullable public String lon;
    @SerializedName("class")
    @Nullable public String osmClass;
    @Nullable public String type;

    public NominatimResult() {}

    public NominatimResult(
            @Nullable String displayName,
            @Nullable String lat,
            @Nullable String lon,
            @Nullable String osmClass,
            @Nullable String type
    ) {
        this.displayName = displayName;
        this.lat = lat;
        this.lon = lon;
        this.osmClass = osmClass;
        this.type = type;
    }
}
