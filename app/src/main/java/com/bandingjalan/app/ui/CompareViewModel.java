package com.bandingjalan.app.ui;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.bandingjalan.app.AppExecutors;
import com.bandingjalan.app.data.db.CandidateEntity;
import com.bandingjalan.app.data.db.DecisionEntity;
import com.bandingjalan.app.data.db.HomeOriginEntity;
import com.bandingjalan.app.data.db.PlaceEntity;
import com.bandingjalan.app.data.db.TripGroupEntity;
import com.bandingjalan.app.data.db.WeatherSnapshotEntity;
import com.bandingjalan.app.data.repository.CandidateRepository;
import com.bandingjalan.app.data.repository.LatLngPoint;
import com.bandingjalan.app.data.repository.TripGroupRepository;
import com.bandingjalan.app.domain.BudgetStatus;
import com.bandingjalan.app.domain.Scoring;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/** Compare scoreboard & map comparison ViewModel. */
public final class CompareViewModel extends ViewModel {

    public static final class CandidateScoreRow {
        @NonNull public final CandidateEntity candidate;
        public final long totalCost;
        @Nullable public final Long perPersonCost;
        @NonNull public final BudgetStatus budgetStatus;
        @Nullable public final Integer activityFitPct;
        public final int placeCount;
        @NonNull public final String weatherSummary;
        public final boolean isWinner;

        public CandidateScoreRow(
                @NonNull CandidateEntity candidate,
                long totalCost,
                @Nullable Long perPersonCost,
                @NonNull BudgetStatus budgetStatus,
                @Nullable Integer activityFitPct,
                int placeCount,
                @NonNull String weatherSummary,
                boolean isWinner
        ) {
            this.candidate = candidate;
            this.totalCost = totalCost;
            this.perPersonCost = perPersonCost;
            this.budgetStatus = budgetStatus;
            this.activityFitPct = activityFitPct;
            this.placeCount = placeCount;
            this.weatherSummary = weatherSummary;
            this.isWinner = isWinner;
        }
    }

    private final long groupId;
    private final TripGroupRepository tripGroupRepository;
    private final CandidateRepository candidateRepository;
    private final AppExecutors executors;

    private final MutableLiveData<List<CandidateScoreRow>> scoreRows = new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<List<LatLngPoint>> selectedRoute = new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<String> message = new MutableLiveData<>(null);
    private final AtomicInteger scoreGen = new AtomicInteger(0);
    private final Set<String> backfilledDistanceKeys = ConcurrentHashMap.newKeySet();

    public CompareViewModel(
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

    @NonNull public LiveData<TripGroupEntity> observeGroup() { return tripGroupRepository.observeGroup(groupId); }
    @NonNull public LiveData<List<CandidateEntity>> observeCandidates() { return candidateRepository.observeCandidates(groupId); }
    @NonNull public LiveData<DecisionEntity> observeDecision() { return candidateRepository.observeDecision(groupId); }
    @NonNull public LiveData<HomeOriginEntity> observeHomeOrigin() { return candidateRepository.observeHomeOrigin(); }
    @NonNull public LiveData<List<CandidateScoreRow>> getScoreRows() { return scoreRows; }
    @NonNull public LiveData<List<LatLngPoint>> getSelectedRoute() { return selectedRoute; }
    @NonNull public LiveData<String> getMessage() { return message; }

    public void clearMessage() {
        message.setValue(null);
    }

    public void rebuildScores(
            @Nullable TripGroupEntity group,
            @Nullable List<CandidateEntity> candidates,
            @Nullable DecisionEntity decision
    ) {
        if (group == null || candidates == null) {
            scoreRows.setValue(Collections.emptyList());
            return;
        }
        final int gen = scoreGen.incrementAndGet();
        List<CandidateEntity> copy = new ArrayList<>(candidates);
        long winnerId = decision != null ? decision.candidateId : -1L;
        Set<String> groupTags = Scoring.parseTags(group.activityTags);

        executors.diskIo().execute(() -> {
            if (gen != scoreGen.get()) return;
            List<CandidateScoreRow> rows = new ArrayList<>(copy.size());
            for (CandidateEntity c : copy) {
                if (gen != scoreGen.get()) return;
                long budgetSum = candidateRepository.budgetSumOnce(c.id);
                long placeSum = candidateRepository.placeSumOnce(c.id);
                long total = Scoring.candidateTotal(budgetSum, placeSum);
                Long perPerson = Scoring.perPersonCost(total, group.peopleCount);
                BudgetStatus status = Scoring.budgetStatus(total, group.totalBudget);

                List<PlaceEntity> places = candidateRepository.placesOnce(c.id);
                List<String> placeCats = new ArrayList<>(places.size());
                for (PlaceEntity p : places) placeCats.add(p.category);
                Integer fit = Scoring.activityFitPct(groupTags, Scoring.parseTags(c.activityTags), placeCats);

                List<WeatherSnapshotEntity> weather = candidateRepository.weatherOnce(c.id);
                String weatherStr = UiUtils.formatWeatherRangeId(weather);

                rows.add(new CandidateScoreRow(
                        c, total, perPerson, status, fit, places.size(), weatherStr, c.id == winnerId
                ));
            }
            if (gen == scoreGen.get()) {
                scoreRows.postValue(rows);
            }
        });
    }

    public void backfillMissingDistances(@Nullable HomeOriginEntity home, @Nullable List<CandidateEntity> candidates) {
        if (home == null || candidates == null) return;
        for (CandidateEntity c : candidates) {
            if (c.lat != null && c.lng != null && (c.distanceM == null || c.durationS == null)) {
                String key = c.id + "|" + home.lat + "," + home.lng;
                if (backfilledDistanceKeys.add(key)) {
                    final long cid = c.id;
                    executors.networkIo().execute(() -> candidateRepository.refreshDistanceOnly(cid));
                }
            }
        }
    }

    public void loadRouteFor(@Nullable HomeOriginEntity home, @Nullable CandidateEntity candidate) {
        if (home == null || candidate == null || candidate.lat == null || candidate.lng == null) {
            selectedRoute.setValue(Collections.emptyList());
            return;
        }
        executors.networkIo().execute(() -> {
            List<LatLngPoint> geom = candidateRepository.fetchRouteGeometry(home.lat, home.lng, candidate.lat, candidate.lng);
            selectedRoute.postValue(geom);
        });
    }

    public void saveDecision(long candidateId, @NonNull String plannedDate, @NonNull Runnable onSaved) {
        executors.diskIo().execute(() -> {
            try {
                candidateRepository.decide(groupId, candidateId, plannedDate);
                executors.mainThread().execute(onSaved);
            } catch (Exception e) {
                message.postValue(UiErrorMapper.toUserMessage(e));
            }
        });
    }
}
