package com.bandingjalan.app.data.repository

import com.bandingjalan.app.data.api.dto.ForecastResponse
import com.bandingjalan.app.data.api.dto.GeocodingPlace
import com.bandingjalan.app.data.api.dto.NominatimResult
import com.bandingjalan.app.data.api.dto.OsrmResponse
import com.bandingjalan.app.data.db.CandidateEntity
import com.bandingjalan.app.data.db.HomeOriginEntity
import com.bandingjalan.app.data.db.PLACE_SOURCE_NOMINATIM
import com.bandingjalan.app.data.db.PlaceEntity
import com.bandingjalan.app.data.db.SOURCE_API
import com.bandingjalan.app.data.db.WeatherSnapshotEntity

/**
 * Pure DTO -> entity mapping (TechSpec §2: repositories map DTOs, UI never
 * sees DTOs). Kept network-free so the mapping is unit-testable with canned
 * fixtures (TestPlan: repository mapping tests).
 */

/** Admin region for display: prefer admin1, fall back to admin2. */
fun GeocodingPlace.regionLabel(): String? = admin1?.takeIf { it.isNotBlank() } ?: admin2?.takeIf { it.isNotBlank() }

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

/** First OSRM route as (distanceM, durationS); null when no route/no values (FR-12 no-route case). */
fun OsrmResponse.firstRouteDistanceDuration(): Pair<Double, Double>? {
    val route = routes?.firstOrNull() ?: return null
    val distance = route.distance ?: return null
    val duration = route.duration ?: return null
    return distance to duration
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

/**
 * A Nominatim pick becomes a saved place (FR-08b): name/short address/coords
 * from the API, cost from the organizer (never fabricated). Category is the
 * organizer-confirmed value (mapped tag or raw OSM type from the UI).
 */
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
