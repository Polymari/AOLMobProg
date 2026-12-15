package com.bandingjalan.app.data.api.dto;

import androidx.annotation.Nullable;

import java.util.List;

/** Open-Meteo Geocoding DTOs: GET /v1/search. */
public final class GeocodingDtos {

    private GeocodingDtos() {}

    public static class GeocodingResponse {
        @Nullable public List<GeocodingPlace> results;
    }

    public static class GeocodingPlace {
        @Nullable public Integer id;
        @Nullable public String name;
        @Nullable public Double latitude;
        @Nullable public Double longitude;
        @Nullable public String country;
        @Nullable public String admin1;
        @Nullable public String admin2;
        @Nullable public String timezone;

        public GeocodingPlace() {}

        public GeocodingPlace(
                @Nullable String name,
                @Nullable Double latitude,
                @Nullable Double longitude,
                @Nullable String admin1,
                @Nullable String admin2,
                @Nullable String country
        ) {
            this.name = name;
            this.latitude = latitude;
            this.longitude = longitude;
            this.admin1 = admin1;
            this.admin2 = admin2;
            this.country = country;
        }
    }
}
