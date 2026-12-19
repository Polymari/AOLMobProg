package com.bandingjalan.app;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.bandingjalan.app.data.api.Apis;
import com.bandingjalan.app.data.auth.AuthRepository;
import com.bandingjalan.app.data.auth.AuthSession;
import com.bandingjalan.app.data.auth.SessionStore;
import com.bandingjalan.app.data.auth.SupabaseAuthRepository;
import com.bandingjalan.app.data.db.BandingJalanDatabase;
import com.bandingjalan.app.data.repository.CandidateRepository;
import com.bandingjalan.app.data.repository.HomeRepository;
import com.bandingjalan.app.data.repository.TripGroupRepository;
import com.bandingjalan.app.data.sync.CollaborationRepository;
import com.bandingjalan.app.data.sync.PostgrestRemoteDataSource;
import com.bandingjalan.app.data.sync.RoomSyncRunner;
import com.bandingjalan.app.data.sync.SyncClaimer;

/** Simple manual dependency container. */
public final class AppContainer {
    public final AppExecutors executors;
    public final BandingJalanDatabase database;
    public final AuthRepository authRepository;
    public final SyncClaimer syncClaimer;
    @Nullable public final RoomSyncRunner syncRunner;
    @Nullable public final CollaborationRepository collaborationRepository;
    public final HomeRepository homeRepository;
    public final TripGroupRepository tripGroupRepository;
    public final CandidateRepository candidateRepository;

    public AppContainer(@NonNull Context context) {
        Context appContext = context.getApplicationContext();
        this.executors = new AppExecutors();
        this.database = BandingJalanDatabase.create(appContext);
        this.authRepository = new SupabaseAuthRepository(
                BuildConfig.SUPABASE_URL,
                BuildConfig.SUPABASE_ANON_KEY,
                BuildConfig.DEMO_EMAIL,
                BuildConfig.DEMO_PASSWORD,
                new SessionStore(appContext)
        );
        this.syncClaimer = new SyncClaimer(database);

        if (authRepository.isConfigured()) {
            PostgrestRemoteDataSource.TokenSupplier tokenSupplier = () -> {
                AuthSession s = authRepository.getCurrentSession();
                return s != null ? s.accessToken : "";
            };
            PostgrestRemoteDataSource remote = new PostgrestRemoteDataSource(
                    BuildConfig.SUPABASE_URL,
                    BuildConfig.SUPABASE_ANON_KEY,
                    tokenSupplier
            );
            this.syncRunner = new RoomSyncRunner(appContext, database, remote);
            this.collaborationRepository = new CollaborationRepository(
                    BuildConfig.SUPABASE_URL,
                    BuildConfig.SUPABASE_ANON_KEY,
                    tokenSupplier
            );
        } else {
            this.syncRunner = null;
            this.collaborationRepository = null;
        }

        HomeRepository.UserIdSupplier userIdSupplier = () -> {
            AuthSession s = authRepository.getCurrentSession();
            return s != null ? s.userId : "";
        };

        this.homeRepository = new HomeRepository(
                database.homeOriginDao(),
                database.vehicleProfileDao(),
                Apis.openMeteo(),
                Apis.photon(),
                userIdSupplier
        );
        this.tripGroupRepository = new TripGroupRepository(
                database.tripGroupDao(),
                userIdSupplier
        );
        this.candidateRepository = new CandidateRepository(
                database.candidateDao(),
                database.placeDao(),
                database.budgetItemDao(),
                database.weatherSnapshotDao(),
                database.decisionDao(),
                database.homeOriginDao(),
                database.vehicleProfileDao(),
                Apis.openMeteo(),
                Apis.openMeteoForecast(),
                Apis.osrm(),
                Apis.photon(),
                Apis.wikipediaId(),
                userIdSupplier
        );
    }

    @NonNull
    public String currentUserId() {
        AuthSession s = authRepository.getCurrentSession();
        return s != null ? s.userId : "";
    }

    public boolean isDemoConfigured() {
        return !BuildConfig.DEMO_EMAIL.trim().isEmpty() && !BuildConfig.DEMO_PASSWORD.trim().isEmpty();
    }

    public boolean isGoogleConfigured() {
        return !BuildConfig.GOOGLE_WEB_CLIENT_ID.trim().isEmpty();
    }
}
