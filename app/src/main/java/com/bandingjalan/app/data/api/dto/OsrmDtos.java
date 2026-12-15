package com.bandingjalan.app.data.api.dto;

import androidx.annotation.Nullable;

import java.util.List;

/** OSRM public router DTOs. */
public final class OsrmDtos {

    private OsrmDtos() {}

    public static class OsrmResponse {
        @Nullable public List<OsrmRoute> routes;
        @Nullable public String code;
    }

    public static class OsrmRoute {
        @Nullable public Double distance;
        @Nullable public Double duration;
        @Nullable public OsrmGeometry geometry;
    }

    public static class OsrmGeometry {
        @Nullable public String type;
        /** GeoJSON LineString coordinates: each entry is [longitude, latitude]. */
        @Nullable public List<List<Double>> coordinates;
    }
}
