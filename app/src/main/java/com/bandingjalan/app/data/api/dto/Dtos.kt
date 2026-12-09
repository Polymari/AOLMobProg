package com.bandingjalan.app.data.api.dto

import com.google.gson.annotations.SerializedName

/**
 * DTOs for the three Phase 1 APIs (TechSpec §5). Property names match the
 * JSON keys exactly so Gson maps them without annotations. Every field is
 * nullable: the UI must render missing API data as "—", never crash (FR-12).
 */

// ---- Open-Meteo Geocoding: GET /v1/search ----
data class GeocodingResponse(
    val results: List<GeocodingPlace>? = null,
)

data class GeocodingPlace(
    val id: Int? = null,
    val name: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val country: String? = null,
    val admin1: String? = null,
    val admin2: String? = null,
    val timezone: String? = null,
)

// ---- Open-Meteo Forecast: GET /v1/forecast?daily=... ----
data class ForecastResponse(
    val daily: DailyForecast? = null,
)

data class DailyForecast(
    val time: List<String?>? = null,
    val temperature_2m_max: List<Double?>? = null,
    val temperature_2m_min: List<Double?>? = null,
    val precipitation_probability_max: List<Int?>? = null,
    val weather_code: List<Int?>? = null,
)

// ---- OSRM: GET /route/v1/driving/{lng,lat;lng,lat} ----
data class OsrmResponse(
    val routes: List<OsrmRoute>? = null,
    val code: String? = null,
)

data class OsrmRoute(
    val distance: Double? = null,
    val duration: Double? = null,
)

// ---- Nominatim: GET /search?format=jsonv2 (FR-08b named-place lookup) ----
// lat/lon arrive as strings in the JSON; the mapper parses them defensively.
// "class" is a Kotlin keyword, hence osmClass with @SerializedName.
data class NominatimResult(
    @SerializedName("display_name") val displayName: String? = null,
    val lat: String? = null,
    val lon: String? = null,
    @SerializedName("class") val osmClass: String? = null,
    val type: String? = null,
)
