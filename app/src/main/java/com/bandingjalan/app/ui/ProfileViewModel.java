package com.bandingjalan.app.ui;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.bandingjalan.app.AppExecutors;
import com.bandingjalan.app.data.db.HomeOriginEntity;
import com.bandingjalan.app.data.db.VehicleProfileEntity;
import com.bandingjalan.app.data.repository.CandidateRepository;
import com.bandingjalan.app.data.repository.HomeRepository;
import com.bandingjalan.app.data.repository.PlaceSearchItem;
import com.bandingjalan.app.data.sync.RoomSyncRunner;
import com.bandingjalan.app.data.sync.SyncRunResult;

import java.util.Collections;
import java.util.List;

/** Profile tab ViewModel: home origin (search/GPS/map), vehicle profile, and manual cloud sync. */
public final class ProfileViewModel extends ViewModel {
    private final HomeRepository homeRepository;
    private final CandidateRepository candidateRepository;
    @Nullable private final RoomSyncRunner syncRunner;
    private final AppExecutors executors;

    private final MutableLiveData<List<PlaceSearchItem>> originResults = new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<Boolean> busy = new MutableLiveData<>(false);
    private final MutableLiveData<Boolean> syncing = new MutableLiveData<>(false);
    private final MutableLiveData<String> message = new MutableLiveData<>(null);

    public ProfileViewModel(
            @NonNull HomeRepository homeRepository,
            @NonNull CandidateRepository candidateRepository,
            @Nullable RoomSyncRunner syncRunner,
            @NonNull AppExecutors executors
    ) {
        this.homeRepository = homeRepository;
        this.candidateRepository = candidateRepository;
        this.syncRunner = syncRunner;
        this.executors = executors;
    }

    @NonNull public LiveData<HomeOriginEntity> observeOrigin() { return homeRepository.observeOrigin(); }
    @NonNull public LiveData<VehicleProfileEntity> observeVehicle() { return homeRepository.observeVehicle(); }
    @NonNull public LiveData<List<PlaceSearchItem>> getOriginResults() { return originResults; }
    @NonNull public LiveData<Boolean> isBusy() { return busy; }
    @NonNull public LiveData<Boolean> isSyncing() { return syncing; }
    @NonNull public LiveData<String> getMessage() { return message; }

    public void clearMessage() {
        message.setValue(null);
    }

    public void searchOrigin(@NonNull String query) {
        String trimmed = query.trim();
        if (trimmed.isEmpty()) {
            originResults.setValue(Collections.emptyList());
            return;
        }
        busy.setValue(true);
        executors.networkIo().execute(() -> {
            try {
                List<PlaceSearchItem> list = homeRepository.searchUniversal(trimmed);
                originResults.postValue(list);
                if (list.isEmpty()) {
                    message.postValue("Lokasi asal tidak ditemukan.");
                }
            } catch (Exception e) {
                message.postValue(UiErrorMapper.toUserMessage(e));
            } finally {
                busy.postValue(false);
            }
        });
    }

    public void saveOrigin(@NonNull PlaceSearchItem item) {
        busy.setValue(true);
        executors.diskIo().execute(() -> {
            try {
                homeRepository.saveOrigin(item);
                originResults.postValue(Collections.emptyList());
                message.postValue("Kota asal disimpan: " + item.name);
                executors.networkIo().execute(candidateRepository::recalculateDistancesForUser);
            } catch (Exception e) {
                message.postValue(UiErrorMapper.toUserMessage(e));
            } finally {
                busy.postValue(false);
            }
        });
    }

    public void saveOriginFromCoords(double lat, double lng) {
        busy.setValue(true);
        executors.networkIo().execute(() -> {
            try {
                PlaceSearchItem item = homeRepository.reverseGeocode(lat, lng);
                homeRepository.saveOrigin(item);
                originResults.postValue(Collections.emptyList());
                message.postValue("Kota asal diperbarui: " + item.name);
                executors.networkIo().execute(candidateRepository::recalculateDistancesForUser);
            } catch (Exception e) {
                message.postValue(UiErrorMapper.toUserMessage(e));
            } finally {
                busy.postValue(false);
            }
        });
    }

    public void saveVehicle(@NonNull String kmplText, @NonNull String priceText) {
        double kmpl;
        long price;
        try {
            kmpl = Double.parseDouble(kmplText.trim().replace(',', '.'));
        } catch (Exception e) {
            message.setValue("Konsumsi km/L tidak valid.");
            return;
        }
        try {
            String digits = priceText.trim().replace(".", "").replace(",", "");
            price = Long.parseLong(digits);
        } catch (Exception e) {
            message.setValue("Harga bensin per liter tidak valid.");
            return;
        }
        busy.setValue(true);
        executors.diskIo().execute(() -> {
            try {
                homeRepository.saveVehicle(kmpl, price);
                message.postValue("Profil kendaraan disimpan.");
            } catch (Exception e) {
                message.postValue(UiErrorMapper.toUserMessage(e));
            } finally {
                busy.postValue(false);
            }
        });
    }

    public void syncNow(@NonNull String userId) {
        if (syncRunner == null) {
            message.setValue("Sinkronisasi cloud belum dikonfigurasi.");
            return;
        }
        syncing.setValue(true);
        executors.networkIo().execute(() -> {
            try {
                SyncRunResult res = syncRunner.syncNow(userId);
                if (res.ok) {
                    message.postValue("Sinkronisasi selesai (↑" + res.pushed + " ↓" + res.applied + ").");
                } else {
                    message.postValue(res.message);
                }
            } catch (Exception e) {
                message.postValue(UiErrorMapper.toUserMessage(e));
            } finally {
                syncing.postValue(false);
            }
        });
    }
}
