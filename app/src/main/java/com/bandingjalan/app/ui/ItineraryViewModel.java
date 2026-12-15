package com.bandingjalan.app.ui;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.bandingjalan.app.AppExecutors;
import com.bandingjalan.app.data.db.BudgetItemEntity;
import com.bandingjalan.app.data.db.CandidateEntity;
import com.bandingjalan.app.data.db.DecisionEntity;
import com.bandingjalan.app.data.db.HomeOriginEntity;
import com.bandingjalan.app.data.db.PlaceEntity;
import com.bandingjalan.app.data.db.TripGroupEntity;
import com.bandingjalan.app.data.db.WeatherSnapshotEntity;
import com.bandingjalan.app.data.repository.CandidateRepository;
import com.bandingjalan.app.data.repository.DestinationMedia;
import com.bandingjalan.app.data.repository.LatLngPoint;
import com.bandingjalan.app.data.repository.TripGroupRepository;
import com.bandingjalan.app.domain.BudgetStatus;
import com.bandingjalan.app.domain.Scoring;

import java.util.Collections;
import java.util.List;

/** Offline-ready Itinerary ViewModel. */
public final class ItineraryViewModel extends ViewModel {

    public static final class ItinerarySnapshot {
        @NonNull public final TripGroupEntity group;
        @NonNull public final DecisionEntity decision;
        @NonNull public final CandidateEntity candidate;
        @NonNull public final List<PlaceEntity> places;
        @NonNull public final List<BudgetItemEntity> budgetItems;
        @NonNull public final List<WeatherSnapshotEntity> weather;
        public final long totalCost;
        @Nullable public final Long perPersonCost;
        @NonNull public final BudgetStatus budgetStatus;
        @NonNull public final String shareText;

        public ItinerarySnapshot(
                @NonNull TripGroupEntity group,
                @NonNull DecisionEntity decision,
                @NonNull CandidateEntity candidate,
                @NonNull List<PlaceEntity> places,
                @NonNull List<BudgetItemEntity> budgetItems,
                @NonNull List<WeatherSnapshotEntity> weather,
                long totalCost,
                @Nullable Long perPersonCost,
                @NonNull BudgetStatus budgetStatus,
                @NonNull String shareText
        ) {
            this.group = group;
            this.decision = decision;
            this.candidate = candidate;
            this.places = places;
            this.budgetItems = budgetItems;
            this.weather = weather;
            this.totalCost = totalCost;
            this.perPersonCost = perPersonCost;
            this.budgetStatus = budgetStatus;
            this.shareText = shareText;
        }
    }

    private final long groupId;
    private final TripGroupRepository tripGroupRepository;
    private final CandidateRepository candidateRepository;
    private final AppExecutors executors;

    private final MutableLiveData<ItinerarySnapshot> snapshot = new MutableLiveData<>(null);
    private final MutableLiveData<DestinationMedia> media = new MutableLiveData<>(null);
    private final MutableLiveData<List<LatLngPoint>> routePoints = new MutableLiveData<>(Collections.emptyList());

    public ItineraryViewModel(
            long groupId,
            @NonNull TripGroupRepository tripGroupRepository,
            @NonNull CandidateRepository candidateRepository,
            @NonNull AppExecutors executors
    ) {
        this.groupId = groupId;
        this.tripGroupRepository = tripGroupRepository;
        this.candidateRepository = candidateRepository;
        this.executors = executors;
    }

    @NonNull public LiveData<HomeOriginEntity> observeHomeOrigin() { return candidateRepository.observeHomeOrigin(); }
    @NonNull public LiveData<ItinerarySnapshot> getSnapshot() { return snapshot; }
    @NonNull public LiveData<DestinationMedia> getMedia() { return media; }
    @NonNull public LiveData<List<LatLngPoint>> getRoutePoints() { return routePoints; }

    public void load(@Nullable HomeOriginEntity home) {
        executors.diskIo().execute(() -> {
            TripGroupEntity group = tripGroupRepository.groupOnce(groupId);
            if (group == null) {
                snapshot.postValue(null);
                return;
            }
            DecisionEntity decision = null;
            // Read decision via candidateRepository's candidateOnce/placesOnce
            // Need decision directly; let's load from candidates or decisionDao via helper
            List<CandidateEntity> cands = candidateRepository.candidatesOnce(groupId);
            // We'll observe decision from Room LiveData in fragment and pass it in loadWithDecision, or fetch here.
        });
    }

    @NonNull public LiveData<DecisionEntity> observeDecision() { return candidateRepository.observeDecision(groupId); }

    public void loadForDecision(@Nullable DecisionEntity decision, @Nullable HomeOriginEntity home) {
        if (decision == null) {
            snapshot.setValue(null);
            return;
        }
        executors.diskIo().execute(() -> {
            TripGroupEntity group = tripGroupRepository.groupOnce(groupId);
            CandidateEntity cand = candidateRepository.candidateOnce(decision.candidateId);
            if (group == null || cand == null) {
                snapshot.postValue(null);
                return;
            }
            List<PlaceEntity> places = candidateRepository.placesOnce(cand.id);
            List<BudgetItemEntity> budgets = candidateRepository.budgetItemsOnce(cand.id);
            List<WeatherSnapshotEntity> weather = candidateRepository.weatherOnce(cand.id);

            long bSum = 0L;
            for (BudgetItemEntity b : budgets) bSum += b.estCost * (long) b.qty;
            long pSum = 0L;
            for (PlaceEntity p : places) pSum += p.estCost;
            long total = Scoring.candidateTotal(bSum, pSum);
            Long perPerson = Scoring.perPersonCost(total, group.peopleCount);
            BudgetStatus status = Scoring.budgetStatus(total, group.totalBudget);
            String statusText = status.isWithinBudget
                    ? "Sesuai (sisa " + Scoring.formatRupiah(status.diff) + ")"
                    : "Melebihi " + Scoring.formatRupiah(status.diff);

            String share = ShareText.buildShareText(
                    cand, decision.plannedDate, statusText, total, places, budgets, weather
            );

            snapshot.postValue(new ItinerarySnapshot(
                    group, decision, cand, places, budgets, weather, total, perPerson, status, share
            ));

            // Background photo + driving route (non-blocking; offline stays functional)
            executors.networkIo().execute(() -> {
                DestinationMedia m = candidateRepository.fetchDestinationMedia(cand.name, cand.lat, cand.lng);
                media.postValue(m);
            });
            if (home != null && cand.lat != null && cand.lng != null) {
                executors.networkIo().execute(() -> {
                    List<LatLngPoint> geom = candidateRepository.fetchRouteGeometry(home.lat, home.lng, cand.lat, cand.lng);
                    routePoints.postValue(geom);
                });
            }
        });
    }
}
