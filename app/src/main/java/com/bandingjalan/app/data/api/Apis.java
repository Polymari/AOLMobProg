package com.bandingjalan.app.data.api;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.bandingjalan.app.data.api.dto.ForecastDtos;
import com.bandingjalan.app.data.api.dto.GeocodingDtos;
import com.bandingjalan.app.data.api.dto.NominatimResult;
import com.bandingjalan.app.data.api.dto.OsrmDtos;
import com.bandingjalan.app.data.api.dto.PhotonDtos;
import com.bandingjalan.app.data.api.dto.WikiDtos;

import java.util.List;
import java.util.concurrent.TimeUnit;

import okhttp3.Interceptor;
import okhttp3.OkHttpClient;
import retrofit2.Call;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import retrofit2.http.GET;
import retrofit2.http.Path;
import retrofit2.http.Query;

/** Retrofit contracts and singleton clients for public zero-key APIs. */
public final class Apis {

    private Apis() {}

    public static final String USER_AGENT = "BandingJalan/1.0 (Android student project)";
    public static final String CURRENT_FIELDS =
            "temperature_2m,apparent_temperature,relative_humidity_2m,precipitation,weather_code,wind_speed_10m,is_day";
    public static final String HOURLY_FIELDS =
            "temperature_2m,precipitation_probability,weather_code";
    public static final String DAILY_FIELDS =
            "temperature_2m_max,temperature_2m_min,precipitation_probability_max,weather_code,uv_index_max";

    /** Open-Meteo Geocoding — city fallback search. */
    public interface OpenMeteoApi {
        @GET("search")
        Call<GeocodingDtos.GeocodingResponse> search(
                @Query("name") String name,
                @Query("count") int count,
                @Query("language") String language,
                @Query("format") String format
        );
    }

    /** Open-Meteo Forecast — live current + 24h hourly + 7-day daily weather. */
    public interface OpenMeteoForecastApi {
        @GET("forecast")
        Call<ForecastDtos.ForecastResponse> forecast(
                @Query("latitude") double latitude,
                @Query("longitude") double longitude,
                @Query("current") String current,
                @Query("hourly") String hourly,
                @Query("daily") String daily,
                @Query("timezone") String timezone,
                @Query("forecast_days") int forecastDays
        );
    }

    /** OSRM public router — driving distance, duration, and GeoJSON road geometry. */
    public interface OsrmApi {
        @GET("route/v1/driving/{coords}")
        Call<OsrmDtos.OsrmResponse> route(
                @Path(value = "coords", encoded = true) String coords,
                @Query("overview") String overview,
                @Query("geometries") String geometries
        );
    }

    /** Nominatim — named-place fallback lookup. */
    public interface NominatimApi {
        @GET("search")
        Call<List<NominatimResult>> search(
                @Query("q") String query,
                @Query("format") String format,
                @Query("limit") int limit,
                @Query("addressdetails") int addressDetails,
                @Query("accept-language") String language
        );
    }

    /** Photon (Komoot OSM geocoder) — universal place, POI, landmark, and city search + reverse. */
    public interface PhotonApi {
        @GET("api")
        Call<PhotonDtos.PhotonResponse> search(
                @Query("q") String query,
                @Query("limit") int limit,
                @Query("lat") @Nullable Double lat,
                @Query("lon") @Nullable Double lon,
                @Query("location_bias_scale") @Nullable Double biasScale
        );

        @GET("reverse")
        Call<PhotonDtos.PhotonResponse> reverse(
                @Query("lat") double lat,
                @Query("lon") double lon,
                @Query("limit") int limit
        );
    }

    /** Indonesian Wikipedia API — nearby landmark discovery + destination cover photos. */
    public interface WikipediaApi {
        @GET("w/api.php")
        Call<WikiDtos.WikiGeoResponse> geosearch(
                @Query("action") String action,
                @Query("generator") String generator,
                @Query("ggscoord") String coord,
                @Query("ggsradius") int radiusMeters,
                @Query("ggslimit") int limit,
                @Query("prop") String prop,
                @Query("pithumbsize") int thumbSize,
                @Query("format") String format
        );

        @GET("api/rest_v1/page/summary/{title}")
        Call<WikiDtos.WikiSummaryResponse> summary(
                @Path("title") String title
        );
    }

    private static final Interceptor USER_AGENT_INTERCEPTOR = chain -> chain.proceed(
            chain.request().newBuilder()
                    .header("User-Agent", USER_AGENT)
                    .build()
    );

    private static volatile OkHttpClient httpClient;
    private static volatile OkHttpClient slowerHttpClient;
    private static volatile OpenMeteoApi openMeteo;
    private static volatile OpenMeteoForecastApi openMeteoForecast;
    private static volatile OsrmApi osrm;
    private static volatile NominatimApi nominatim;
    private static volatile PhotonApi photon;
    private static volatile WikipediaApi wikipediaId;

    private static OkHttpClient getHttpClient() {
        if (httpClient == null) {
            synchronized (Apis.class) {
                if (httpClient == null) {
                    httpClient = new OkHttpClient.Builder()
                            .addInterceptor(USER_AGENT_INTERCEPTOR)
                            .connectTimeout(10, TimeUnit.SECONDS)
                            .readTimeout(10, TimeUnit.SECONDS)
                            .build();
                }
            }
        }
        return httpClient;
    }

    private static OkHttpClient getSlowerHttpClient() {
        if (slowerHttpClient == null) {
            synchronized (Apis.class) {
                if (slowerHttpClient == null) {
                    slowerHttpClient = new OkHttpClient.Builder()
                            .addInterceptor(USER_AGENT_INTERCEPTOR)
                            .connectTimeout(10, TimeUnit.SECONDS)
                            .readTimeout(12, TimeUnit.SECONDS)
                            .build();
                }
            }
        }
        return slowerHttpClient;
    }

    private static Retrofit retrofit(@NonNull String baseUrl, @NonNull OkHttpClient client) {
        return new Retrofit.Builder()
                .baseUrl(baseUrl)
                .client(client)
                .addConverterFactory(GsonConverterFactory.create())
                .build();
    }

    @NonNull
    public static OpenMeteoApi openMeteo() {
        if (openMeteo == null) {
            synchronized (Apis.class) {
                if (openMeteo == null) {
                    openMeteo = retrofit("https://geocoding-api.open-meteo.com/v1/", getHttpClient())
                            .create(OpenMeteoApi.class);
                }
            }
        }
        return openMeteo;
    }

    @NonNull
    public static OpenMeteoForecastApi openMeteoForecast() {
        if (openMeteoForecast == null) {
            synchronized (Apis.class) {
                if (openMeteoForecast == null) {
                    openMeteoForecast = retrofit("https://api.open-meteo.com/v1/", getHttpClient())
                            .create(OpenMeteoForecastApi.class);
                }
            }
        }
        return openMeteoForecast;
    }

    @NonNull
    public static OsrmApi osrm() {
        if (osrm == null) {
            synchronized (Apis.class) {
                if (osrm == null) {
                    osrm = retrofit("https://router.project-osrm.org/", getHttpClient())
                            .create(OsrmApi.class);
                }
            }
        }
        return osrm;
    }

    @NonNull
    public static NominatimApi nominatim() {
        if (nominatim == null) {
            synchronized (Apis.class) {
                if (nominatim == null) {
                    nominatim = retrofit("https://nominatim.openstreetmap.org/", getSlowerHttpClient())
                            .create(NominatimApi.class);
                }
            }
        }
        return nominatim;
    }

    @NonNull
    public static PhotonApi photon() {
        if (photon == null) {
            synchronized (Apis.class) {
                if (photon == null) {
                    photon = retrofit("https://photon.komoot.io/", getHttpClient())
                            .create(PhotonApi.class);
                }
            }
        }
        return photon;
    }

    @NonNull
    public static WikipediaApi wikipediaId() {
        if (wikipediaId == null) {
            synchronized (Apis.class) {
                if (wikipediaId == null) {
                    wikipediaId = retrofit("https://id.wikipedia.org/", getHttpClient())
                            .create(WikipediaApi.class);
                }
            }
        }
        return wikipediaId;
    }
}
