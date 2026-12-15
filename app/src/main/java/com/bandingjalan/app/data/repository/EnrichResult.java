package com.bandingjalan.app.data.repository;

/** Outcome of an enrichment pass (distance + weather). */
public final class EnrichResult {
    public final boolean hasCoordinates;
    public final boolean distanceOk;
    public final boolean weatherOk;
    public final boolean homeOriginSet;

    public EnrichResult(boolean hasCoordinates, boolean distanceOk, boolean weatherOk, boolean homeOriginSet) {
        this.hasCoordinates = hasCoordinates;
        this.distanceOk = distanceOk;
        this.weatherOk = weatherOk;
        this.homeOriginSet = homeOriginSet;
    }
}
