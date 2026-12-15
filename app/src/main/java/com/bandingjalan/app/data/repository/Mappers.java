package com.bandingjalan.app.data.repository;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.bandingjalan.app.data.api.dto.ForecastDtos;
import com.bandingjalan.app.data.api.dto.GeocodingDtos;
import com.bandingjalan.app.data.api.dto.NominatimResult;
import com.bandingjalan.app.data.api.dto.OsrmDtos;
import com.bandingjalan.app.data.api.dto.PhotonDtos;
import com.bandingjalan.app.data.api.dto.WikiDtos;
import com.bandingjalan.app.data.db.CandidateEntity;
import com.bandingjalan.app.data.db.DbConstants;
import com.bandingjalan.app.data.db.HomeOriginEntity;
import com.bandingjalan.app.data.db.PlaceEntity;
import com.bandingjalan.app.data.db.WeatherSnapshotEntity;
import com.bandingjalan.app.domain.Scoring;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Pure DTO -> domain/entity mappers (network-free so all mappers are unit-testable). */
public final class Mappers {

    private Mappers() {}

    @Nullable
    public static String regionLabel(@NonNull GeocodingDtos.GeocodingPlace place) {
        if (!isBlank(place.admin1)) return place.admin1;
        if (!isBlank(place.admin2)) return place.admin2;
        return null;
    }

    @Nullable
    public static PlaceSearchItem toPlaceSearchItem(@NonNull GeocodingDtos.GeocodingPlace place) {
        if (isBlank(place.name) || place.latitude == null || place.longitude == null) return null;
        return new PlaceSearchItem(
                place.name,
                regionLabel(place),
                place.country,
                place.latitude,
                place.longitude,
                null,
                null,
                "Kota",
                Collections.emptySet(),
                null
        );
    }

    @Nullable
    public static PlaceSearchItem toPlaceSearchItem(@NonNull PhotonDtos.PhotonFeature feature) {
        if (feature.geometry == null || feature.geometry.coordinates == null || feature.geometry.coordinates.size() < 2) {
            return null;
        }
        double lng = feature.geometry.coordinates.get(0);
        double lat = feature.geometry.coordinates.get(1);
        PhotonDtos.PhotonProperties props = feature.properties;
        if (props == null) return null;

        String displayName = firstNonBlank(props.name, props.street, props.locality, props.city);
        if (displayName == null) return null;

        Set<String> regionParts = new LinkedHashSet<>();
        if (!isBlank(props.city) && !props.city.equalsIgnoreCase(displayName)) {
            regionParts.add(props.city);
        }
        if (!isBlank(props.state) && !props.state.equalsIgnoreCase(displayName)) {
            regionParts.add(props.state);
        }
        String region = join(regionParts, ", ");
        if (region.isEmpty()) {
            region = firstNonBlank(props.county, props.state);
        }

        String tag = Scoring.nominatimTag(props.osmKey, props.osmValue);
        Set<String> suggested = !tag.isEmpty() ? Collections.singleton(tag) : Collections.emptySet();

        Set<String> addrParts = new LinkedHashSet<>();
        addIfNonBlank(addrParts, props.street);
        addIfNonBlank(addrParts, props.district);
        addIfNonBlank(addrParts, props.city);
        addIfNonBlank(addrParts, props.state);
        addIfNonBlank(addrParts, props.country);
        String address = join(addrParts, ", ");

        return new PlaceSearchItem(
                displayName,
                region,
                props.country,
                lat,
                lng,
                props.osmKey,
                props.osmValue,
                Scoring.osmTypeLabel(props.osmKey, props.osmValue),
                suggested,
                address.isEmpty() ? null : address
        );
    }

    @Nullable
    public static CandidateEntity toCandidateShell(@NonNull GeocodingDtos.GeocodingPlace place, long groupId, long createdAt) {
        if (isBlank(place.name) || place.latitude == null || place.longitude == null) return null;
        return new CandidateEntity(
                groupId,
                DbConstants.SOURCE_API,
                place.name,
                regionLabel(place),
                place.latitude,
                place.longitude,
                "",
                createdAt
        );
    }

    @NonNull
    public static CandidateEntity toCandidateShell(@NonNull PlaceSearchItem item, long groupId, long createdAt) {
        return new CandidateEntity(
                groupId,
                DbConstants.SOURCE_API,
                item.name,
                item.admin1,
                item.lat,
                item.lng,
                Scoring.tagsToCsv(item.suggestedTags),
                createdAt
        );
    }

    @Nullable
    public static HomeOriginEntity toHomeOrigin(@NonNull GeocodingDtos.GeocodingPlace place) {
        if (isBlank(place.name) || place.latitude == null || place.longitude == null) return null;
        return new HomeOriginEntity(place.name, regionLabel(place), place.latitude, place.longitude, "", 0L, 1);
    }

    @NonNull
    public static List<WeatherSnapshotEntity> toSnapshots(
            @NonNull ForecastDtos.ForecastResponse response,
            long candidateId,
            long fetchedAt
    ) {
        if (response.daily == null || response.daily.time == null) return Collections.emptyList();
        List<String> days = response.daily.time;
        List<Double> maxTemps = response.daily.temperature_2m_max != null ? response.daily.temperature_2m_max : Collections.emptyList();
        List<Double> minTemps = response.daily.temperature_2m_min != null ? response.daily.temperature_2m_min : Collections.emptyList();
        List<Integer> precip = response.daily.precipitation_probability_max != null ? response.daily.precipitation_probability_max : Collections.emptyList();
        List<Integer> codes = response.daily.weather_code != null ? response.daily.weather_code : Collections.emptyList();

        List<WeatherSnapshotEntity> out = new ArrayList<>();
        for (int i = 0; i < days.size(); i++) {
            String isoDate = days.get(i);
            if (isBlank(isoDate)) continue;
            out.add(new WeatherSnapshotEntity(
                    candidateId,
                    isoDate,
                    getOrNull(minTemps, i),
                    getOrNull(maxTemps, i),
                    getOrNull(precip, i),
                    getOrNull(codes, i),
                    fetchedAt
            ));
        }
        return out;
    }

    @NonNull
    public static LiveWeatherBundle toLiveWeatherBundle(
            @NonNull ForecastDtos.ForecastResponse response,
            long fetchedAt
    ) {
        LiveWeatherBundle.LiveCurrentWeather liveCurrent = null;
        if (response.current != null && response.current.temperature_2m != null) {
            ForecastDtos.CurrentWeather c = response.current;
            liveCurrent = new LiveWeatherBundle.LiveCurrentWeather(
                    c.temperature_2m,
                    c.apparent_temperature,
                    c.relative_humidity_2m,
                    c.wind_speed_10m,
                    c.precipitation,
                    c.weather_code,
                    c.is_day == null || c.is_day == 1
            );
        }

        List<String> times = (response.hourly != null && response.hourly.time != null) ? response.hourly.time : Collections.emptyList();
        List<Double> temps = (response.hourly != null && response.hourly.temperature_2m != null) ? response.hourly.temperature_2m : Collections.emptyList();
        List<Integer> probs = (response.hourly != null && response.hourly.precipitation_probability != null) ? response.hourly.precipitation_probability : Collections.emptyList();
        List<Integer> codes = (response.hourly != null && response.hourly.weather_code != null) ? response.hourly.weather_code : Collections.emptyList();

        String currentPrefix = null;
        if (response.current != null && response.current.time != null && response.current.time.length() >= 13) {
            currentPrefix = response.current.time.substring(0, 13);
        }
        int startIdx = 0;
        if (currentPrefix != null) {
            for (int i = 0; i < times.size(); i++) {
                String t = times.get(i);
                if (t != null && t.startsWith(currentPrefix)) {
                    startIdx = i;
                    break;
                }
            }
        }
        int endIdx = Math.min(startIdx + 24, times.size());
        List<LiveWeatherBundle.HourlyWeatherPoint> next24 = new ArrayList<>();
        for (int i = startIdx; i < endIdx; i++) {
            String t = times.get(i);
            if (isBlank(t)) continue;
            next24.add(new LiveWeatherBundle.HourlyWeatherPoint(
                    t,
                    getOrNull(temps, i),
                    getOrNull(probs, i),
                    getOrNull(codes, i)
            ));
        }
        return new LiveWeatherBundle(liveCurrent, next24, fetchedAt);
    }

    /** First OSRM route as [distanceM, durationS]; null when missing. */
    @Nullable
    public static double[] firstRouteDistanceDuration(@NonNull OsrmDtos.OsrmResponse response) {
        if (response.routes == null || response.routes.isEmpty()) return null;
        OsrmDtos.OsrmRoute route = response.routes.get(0);
        if (route == null || route.distance == null || route.duration == null) return null;
        return new double[]{route.distance, route.duration};
    }

    /** First OSRM route GeoJSON LineString as LatLngPoint list. */
    @NonNull
    public static List<LatLngPoint> firstRouteGeometry(@NonNull OsrmDtos.OsrmResponse response) {
        if (response.routes == null || response.routes.isEmpty()) return Collections.emptyList();
        OsrmDtos.OsrmRoute route = response.routes.get(0);
        if (route == null || route.geometry == null || route.geometry.coordinates == null) {
            return Collections.emptyList();
        }
        List<LatLngPoint> out = new ArrayList<>();
        for (List<Double> pt : route.geometry.coordinates) {
            if (pt != null && pt.size() >= 2 && pt.get(0) != null && pt.get(1) != null) {
                out.add(new LatLngPoint(pt.get(1), pt.get(0)));
            }
        }
        return out;
    }

    @NonNull
    public static List<NearbyLandmark> toNearbyLandmarks(@NonNull WikiDtos.WikiGeoResponse response) {
        if (response.query == null || response.query.pages == null) return Collections.emptyList();
        List<NearbyLandmark> out = new ArrayList<>();
        for (WikiDtos.WikiPage page : response.query.pages.values()) {
            if (page == null || isBlank(page.title)) continue;
            if (page.coordinates == null || page.coordinates.isEmpty()) continue;
            WikiDtos.WikiCoord coord = page.coordinates.get(0);
            if (coord == null || coord.lat == null || coord.lon == null) continue;
            out.add(new NearbyLandmark(
                    page.title,
                    !isBlank(page.description) ? page.description : null,
                    coord.lat,
                    coord.lon,
                    page.thumbnail != null ? page.thumbnail.source : null
            ));
        }
        out.sort((a, b) -> Boolean.compare(b.thumbnailUrl != null, a.thumbnailUrl != null));
        return out;
    }

    @Nullable
    public static String shortName(@NonNull NominatimResult result) {
        if (result.displayName == null) return null;
        String[] parts = result.displayName.split(",");
        if (parts.length == 0) return null;
        String first = parts[0].trim();
        return first.isEmpty() ? null : first;
    }

    @Nullable
    public static LatLngPoint coords(@NonNull NominatimResult result) {
        if (result.lat == null || result.lon == null) return null;
        try {
            return new LatLngPoint(Double.parseDouble(result.lat), Double.parseDouble(result.lon));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    @Nullable
    public static PlaceEntity toPlaceEntity(
            @NonNull NominatimResult result,
            long candidateId,
            @NonNull String category,
            long estCost
    ) {
        String name = shortName(result);
        LatLngPoint pt = coords(result);
        if (name == null || pt == null) return null;
        return new PlaceEntity(
                candidateId,
                name,
                category.trim(),
                result.displayName != null ? result.displayName.trim() : null,
                pt.lat,
                pt.lng,
                estCost,
                DbConstants.PLACE_SOURCE_NOMINATIM,
                System.currentTimeMillis()
        );
    }

    @Nullable
    private static <T> T getOrNull(@NonNull List<T> list, int idx) {
        return idx >= 0 && idx < list.size() ? list.get(idx) : null;
    }

    private static boolean isBlank(@Nullable String s) {
        return s == null || s.trim().isEmpty();
    }

    @Nullable
    private static String firstNonBlank(@Nullable String... values) {
        for (String v : values) {
            if (!isBlank(v)) return v;
        }
        return null;
    }

    private static void addIfNonBlank(@NonNull Set<String> target, @Nullable String value) {
        if (!isBlank(value)) target.add(value);
    }

    @NonNull
    private static String join(@NonNull Set<String> parts, @NonNull String sep) {
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (sb.length() > 0) sb.append(sep);
            sb.append(p);
        }
        return sb.toString();
    }
}
