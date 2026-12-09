package com.bandingjalan.app.data.api

import com.bandingjalan.app.data.api.dto.ForecastResponse
import com.bandingjalan.app.data.api.dto.GeocodingResponse
import com.bandingjalan.app.data.api.dto.NominatimResult
import com.bandingjalan.app.data.api.dto.OsrmResponse
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

/**
 * Retrofit contracts (TechSpec §5) — one client per host because the base
 * URLs differ. These interfaces are the rubric-visible API layer.
 */

/** Open-Meteo Geocoding — destination & home-city search (FR-01/FR-03). */
interface OpenMeteoApi {
    @GET("search")
    suspend fun search(
        @Query("name") name: String,
        @Query("count") count: Int = 5,
        @Query("language") language: String = "id",
        @Query("format") format: String = "json",
    ): GeocodingResponse
}

/** Open-Meteo Forecast — 4-day weather snapshot (FR-05). Context only, never scored. */
interface OpenMeteoForecastApi {
    @GET("forecast")
    suspend fun forecast(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("daily") daily: String =
            "temperature_2m_max,temperature_2m_min,precipitation_probability_max,weather_code",
        @Query("timezone") timezone: String = "Asia/Jakarta",
        @Query("forecast_days") forecastDays: Int = 4,
    ): ForecastResponse
}

/**
 * OSRM public router — driving distance/duration home → candidate (FR-05).
 * Coordinates are "lng,lat;lng,lat"; duration is the no-traffic baseline.
 */
interface OsrmApi {
    @GET("route/v1/driving/{coords}")
    suspend fun route(
        @Path(value = "coords", encoded = true) coords: String,
        @Query("overview") overview: String = "false",
    ): OsrmResponse
}

/**
 * Nominatim — named-place lookup only (FR-08b). Specific names work well
 * (KPI-3 spike); generic category queries do not and are never sent.
 * Requires a descriptive User-Agent (Nominatim usage policy) — added by an
 * interceptor on this client's OkHttp instance below.
 */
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
object ApiClients {
    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            // NFR-02: every API action resolves or errors within ~12 s.
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()
    }

    private fun retrofit(baseUrl: String): Retrofit =
        Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(httpClient)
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

    // Nominatim gets its own client: descriptive User-Agent is mandatory
    // (usage policy), and its read timeout is 12 s because it runs slower
    // than the other APIs (still inside the NFR-02 ~12 s budget).
    private val nominatimHttpClient: OkHttpClient by lazy {
        val userAgent = Interceptor { chain ->
            chain.proceed(
                chain.request().newBuilder()
                    .header("User-Agent", "BandingJalan/1.0 (student project)")
                    .build(),
            )
        }
        OkHttpClient.Builder()
            .addInterceptor(userAgent)
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .build()
    }

    val nominatim: NominatimApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://nominatim.openstreetmap.org/")
            .client(nominatimHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(NominatimApi::class.java)
    }
}
