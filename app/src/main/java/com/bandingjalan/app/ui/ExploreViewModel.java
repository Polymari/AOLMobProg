package com.bandingjalan.app.ui;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.bandingjalan.app.AppExecutors;
import com.bandingjalan.app.data.PresetDestination;
import com.bandingjalan.app.data.db.CandidateEntity;
import com.bandingjalan.app.data.db.HomeOriginEntity;
import com.bandingjalan.app.data.db.TripGroupEntity;
import com.bandingjalan.app.data.repository.CandidateRepository;
import com.bandingjalan.app.data.repository.HomeRepository;
import com.bandingjalan.app.data.repository.PlaceSearchItem;
import com.bandingjalan.app.data.repository.TripGroupRepository;
import com.bandingjalan.app.domain.Scoring;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Explore tab ViewModel: universal Photon search, map picker, category filter, and add-to-trip. */
public final class ExploreViewModel extends ViewModel {

    public interface OnAddedCallback {
        void onAdded(long groupId, long candidateId, @NonNull String message);
    }

    private final CandidateRepository candidateRepository;
    private final TripGroupRepository tripGroupRepository;
    private final HomeRepository homeRepository;
    private final AppExecutors executors;

    private final MutableLiveData<List<PlaceSearchItem>> searchResults = new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<Boolean> searching = new MutableLiveData<>(false);
    private final MutableLiveData<Boolean> adding = new MutableLiveData<>(false);
    private final MutableLiveData<String> feedback = new MutableLiveData<>(null);

    public ExploreViewModel(
            @NonNull CandidateRepository candidateRepository,
            @NonNull TripGroupRepository tripGroupRepository,
            @NonNull HomeRepository homeRepository,
            @NonNull AppExecutors executors
    ) {
        this.candidateRepository = candidateRepository;
        this.tripGroupRepository = tripGroupRepository;
        this.homeRepository = homeRepository;
        this.executors = executors;
    }

    @NonNull public LiveData<List<TripGroupEntity>> observeGroups() { return tripGroupRepository.observeGroups(); }
    @NonNull public LiveData<HomeOriginEntity> observeHomeOrigin() { return homeRepository.observeOrigin(); }
    @NonNull public LiveData<List<PlaceSearchItem>> getSearchResults() { return searchResults; }
    @NonNull public LiveData<Boolean> isSearching() { return searching; }
    @NonNull public LiveData<Boolean> isAdding() { return adding; }
    @NonNull public LiveData<String> getFeedback() { return feedback; }

    public void clearFeedback() {
        feedback.setValue(null);
    }

    public void search(@NonNull String query) {
        String trimmed = query.trim();
        if (trimmed.isEmpty()) {
            searchResults.setValue(Collections.emptyList());
            return;
        }
        searching.setValue(true);
        executors.networkIo().execute(() -> {
            try {
                List<PlaceSearchItem> results = candidateRepository.searchUniversalPlaces(trimmed, null, null);
                searchResults.postValue(results);
                if (results.isEmpty()) {
                    feedback.postValue("Tidak ditemukan hasil untuk \"" + trimmed + "\".");
                }
            } catch (Exception e) {
                feedback.postValue(UiErrorMapper.toUserMessage(e));
            } finally {
                searching.postValue(false);
            }
        });
    }

    public void reverseGeocodeAndSelect(double lat, double lng, @NonNull java.util.function.Consumer<PlaceSearchItem> onResolved) {
        searching.setValue(true);
        executors.networkIo().execute(() -> {
            PlaceSearchItem item = candidateRepository.reverseGeocode(lat, lng);
            searching.postValue(false);
            executors.mainThread().execute(() -> onResolved.accept(item));
        });
    }

    public void addSearchItemToGroup(long groupId, @NonNull PlaceSearchItem item, @Nullable OnAddedCallback callback) {
        adding.setValue(true);
        executors.networkIo().execute(() -> {
            try {
                List<CandidateEntity> existing = candidateRepository.candidatesOnce(groupId);
                List<String> names = new ArrayList<>();
                for (CandidateEntity c : existing) names.add(c.name);
                boolean dup = Scoring.hasDuplicateName(names, item.name);

                long id = candidateRepository.addFromPlaceSearch(groupId, item);
                String msg = dup
                        ? item.name + " ditambahkan (catatan: nama serupa sudah ada di trip)."
                        : item.name + " ditambahkan ke trip & jarak/cuaca diperbarui.";
                feedback.postValue(msg);
                if (callback != null) {
                    executors.mainThread().execute(() -> callback.onAdded(groupId, id, msg));
                }
            } catch (Exception e) {
                feedback.postValue(UiErrorMapper.toUserMessage(e));
            } finally {
                adding.postValue(false);
            }
        });
    }

    public void addPresetToGroup(long groupId, @NonNull PresetDestination preset, @Nullable OnAddedCallback callback) {
        adding.setValue(true);
        executors.networkIo().execute(() -> {
            try {
                List<CandidateEntity> existing = candidateRepository.candidatesOnce(groupId);
                List<String> names = new ArrayList<>();
                for (CandidateEntity c : existing) names.add(c.name);
                boolean dup = Scoring.hasDuplicateName(names, preset.name);

                long id = candidateRepository.addFromPreset(groupId, preset);
                String msg = dup
                        ? preset.name + " ditambahkan (catatan: nama serupa sudah ada di trip)."
                        : preset.name + " ditambahkan ke trip.";
                feedback.postValue(msg);
                if (callback != null) {
                    executors.mainThread().execute(() -> callback.onAdded(groupId, id, msg));
                }
            } catch (Exception e) {
                feedback.postValue(UiErrorMapper.toUserMessage(e));
            } finally {
                adding.postValue(false);
            }
        });
    }
}
