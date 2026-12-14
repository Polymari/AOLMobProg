package com.bandingjalan.app

import android.app.Application
import android.content.Context
import androidx.room.Room
import coil.Coil
import coil.ImageLoader
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import com.bandingjalan.app.data.api.ApiClients
import com.bandingjalan.app.data.auth.SessionStore
import com.bandingjalan.app.data.auth.SupabaseAuthRepository
import com.bandingjalan.app.data.db.BandingJalanDatabase
import com.bandingjalan.app.data.db.MIGRATION_1_2
import com.bandingjalan.app.data.repository.CandidateRepository
import com.bandingjalan.app.data.repository.HomeRepository
import com.bandingjalan.app.data.repository.TripGroupRepository
import com.bandingjalan.app.data.sync.PostgrestRemoteDataSource
import com.bandingjalan.app.data.sync.RoomSyncRunner
import com.bandingjalan.app.data.sync.SyncClaimer

/**
 * Manual dependency container (no DI framework in v1 — TechSpec §2 keeps the
 * stack at the Android Studio default template + Room + Retrofit).
 * Repositories are the only bridge between UI/ViewModels and Room/DTOs.
 *
 * FA-3 wiring (FullApp spec §5): auth is created first so repositories can
 * scope every query by the signed-in user's id; Room runs at v2 with the
 * additive MIGRATION_1_2 (no destructive fallback).
 */
class AppContainer(context: Context) {
    // FA-1c auth (spec §6): URL/key come from local.properties via BuildConfig;
    // empty values keep the build runnable in the "not configured" state.
    val authRepository = SupabaseAuthRepository(
        baseUrl = BuildConfig.SUPABASE_URL,
        anonKey = BuildConfig.SUPABASE_ANON_KEY,
        demoEmail = BuildConfig.DEMO_EMAIL,
        demoPassword = BuildConfig.DEMO_PASSWORD,
        store = SessionStore(context),
    )

    val database: BandingJalanDatabase = Room.databaseBuilder(
        context.applicationContext,
        BandingJalanDatabase::class.java,
        "bandingjalan.db",
    ).addMigrations(MIGRATION_1_2).build()

    private val currentUserId: () -> String = {
        authRepository.session.value?.userId.orEmpty()
    }

    val homeRepository = HomeRepository(
        homeOriginDao = database.homeOriginDao(),
        vehicleProfileDao = database.vehicleProfileDao(),
        geocodingApi = ApiClients.openMeteo,
        currentUserId = currentUserId,
        photonApi = ApiClients.photon,
    )

    val tripGroupRepository = TripGroupRepository(
        tripGroupDao = database.tripGroupDao(),
        currentUserId = currentUserId,
    )

    val candidateRepository = CandidateRepository(
        candidateDao = database.candidateDao(),
        placeDao = database.placeDao(),
        budgetItemDao = database.budgetItemDao(),
        weatherSnapshotDao = database.weatherSnapshotDao(),
        decisionDao = database.decisionDao(),
        homeOriginDao = database.homeOriginDao(),
        vehicleProfileDao = database.vehicleProfileDao(),
        geocodingApi = ApiClients.openMeteo,
        forecastApi = ApiClients.openMeteoForecast,
        osrmApi = ApiClients.osrm,
        nominatimApi = ApiClients.nominatim,
        currentUserId = currentUserId,
        photonApi = ApiClients.photon,
        wikipediaApi = ApiClients.wikipediaId,
    )

    /** FA-3 claim rule (§5.2): first sign-in adopts legacy (user_id='') rows. */
    val syncClaimer = SyncClaimer(database)

    /**
     * FA-3 live sync (§5.3): built only when Supabase config exists
     * (publishable/anon key from local.properties via BuildConfig).
     * Null keeps the honest "belum aktif" stubs in Dashboard/Profile.
     */
    val syncRunner: RoomSyncRunner? =
        if (BuildConfig.SUPABASE_URL.isNotBlank() && BuildConfig.SUPABASE_ANON_KEY.isNotBlank()) {
            RoomSyncRunner(
                context = context.applicationContext,
                database = database,
                remote = PostgrestRemoteDataSource(
                    baseUrl = BuildConfig.SUPABASE_URL,
                    apiKey = BuildConfig.SUPABASE_ANON_KEY,
                    accessToken = { authRepository.session.value?.accessToken.orEmpty() },
                ),
            )
        } else {
            null
        }
}

class BandingJalanApplication : Application() {
    val container: AppContainer by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()
        // Wikimedia Commons requires a descriptive User-Agent (otherwise HTTP 403).
        val coilClient = OkHttpClient.Builder()
            .addInterceptor(
                Interceptor { chain ->
                    chain.proceed(
                        chain.request().newBuilder()
                            .header("User-Agent", "BandingJalan/1.0 (Android student project)")
                            .build(),
                    )
                },
            )
            .build()
        Coil.setImageLoader(
            ImageLoader.Builder(this)
                .okHttpClient(coilClient)
                .crossfade(true)
                .build(),
        )
    }
}
