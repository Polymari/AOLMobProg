package com.bandingjalan.app.data.api.dto;

import androidx.annotation.Nullable;

import com.google.gson.annotations.SerializedName;

import java.util.List;

/** Photon (Komoot OSM Search) DTOs: GET /api and GET /reverse. */
public final class PhotonDtos {

    private PhotonDtos() {}

    public static class PhotonResponse {
        @Nullable public List<PhotonFeature> features;
    }

    public static class PhotonFeature {
        @Nullable public PhotonGeometry geometry;
        @Nullable public PhotonProperties properties;
    }

    public static class PhotonGeometry {
        /** GeoJSON Point coordinates: [longitude, latitude]. */
        @Nullable public List<Double> coordinates;
    }

    public static class PhotonProperties {
        @Nullable public String name;
        @Nullable public String country;
        @Nullable public String state;
        @Nullable public String county;
        @Nullable public String city;
        @Nullable public String locality;
        @Nullable public String district;
        @Nullable public String street;
        @SerializedName("osm_key")
        @Nullable public String osmKey;
        @SerializedName("osm_value")
        @Nullable public String osmValue;
        @Nullable public String type;
    }
}
