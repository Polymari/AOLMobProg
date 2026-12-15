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
import java.util.Set;
import java.util.function.Consumer;

/** Trip Setup ViewModel: create/edit trip group + add candidates via Search/Preset/Manual/Map. */
public final class SetupViewModel extends ViewModel {
    private final TripGroupRepository tripGroupRepository;
    private final CandidateRepository candidateRepository;
    private final HomeRepository homeRepository;
    private final AppExecutors executors;

    private final MutableLiveData<List<PlaceSearchItem>> searchResults = new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<Boolean> busy = new MutableLiveData<>(false);
    private final MutableLiveData<String> message = new MutableLiveData<>(null);

    public SetupViewModel(
            @NonNull TripGroupRepository tripGroupRepository,
            @NonNull CandidateRepository candidateRepository,
            @NonNull HomeRepository homeRepository,
            @NonNull AppExecutors executors
    ) {
        this.tripGroupRepository = tripGroupRepository;
        this.candidateRepository = candidateRepository;
        this.homeRepository = homeRepository;
        this.executors = executors;
    }

    @NonNull public LiveData<TripGroupEntity> observeGroup(long groupId) { return tripGroupRepository.observeGroup(groupId); }
    @NonNull public LiveData<List<CandidateEntity>> observeCandidates(long groupId) { return candidateRepository.observeCandidates(groupId); }
    @NonNull public LiveData<HomeOriginEntity> observeHomeOrigin() { return homeRepository.observeOrigin(); }
    @NonNull public LiveData<List<PlaceSearchItem>> getSearchResults() { return searchResults; }
    @NonNull public LiveData<Boolean> isBusy() { return busy; }
    @NonNull public LiveData<String> getMessage() { return message; }

    public void clearMessage() {
        message.setValue(null);
    }

    public void saveGroup(
            @Nullable Long existingGroupId,
            @NonNull String name,
            @NonNull String peopleText,
            @NonNull String budgetText,
            @NonNull Set<String> tags,
            @NonNull Consumer<Long> onSaved
    ) {
        int people;
        long budget;
        try {
            people = Integer.parseInt(peopleText.trim());
        } catch (Exception e) {
            message.setValue("Jumlah orang harus angka bulat.");
            return;
        }
        try {
            String digits = budgetText.trim().replace(".", "").replace(",", "");
            budget = Long.parseLong(digits);
        } catch (Exception e) {
            message.setValue("Total budget harus berupa angka Rupiah.");
            return;
        }
        busy.setValue(true);
        executors.diskIo().execute(() -> {
            try {
                long savedId;
                if (existingGroupId == null || existingGroupId <= 0L) {
                    savedId = tripGroupRepository.create(name, people, budget, tags);
                    message.postValue("Trip dibuat! Tambahkan minimal 2 destinasi untuk dibandingkan.");
                } else {
                    tripGroupRepository.update(existingGroupId, name, people, budget, tags);
                    savedId = existingGroupId;
                    message.postValue("Perubahan trip disimpan.");
                }
                executors.mainThread().execute(() -> onSaved.accept(savedId));
            } catch (Exception e) {
                message.postValue(UiErrorMapper.toUserMessage(e));
            } finally {
                busy.postValue(false);
            }
        });
    }

    public void searchPlaces(@NonNull String query) {
        String trimmed = query.trim();
        if (trimmed.isEmpty()) {
            searchResults.setValue(Collections.emptyList());
            return;
        }
        busy.setValue(true);
        executors.networkIo().execute(() -> {
            try {
                List<PlaceSearchItem> list = candidateRepository.searchUniversalPlaces(trimmed, null, null);
                searchResults.postValue(list);
                if (list.isEmpty()) {
                    message.postValue("Destinasi tidak ditemukan — coba kata lain atau pilih di Peta.");
                }
            } catch (Exception e) {
                message.postValue(UiErrorMapper.toUserMessage(e));
            } finally {
                busy.postValue(false);
            }
        });
    }

    public void addFromSearchItem(long groupId, @NonNull PlaceSearchItem item) {
        busy.setValue(true);
        executors.networkIo().execute(() -> {
            try {
                boolean dup = isDuplicate(groupId, item.name);
                candidateRepository.addFromPlaceSearch(groupId, item);
                searchResults.postValue(Collections.emptyList());
                message.postValue(dup
                        ? item.name + " ditambahkan (nama serupa sudah ada di trip)."
                        : item.name + " ditambahkan & jarak/cuaca diperbarui.");
            } catch (Exception e) {
                message.postValue(UiErrorMapper.toUserMessage(e));
            } finally {
                busy.postValue(false);
            }
        });
    }

    public void addFromMapPin(long groupId, double lat, double lng) {
        busy.setValue(true);
        executors.networkIo().execute(() -> {
            try {
                PlaceSearchItem item = candidateRepository.reverseGeocode(lat, lng);
                boolean dup = isDuplicate(groupId, item.name);
                candidateRepository.addFromPlaceSearch(groupId, item);
                message.postValue(dup
                        ? item.name + " ditambahkan dari peta (nama serupa sudah ada)."
                        : item.name + " ditambahkan dari peta.");
            } catch (Exception e) {
                message.postValue(UiErrorMapper.toUserMessage(e));
            } finally {
                busy.postValue(false);
            }
        });
    }

    public void addFromPreset(long groupId, @NonNull PresetDestination preset) {
        busy.setValue(true);
        executors.networkIo().execute(() -> {
            try {
                boolean dup = isDuplicate(groupId, preset.name);
                candidateRepository.addFromPreset(groupId, preset);
                message.postValue(dup
                        ? preset.name + " ditambahkan (nama serupa sudah ada)."
                        : preset.name + " ditambahkan.");
            } catch (Exception e) {
                message.postValue(UiErrorMapper.toUserMessage(e));
            } finally {
                busy.postValue(false);
            }
        });
    }

    public void addManual(long groupId, @NonNull String name) {
        busy.setValue(true);
        executors.diskIo().execute(() -> {
            try {
                boolean dup = isDuplicate(groupId, name);
                candidateRepository.addManual(groupId, name);
                message.postValue(dup
                        ? name.trim() + " ditambahkan manual (nama serupa sudah ada)."
                        : name.trim() + " ditambahkan (mode manual).");
            } catch (Exception e) {
                message.postValue(UiErrorMapper.toUserMessage(e));
            } finally {
                busy.postValue(false);
            }
        });
    }

    private boolean isDuplicate(long groupId, @NonNull String name) {
        List<CandidateEntity> existing = candidateRepository.candidatesOnce(groupId);
        List<String> names = new ArrayList<>(existing.size());
        for (CandidateEntity c : existing) names.add(c.name);
        return Scoring.hasDuplicateName(names, name);
    }
}
