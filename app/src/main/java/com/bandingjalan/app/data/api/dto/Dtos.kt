package com.bandingjalan.app.data.api.dto

import com.google.gson.annotations.SerializedName

/**
 * DTOs for BandingJalan's public APIs. Every field is nullable so missing
 * fields degrade gracefully to "—" rather than crashing (FR-12).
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

// ---- Open-Meteo Forecast: GET /v1/forecast?current=...&hourly=...&daily=... ----
data class ForecastResponse(
    val daily: DailyForecast? = null,
    val current: CurrentWeather? = null,
    val hourly: HourlyForecast? = null,
)

data class CurrentWeather(
    val time: String? = null,
    val temperature_2m: Double? = null,
    val apparent_temperature: Double? = null,
    val relative_humidity_2m: Int? = null,
    val precipitation: Double? = null,
    val weather_code: Int? = null,
    val wind_speed_10m: Double? = null,
    val is_day: Int? = null,
)

data class HourlyForecast(
    val time: List<String?>? = null,
    val temperature_2m: List<Double?>? = null,
    val precipitation_probability: List<Int?>? = null,
    val weather_code: List<Int?>? = null,
)

data class DailyForecast(
    val time: List<String?>? = null,
    val temperature_2m_max: List<Double?>? = null,
    val temperature_2m_min: List<Double?>? = null,
    val precipitation_probability_max: List<Int?>? = null,
    val weather_code: List<Int?>? = null,
    val uv_index_max: List<Double?>? = null,
)

// ---- OSRM: GET /route/v1/driving/{lng,lat;lng,lat}?overview=simplified&geometries=geojson ----
data class OsrmResponse(
    val routes: List<OsrmRoute>? = null,
    val code: String? = null,
)

data class OsrmRoute(
    val distance: Double? = null,
    val duration: Double? = null,
    val geometry: OsrmGeometry? = null,
)

data class OsrmGeometry(
    val type: String? = null,
    /** GeoJSON LineString coordinates: each entry is [longitude, latitude]. */
    val coordinates: List<List<Double>>? = null,
)

// ---- Nominatim: GET /search?format=jsonv2 ----
data class NominatimResult(
    @SerializedName("display_name") val displayName: String? = null,
    val lat: String? = null,
    val lon: String? = null,
    @SerializedName("class") val osmClass: String? = null,
    val type: String? = null,
)

// ---- Photon (Komoot OSM Search): GET /api and GET /reverse ----
data class PhotonResponse(
    val features: List<PhotonFeature>? = null,
)

data class PhotonFeature(
    val geometry: PhotonGeometry? = null,
    val properties: PhotonProperties? = null,
)

data class PhotonGeometry(
    /** GeoJSON Point coordinates: [longitude, latitude]. */
    val coordinates: List<Double>? = null,
)

data class PhotonProperties(
    val name: String? = null,
    val country: String? = null,
    val state: String? = null,
    val county: String? = null,
    val city: String? = null,
    val locality: String? = null,
    val district: String? = null,
    val street: String? = null,
    @SerializedName("osm_key") val osmKey: String? = null,
    @SerializedName("osm_value") val osmValue: String? = null,
    val type: String? = null,
)

// ---- Wikipedia ID API: Geosearch & REST Page Summary ----
data class WikiGeoResponse(
    val query: WikiGeoQuery? = null,
)

data class WikiGeoQuery(
    val pages: Map<String, WikiPage>? = null,
)

data class WikiPage(
    val pageid: Long? = null,
    val title: String? = null,
    val description: String? = null,
    val thumbnail: WikiThumbnail? = null,
    val coordinates: List<WikiCoord>? = null,
)

data class WikiThumbnail(
    val source: String? = null,
    val width: Int? = null,
    val height: Int? = null,
)

data class WikiCoord(
    val lat: Double? = null,
    val lon: Double? = null,
)

data class WikiSummaryResponse(
    val title: String? = null,
    val description: String? = null,
    val extract: String? = null,
    val thumbnail: WikiThumbnail? = null,
    @SerializedName("originalimage") val originalImage: WikiThumbnail? = null,
)
