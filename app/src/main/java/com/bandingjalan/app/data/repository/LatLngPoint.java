package com.bandingjalan.app.data.repository;

import java.util.Objects;

/** Simple immutable (lat, lng) coordinate pair for routes and map pins. */
public final class LatLngPoint {
    public final double lat;
    public final double lng;

    public LatLngPoint(double lat, double lng) {
        this.lat = lat;
        this.lng = lng;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof LatLngPoint)) return false;
        LatLngPoint that = (LatLngPoint) o;
        return Double.compare(that.lat, lat) == 0 && Double.compare(that.lng, lng) == 0;
    }

    @Override
    public int hashCode() {
        return Objects.hash(lat, lng);
    }
}
