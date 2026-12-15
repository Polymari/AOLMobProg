package com.bandingjalan.app.data.api.dto;

import androidx.annotation.Nullable;

import com.google.gson.annotations.SerializedName;

import java.util.List;
import java.util.Map;

/** Indonesian Wikipedia API DTOs: Geosearch & REST Page Summary. */
public final class WikiDtos {

    private WikiDtos() {}

    public static class WikiGeoResponse {
        @Nullable public WikiGeoQuery query;
    }

    public static class WikiGeoQuery {
        @Nullable public Map<String, WikiPage> pages;
    }

    public static class WikiPage {
        @Nullable public Long pageid;
        @Nullable public String title;
        @Nullable public String description;
        @Nullable public WikiThumbnail thumbnail;
        @Nullable public List<WikiCoord> coordinates;
    }

    public static class WikiThumbnail {
        @Nullable public String source;
        @Nullable public Integer width;
        @Nullable public Integer height;
    }

    public static class WikiCoord {
        @Nullable public Double lat;
        @Nullable public Double lon;
    }

    public static class WikiSummaryResponse {
        @Nullable public String title;
        @Nullable public String description;
        @Nullable public String extract;
        @Nullable public WikiThumbnail thumbnail;
        @SerializedName("originalimage")
        @Nullable public WikiThumbnail originalImage;
    }
}
