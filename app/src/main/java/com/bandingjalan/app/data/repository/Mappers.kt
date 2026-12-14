package com.bandingjalan.app.data.repository

import com.bandingjalan.app.data.api.dto.ForecastResponse
import com.bandingjalan.app.data.api.dto.GeocodingPlace
import com.bandingjalan.app.data.api.dto.NominatimResult
import com.bandingjalan.app.data.api.dto.OsrmResponse
import com.bandingjalan.app.data.api.dto.PhotonFeature
import com.bandingjalan.app.data.api.dto.WikiGeoResponse
import com.bandingjalan.app.data.db.CandidateEntity
import com.bandingjalan.app.data.db.HomeOriginEntity
import com.bandingjalan.app.data.db.PLACE_SOURCE_NOMINATIM
import com.bandingjalan.app.data.db.PlaceEntity
import com.bandingjalan.app.data.db.SOURCE_API
import com.bandingjalan.app.data.db.WeatherSnapshotEntity
import com.bandingjalan.app.domain.nominatimTag
import com.bandingjalan.app.domain.osmTypeLabel
import com.bandingjalan.app.domain.tagsToCsv

/**
 * Pure DTO -> domain/entity mapping (network-free so all mappers are unit-testable).
 */

/** Unified search result for any place, POI, landmark, or city (Photon / Open-Meteo / Map Picker). */
data class PlaceSearchItem(
    val name: String,
    val admin1: String? = null,
    val country: String? = null,
    val lat: Double,
    val lng: Double,
    val osmKey: String? = null,
    val osmValue: String? = null,
    val typeLabel: String = "Lokasi",
    val suggestedTags: Set<String> = emptySet(),
    val address: String? = null,
) {
    fun subtitle(): String = listOfNotNull(
        admin1?.takeIf { it.isNotBlank() },
        country?.takeIf { it.isNotBlank() && it != admin1 },
    ).joinToString(" · ")

    fun toGeocodingPlace(): GeocodingPlace = GeocodingPlace(
        name = name,
        latitude = lat,
        longitude = lng,
        admin1 = admin1,
        country = country,
    )
}

/** Live current + hourly + daily weather bundle (not stored in Room; backed by WeatherSnapshotEntity offline). */
data class LiveWeatherBundle(
    val current: LiveCurrentWeather?,
    val hourlyNext24h: List<HourlyWeatherPoint>,
    val fetchedAt: Long,
)

data class LiveCurrentWeather(
    val tempC: Double,
    val feelsLikeC: Double?,
    val humidityPct: Int?,
    val windKmh: Double?,
    val precipMm: Double?,
    val weatherCode: Int?,
    val isDay: Boolean,
)

data class HourlyWeatherPoint(
    val isoTime: String,
    val tempC: Double?,
    val precipProb: Int?,
    val weatherCode: Int?,
)

/** Nearby Indonesian landmark from Wikipedia Geosearch. */
data class NearbyLandmark(
    val title: String,
    val description: String?,
    val lat: Double,
    val lng: Double,
    val thumbnailUrl: String?,
)

/** Destination cover photo + extract from Wikipedia ID. */
data class DestinationMedia(
    val photoUrl: String?,
    val description: String?,
)

/** Admin region for display: prefer admin1, fall back to admin2. */
fun GeocodingPlace.regionLabel(): String? = admin1?.takeIf { it.isNotBlank() } ?: admin2?.takeIf { it.isNotBlank() }

fun GeocodingPlace.toPlaceSearchItem(): PlaceSearchItem? {
    val placeName = name?.takeIf { it.isNotBlank() } ?: return null
    val placeLat = latitude ?: return null
    val placeLng = longitude ?: return null
    return PlaceSearchItem(
        name = placeName,
        admin1 = regionLabel(),
        country = country,
        lat = placeLat,
        lng = placeLng,
        typeLabel = "Kota",
    )
}

fun PhotonFeature.toPlaceSearchItem(): PlaceSearchItem? {
    val coords = geometry?.coordinates ?: return null
    if (coords.size < 2) return null
    val lng = coords[0]
    val lat = coords[1]
    val props = properties ?: return null
    val displayName = props.name?.takeIf { it.isNotBlank() }
        ?: props.street?.takeIf { it.isNotBlank() }
        ?: props.locality?.takeIf { it.isNotBlank() }
        ?: props.city?.takeIf { it.isNotBlank() }
        ?: return null
    val region = listOfNotNull(
        props.city?.takeIf { it.isNotBlank() && !it.equals(displayName, ignoreCase = true) },
        props.state?.takeIf { it.isNotBlank() && !it.equals(displayName, ignoreCase = true) },
    ).distinct().joinToString(", ").ifBlank { props.county ?: props.state }
    val tag = nominatimTag(props.osmKey, props.osmValue)
    val address = listOfNotNull(props.street, props.district, props.city, props.state, props.country)
        .filter { it.isNotBlank() }
        .distinct()
        .joinToString(", ")
        .ifBlank { null }
    return PlaceSearchItem(
        name = displayName,
        admin1 = region,
        country = props.country,
        lat = lat,
        lng = lng,
        osmKey = props.osmKey,
        osmValue = props.osmValue,
        typeLabel = osmTypeLabel(props.osmKey, props.osmValue),
        suggestedTags = if (tag.isNotBlank()) setOf(tag) else emptySet(),
        address = address,
    )
}

/** A geocoding result becomes a usable candidate shell only with name + coordinates (FR-03). */
fun GeocodingPlace.toCandidateShell(groupId: Long, createdAt: Long): CandidateEntity? {
    val placeName = name?.takeIf { it.isNotBlank() } ?: return null
    val placeLat = latitude ?: return null
    val placeLng = longitude ?: return null
    return CandidateEntity(
        groupId = groupId,
        source = SOURCE_API,
        name = placeName,
        admin1 = regionLabel(),
        lat = placeLat,
        lng = placeLng,
        createdAt = createdAt,
        updatedAt = createdAt,
    )
}

fun PlaceSearchItem.toCandidateShell(groupId: Long, createdAt: Long): CandidateEntity =
    CandidateEntity(
        groupId = groupId,
        source = SOURCE_API,
        name = name,
        admin1 = admin1,
        lat = lat,
        lng = lng,
        activityTags = tagsToCsv(suggestedTags),
        createdAt = createdAt,
        updatedAt = createdAt,
        dirty = 1,
    )

/** A geocoding result becomes the single home origin (FR-01). */
fun GeocodingPlace.toHomeOrigin(): HomeOriginEntity? {
    val placeName = name?.takeIf { it.isNotBlank() } ?: return null
    val placeLat = latitude ?: return null
    val placeLng = longitude ?: return null
    return HomeOriginEntity(name = placeName, admin1 = regionLabel(), lat = placeLat, lng = placeLng)
}

/**
 * Forecast daily arrays zip into snapshot rows by index; a shorter array
 * simply yields nulls for the missing tail instead of crashing (FR-12).
 */
fun ForecastResponse.toSnapshots(candidateId: Long, fetchedAt: Long): List<WeatherSnapshotEntity> {
    val days = daily?.time ?: return emptyList()
    val maxTemps = daily.temperature_2m_max.orEmpty()
    val minTemps = daily.temperature_2m_min.orEmpty()
    val precip = daily.precipitation_probability_max.orEmpty()
    val codes = daily.weather_code.orEmpty()
    return days.mapIndexedNotNull { index, date ->
        val isoDate = date?.takeIf { it.isNotBlank() } ?: return@mapIndexedNotNull null
        WeatherSnapshotEntity(
            candidateId = candidateId,
            date = isoDate,
            tempMin = minTemps.getOrNull(index),
            tempMax = maxTemps.getOrNull(index),
            precipProb = precip.getOrNull(index),
            weatherCode = codes.getOrNull(index),
            fetchedAt = fetchedAt,
            updatedAt = fetchedAt,
        )
    }
}

/** Map live current + next 24h hourly forecast from an Open-Meteo response. */
fun ForecastResponse.toLiveWeatherBundle(fetchedAt: Long): LiveWeatherBundle {
    val liveCurrent = current?.temperature_2m?.let { temp ->
        LiveCurrentWeather(
            tempC = temp,
            feelsLikeC = current.apparent_temperature,
            humidityPct = current.relative_humidity_2m,
            windKmh = current.wind_speed_10m,
            precipMm = current.precipitation,
            weatherCode = current.weather_code,
            isDay = (current.is_day ?: 1) == 1,
        )
    }
    val times = hourly?.time.orEmpty()
    val temps = hourly?.temperature_2m.orEmpty()
    val probs = hourly?.precipitation_probability.orEmpty()
    val codes = hourly?.weather_code.orEmpty()
    // Start from the current hour if present in the array, else index 0.
    val currentHourPrefix = current?.time?.take(13) // "yyyy-MM-ddTHH"
    val startIdx = if (!currentHourPrefix.isNullOrBlank()) {
        times.indexOfFirst { it?.startsWith(currentHourPrefix) == true }.coerceAtLeast(0)
    } else {
        0
    }
    val next24 = (startIdx until minOf(startIdx + 24, times.size)).mapNotNull { i ->
        val t = times.getOrNull(i)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        HourlyWeatherPoint(
            isoTime = t,
            tempC = temps.getOrNull(i),
            precipProb = probs.getOrNull(i),
            weatherCode = codes.getOrNull(i),
        )
    }
    return LiveWeatherBundle(
        current = liveCurrent,
        hourlyNext24h = next24,
        fetchedAt = fetchedAt,
    )
}

/** First OSRM route as (distanceM, durationS); null when no route/no values (FR-12 no-route case). */
fun OsrmResponse.firstRouteDistanceDuration(): Pair<Double, Double>? {
    val route = routes?.firstOrNull() ?: return null
    val distance = route.distance ?: return null
    val duration = route.duration ?: return null
    return distance to duration
}

/** First OSRM route GeoJSON LineString as (lat, lng) pairs for MapLibre drawing. */
fun OsrmResponse.firstRouteGeometry(): List<Pair<Double, Double>> {
    val raw = routes?.firstOrNull()?.geometry?.coordinates ?: return emptyList()
    return raw.mapNotNull { pt ->
        if (pt.size >= 2) pt[1] to pt[0] else null
    }
}

/** Map Wikipedia ID geosearch response to nearby landmarks with coordinates & optional thumbnails. */
fun WikiGeoResponse.toNearbyLandmarks(): List<NearbyLandmark> {
    val pages = query?.pages?.values ?: return emptyList()
    return pages.mapNotNull { page ->
        val title = page.title?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        val coord = page.coordinates?.firstOrNull() ?: return@mapNotNull null
        val lat = coord.lat ?: return@mapNotNull null
        val lng = coord.lon ?: return@mapNotNull null
        // Filter out purely administrative kelurahan/kecamatan stubs when better landmarks exist
        NearbyLandmark(
            title = title,
            description = page.description?.takeIf { it.isNotBlank() },
            lat = lat,
            lng = lng,
            thumbnailUrl = page.thumbnail?.source,
        )
    }.sortedByDescending { it.thumbnailUrl != null }
}

/** Short place name: first segment of display_name ("Farmhouse Lembang, 14, …" -> "Farmhouse Lembang"). */
fun NominatimResult.shortName(): String? =
    displayName?.split(",")?.firstOrNull()?.trim()?.takeIf { it.isNotBlank() }

/** Parsed coordinates; null when Nominatim returned unparseable strings. */
fun NominatimResult.coords(): Pair<Double, Double>? {
    val parsedLat = lat?.toDoubleOrNull() ?: return null
    val parsedLng = lon?.toDoubleOrNull() ?: return null
    return parsedLat to parsedLng
}

fun NominatimResult.toPlaceEntity(candidateId: Long, category: String, estCost: Long): PlaceEntity? {
    val placeName = shortName() ?: return null
    val (placeLat, placeLng) = coords() ?: return null
    return PlaceEntity(
        candidateId = candidateId,
        name = placeName,
        category = category.trim(),
        address = displayName?.trim(),
        lat = placeLat,
        lng = placeLng,
        estCost = estCost,
        source = PLACE_SOURCE_NOMINATIM,
        updatedAt = System.currentTimeMillis(),
    )
}
