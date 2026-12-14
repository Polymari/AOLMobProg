package com.bandingjalan.app.data.api

import com.bandingjalan.app.data.api.dto.ForecastResponse
import com.bandingjalan.app.data.api.dto.GeocodingResponse
import com.bandingjalan.app.data.api.dto.NominatimResult
import com.bandingjalan.app.data.api.dto.OsrmResponse
import com.bandingjalan.app.data.api.dto.PhotonResponse
import com.bandingjalan.app.data.api.dto.WikiGeoResponse
import com.bandingjalan.app.data.api.dto.WikiSummaryResponse
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

/**
 * Retrofit contracts for public travel/weather/routing/place APIs (zero API key).
 */

/** Open-Meteo Geocoding — city fallback search (FR-01/FR-03). */
interface OpenMeteoApi {
    @GET("search")
    suspend fun search(
        @Query("name") name: String,
        @Query("count") count: Int = 5,
        @Query("language") language: String = "id",
        @Query("format") format: String = "json",
    ): GeocodingResponse
}

/** Open-Meteo Forecast — live current + 24h hourly + 7-day daily weather. */
interface OpenMeteoForecastApi {
    @GET("forecast")
    suspend fun forecast(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("current") current: String =
            "temperature_2m,apparent_temperature,relative_humidity_2m,precipitation,weather_code,wind_speed_10m,is_day",
        @Query("hourly") hourly: String =
            "temperature_2m,precipitation_probability,weather_code",
        @Query("daily") daily: String =
            "temperature_2m_max,temperature_2m_min,precipitation_probability_max,weather_code,uv_index_max",
        @Query("timezone") timezone: String = "auto",
        @Query("forecast_days") forecastDays: Int = 7,
    ): ForecastResponse
}

/** OSRM public router — driving distance, duration, and GeoJSON road geometry. */
interface OsrmApi {
    @GET("route/v1/driving/{coords}")
    suspend fun route(
        @Path(value = "coords", encoded = true) coords: String,
        @Query("overview") overview: String = "simplified",
        @Query("geometries") geometries: String = "geojson",
    ): OsrmResponse
}

/** Nominatim — named-place fallback lookup (FR-08b). */
interface NominatimApi {
    @GET("search")
    suspend fun search(
        @Query("q") query: String,
        @Query("format") format: String = "jsonv2",
        @Query("limit") limit: Int = 5,
        @Query("addressdetails") addressDetails: Int = 1,
        @Query("accept-language") language: String = "id",
    ): List<NominatimResult>
}

/** Photon (Komoot OSM geocoder) — universal place, POI, landmark, and city search + reverse geocoding. */
interface PhotonApi {
    @GET("api")
    suspend fun search(
        @Query("q") query: String,
        @Query("limit") limit: Int = 8,
        @Query("lat") lat: Double? = null,
        @Query("lon") lon: Double? = null,
    ): PhotonResponse

    @GET("reverse")
    suspend fun reverse(
        @Query("lat") lat: Double,
        @Query("lon") lon: Double,
        @Query("limit") limit: Int = 1,
    ): PhotonResponse
}

/** Indonesian Wikipedia API — nearby landmark discovery + destination cover photos. */
interface WikipediaApi {
    @GET("w/api.php")
    suspend fun geosearch(
        @Query("action") action: String = "query",
        @Query("generator") generator: String = "geosearch",
        @Query("ggscoord") coord: String,
        @Query("ggsradius") radiusMeters: Int = 10000,
        @Query("ggslimit") limit: Int = 8,
        @Query("prop") prop: String = "coordinates|pageimages|description",
        @Query("pithumbsize") thumbSize: Int = 480,
        @Query("format") format: String = "json",
    ): WikiGeoResponse

    @GET("api/rest_v1/page/summary/{title}")
    suspend fun summary(
        @Path("title") title: String,
    ): WikiSummaryResponse
}

object ApiClients {
    private val userAgentInterceptor = Interceptor { chain ->
        chain.proceed(
            chain.request().newBuilder()
                .header("User-Agent", "BandingJalan/1.0 (Android student project)")
                .build(),
        )
    }

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .addInterceptor(userAgentInterceptor)
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()
    }

    private val slowerHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .addInterceptor(userAgentInterceptor)
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .build()
    }

    private fun retrofit(baseUrl: String, client: OkHttpClient = httpClient): Retrofit =
        Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()

    val openMeteo: OpenMeteoApi by lazy {
        retrofit("https://geocoding-api.open-meteo.com/v1/").create(OpenMeteoApi::class.java)
    }

    val openMeteoForecast: OpenMeteoForecastApi by lazy {
        retrofit("https://api.open-meteo.com/v1/").create(OpenMeteoForecastApi::class.java)
    }

    val osrm: OsrmApi by lazy {
        retrofit("https://router.project-osrm.org/").create(OsrmApi::class.java)
    }

    val nominatim: NominatimApi by lazy {
        retrofit("https://nominatim.openstreetmap.org/", slowerHttpClient).create(NominatimApi::class.java)
    }

    val photon: PhotonApi by lazy {
        retrofit("https://photon.komoot.io/").create(PhotonApi::class.java)
    }

    val wikipediaId: WikipediaApi by lazy {
        retrofit("https://id.wikipedia.org/").create(WikipediaApi::class.java)
    }
}
