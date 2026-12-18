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
import com.bandingjalan.app.data.db.TripGroupEntity;
import com.bandingjalan.app.data.db.VehicleProfileEntity;
import com.bandingjalan.app.data.repository.CandidateRepository;
import com.bandingjalan.app.data.repository.DestinationMedia;
import com.bandingjalan.app.data.repository.HomeRepository;
import com.bandingjalan.app.data.repository.LiveWeatherBundle;
import com.bandingjalan.app.data.repository.TripGroupRepository;
import com.bandingjalan.app.domain.Scoring;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Dashboard & History data coordinator. */
public final class DashboardViewModel extends ViewModel {

    public static final class TripSummary {
        @NonNull public final TripGroupEntity group;
        public final int candidateCount;
        @Nullable public final DecisionEntity decision;
        @Nullable public final String winnerName;
        @Nullable public final Double winnerDistanceM;
        @Nullable public final Double winnerDurationS;
        @Nullable public final String winnerPhotoUrl;
        public final long winnerTotal;

        public TripSummary(
                @NonNull TripGroupEntity group,
                int candidateCount,
                @Nullable DecisionEntity decision,
                @Nullable String winnerName,
                @Nullable Double winnerDistanceM,
                @Nullable Double winnerDurationS,
                @Nullable String winnerPhotoUrl,
                long winnerTotal
        ) {
            this.group = group;
            this.candidateCount = candidateCount;
            this.decision = decision;
            this.winnerName = winnerName;
            this.winnerDistanceM = winnerDistanceM;
            this.winnerDurationS = winnerDurationS;
            this.winnerPhotoUrl = winnerPhotoUrl;
            this.winnerTotal = winnerTotal;
        }
    }

    private final HomeRepository homeRepository;
    private final TripGroupRepository tripGroupRepository;
    private final CandidateRepository candidateRepository;
    private final AppExecutors executors;

    private final MutableLiveData<List<TripSummary>> tripSummaries = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<LiveWeatherBundle> homeWeather = new MutableLiveData<>(null);
    private final MutableLiveData<String> message = new MutableLiveData<>(null);
    private final ConcurrentHashMap<Long, String> photoByCandidateId = new ConcurrentHashMap<>();

    public DashboardViewModel(
            @NonNull HomeRepository homeRepository,
            @NonNull TripGroupRepository tripGroupRepository,
            @NonNull CandidateRepository candidateRepository,
            @NonNull AppExecutors executors
    ) {
        this.homeRepository = homeRepository;
        this.tripGroupRepository = tripGroupRepository;
        this.candidateRepository = candidateRepository;
        this.executors = executors;
    }

    @NonNull public LiveData<HomeOriginEntity> observeHomeOrigin() { return homeRepository.observeOrigin(); }
    @NonNull public LiveData<VehicleProfileEntity> observeVehicle() { return homeRepository.observeVehicle(); }
    @NonNull public LiveData<List<TripGroupEntity>> observeGroups() { return tripGroupRepository.observeGroups(); }
    @NonNull public LiveData<List<DecisionEntity>> observeAllDecisions() { return candidateRepository.observeAllDecisions(); }
    @NonNull public LiveData<List<TripSummary>> getTripSummaries() { return tripSummaries; }
    @NonNull public LiveData<LiveWeatherBundle> getHomeWeather() { return homeWeather; }
    @NonNull public LiveData<String> getMessage() { return message; }

    public void clearMessage() {
        message.setValue(null);
    }

    public void rebuildSummaries(@Nullable List<TripGroupEntity> groups, @Nullable List<DecisionEntity> decisions) {
        if (groups == null) {
            tripSummaries.setValue(new ArrayList<>());
            return;
        }
        Map<Long, DecisionEntity> decisionByGroup = new HashMap<>();
        if (decisions != null) {
            for (DecisionEntity d : decisions) {
                decisionByGroup.putIfAbsent(d.groupId, d);
            }
        }
        List<TripGroupEntity> copy = new ArrayList<>(groups);
        executors.diskIo().execute(() -> {
            List<TripSummary> out = new ArrayList<>(copy.size());
            List<CandidateEntity> winnersNeedingPhotos = new ArrayList<>();
            for (TripGroupEntity g : copy) {
                List<CandidateEntity> cands = candidateRepository.candidatesOnce(g.id);
                DecisionEntity dec = decisionByGroup.get(g.id);
                String winnerName = null;
                Double winnerDist = null;
                Double winnerDur = null;
                String photoUrl = null;
                long winnerTotal = 0L;
                if (dec != null) {
                    CandidateEntity w = candidateRepository.candidateOnce(dec.candidateId);
                    if (w != null) {
                        winnerName = w.name;
                        winnerDist = w.distanceM;
                        winnerDur = w.durationS;
                        photoUrl = photoByCandidateId.get(w.id);
                        if (photoUrl == null) {
                            winnersNeedingPhotos.add(w);
                        }
                        long bSum = candidateRepository.budgetSumOnce(w.id);
                        long pSum = candidateRepository.placeSumOnce(w.id);
                        winnerTotal = Scoring.candidateTotal(bSum, pSum);
                    }
                }
                out.add(new TripSummary(g, cands.size(), dec, winnerName, winnerDist, winnerDur, photoUrl, winnerTotal));
            }
            tripSummaries.postValue(out);

            if (!winnersNeedingPhotos.isEmpty()) {
                executors.networkIo().execute(() -> {
                    boolean fetchedAny = false;
                    for (CandidateEntity w : winnersNeedingPhotos) {
                        DestinationMedia media = candidateRepository.fetchDestinationMedia(w.name, w.lat, w.lng);
                        if (media.photoUrl != null && !media.photoUrl.trim().isEmpty()) {
                            photoByCandidateId.put(w.id, media.photoUrl);
                            fetchedAny = true;
                        } else {
                            photoByCandidateId.put(w.id, "");
                        }
                    }
                    if (fetchedAny) {
                        rebuildSummaries(copy, decisions);
                    }
                });
            }
        });
    }

    public void loadHomeWeather(@Nullable HomeOriginEntity origin, boolean forceRefresh) {
        if (origin == null) {
            homeWeather.setValue(null);
            return;
        }
        executors.networkIo().execute(() -> {
            LiveWeatherBundle bundle = candidateRepository.fetchLiveWeather(origin.lat, origin.lng, null, forceRefresh);
            homeWeather.postValue(bundle);
        });
    }

    public void deleteTrip(long groupId) {
        executors.diskIo().execute(() -> {
            try {
                tripGroupRepository.delete(groupId);
                message.postValue("Trip dihapus.");
            } catch (Exception e) {
                message.postValue(UiErrorMapper.toUserMessage(e));
            }
        });
    }
}
