package com.bandingjalan.app.ui;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.bandingjalan.app.AppExecutors;
import com.bandingjalan.app.data.db.BudgetItemEntity;
import com.bandingjalan.app.data.db.CandidateEntity;
import com.bandingjalan.app.data.db.HomeOriginEntity;
import com.bandingjalan.app.data.db.PlaceEntity;
import com.bandingjalan.app.data.db.TripGroupEntity;
import com.bandingjalan.app.data.db.VehicleProfileEntity;
import com.bandingjalan.app.data.db.WeatherSnapshotEntity;
import com.bandingjalan.app.data.repository.CandidateRepository;
import com.bandingjalan.app.data.repository.DestinationMedia;
import com.bandingjalan.app.data.repository.EnrichResult;
import com.bandingjalan.app.data.repository.LatLngPoint;
import com.bandingjalan.app.data.repository.LiveWeatherBundle;
import com.bandingjalan.app.data.repository.NearbyLandmark;
import com.bandingjalan.app.data.repository.PlaceSearchItem;
import com.bandingjalan.app.data.repository.TripGroupRepository;
import com.bandingjalan.app.domain.Scoring;

import java.util.Collections;
import java.util.List;
import java.util.Set;

/** Candidate Detail ViewModel: media, route, live/hourly/7d weather, nearby landmarks, tags, crowd, budget & places. */
public final class CandidateDetailViewModel extends ViewModel {
    private final long groupId;
    private final long candidateId;
    private final CandidateRepository candidateRepository;
    private final TripGroupRepository tripGroupRepository;
    private final AppExecutors executors;

    private final MutableLiveData<LiveWeatherBundle> liveWeather = new MutableLiveData<>(null);
    private final MutableLiveData<DestinationMedia> media = new MutableLiveData<>(null);
    private final MutableLiveData<List<NearbyLandmark>> nearbyLandmarks = new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<List<LatLngPoint>> routePoints = new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<List<PlaceSearchItem>> placeSearchResults = new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<Boolean> busy = new MutableLiveData<>(false);
    private final MutableLiveData<String> message = new MutableLiveData<>(null);

    private String lastExtrasKey = "";

    public CandidateDetailViewModel(
            long groupId,
            long candidateId,
            @NonNull CandidateRepository candidateRepository,
            @NonNull TripGroupRepository tripGroupRepository,
            @NonNull AppExecutors executors
    ) {
        this.groupId = groupId;
        this.candidateId = candidateId;
        this.candidateRepository = candidateRepository;
        this.tripGroupRepository = tripGroupRepository;
        this.executors = executors;
    }

    @NonNull public LiveData<TripGroupEntity> observeGroup() { return tripGroupRepository.observeGroup(groupId); }
    @NonNull public LiveData<CandidateEntity> observeCandidate() { return candidateRepository.observeCandidate(candidateId); }
    @NonNull public LiveData<List<BudgetItemEntity>> observeBudgetItems() { return candidateRepository.observeBudgetItems(candidateId); }
    @NonNull public LiveData<List<PlaceEntity>> observePlaces() { return candidateRepository.observePlaces(candidateId); }
    @NonNull public LiveData<List<WeatherSnapshotEntity>> observeWeather() { return candidateRepository.observeWeather(candidateId); }
    @NonNull public LiveData<HomeOriginEntity> observeHomeOrigin() { return candidateRepository.observeHomeOrigin(); }
    @NonNull public LiveData<VehicleProfileEntity> observeVehicle() { return candidateRepository.observeVehicleProfile(); }

    @NonNull public LiveData<LiveWeatherBundle> getLiveWeather() { return liveWeather; }
    @NonNull public LiveData<DestinationMedia> getMedia() { return media; }
    @NonNull public LiveData<List<NearbyLandmark>> getNearbyLandmarks() { return nearbyLandmarks; }
    @NonNull public LiveData<List<LatLngPoint>> getRoutePoints() { return routePoints; }
    @NonNull public LiveData<List<PlaceSearchItem>> getPlaceSearchResults() { return placeSearchResults; }
    @NonNull public LiveData<Boolean> isBusy() { return busy; }
    @NonNull public LiveData<String> getMessage() { return message; }

    public void clearMessage() {
        message.setValue(null);
    }

    public void loadExtrasIfNeeded(@Nullable CandidateEntity candidate, @Nullable HomeOriginEntity home) {
        if (candidate == null) return;
        String key = candidate.name + "|" + candidate.lat + "|" + candidate.lng
                + "|" + (home != null ? home.lat + "," + home.lng : "nohome");
        if (key.equals(lastExtrasKey)) return;
        lastExtrasKey = key;

        // 1. Destination hero photo
        executors.networkIo().execute(() -> {
            DestinationMedia m = candidateRepository.fetchDestinationMedia(candidate.name, candidate.lat, candidate.lng);
            media.postValue(m);
        });

        if (candidate.lat != null && candidate.lng != null) {
            final double lat = candidate.lat;
            final double lng = candidate.lng;
            // 2. Live + hourly + 7d weather
            executors.networkIo().execute(() -> {
                LiveWeatherBundle w = candidateRepository.fetchLiveWeather(lat, lng, candidateId, false);
                liveWeather.postValue(w);
            });
            // 3. Nearby Wikipedia landmarks
            executors.networkIo().execute(() -> {
                List<NearbyLandmark> list = candidateRepository.fetchNearbyLandmarks(lat, lng);
                nearbyLandmarks.postValue(list);
            });
            // 4. OSRM route geometry + backfill distance if missing
            if (home != null) {
                executors.networkIo().execute(() -> {
                    if (candidate.distanceM == null || candidate.durationS == null) {
                        candidateRepository.refreshDistanceOnly(candidateId);
                    }
                    List<LatLngPoint> geom = candidateRepository.fetchRouteGeometry(home.lat, home.lng, lat, lng);
                    routePoints.postValue(geom);
                });
            }
        }
    }

    public void refreshEnrichment() {
        busy.setValue(true);
        executors.networkIo().execute(() -> {
            try {
                EnrichResult res = candidateRepository.enrich(candidateId);
                CandidateEntity cand = candidateRepository.candidateOnce(candidateId);
                if (cand != null && cand.lat != null && cand.lng != null) {
                    LiveWeatherBundle w = candidateRepository.fetchLiveWeather(cand.lat, cand.lng, candidateId, true);
                    liveWeather.postValue(w);
                }
                if (!res.hasCoordinates) {
                    message.postValue("Destinasi belum punya koordinat — tautkan lokasi dulu.");
                } else if (res.distanceOk && res.weatherOk) {
                    message.postValue("Jarak & prakiraan cuaca diperbarui.");
                } else if (res.weatherOk) {
                    message.postValue(res.homeOriginSet
                            ? "Cuaca diperbarui (rute belum tersedia)."
                            : "Cuaca diperbarui. Atur Kota Asal di Profil untuk jarak.");
                } else {
                    message.postValue("Gagal memperbarui cuaca/jarak — periksa koneksi.");
                }
            } catch (Exception e) {
                message.postValue(UiErrorMapper.toUserMessage(e));
            } finally {
                busy.postValue(false);
            }
        });
    }

    public void attachCoordsFromMap(double lat, double lng) {
        busy.setValue(true);
        executors.networkIo().execute(() -> {
            try {
                PlaceSearchItem resolved = candidateRepository.reverseGeocode(lat, lng);
                candidateRepository.upgradeCandidate(candidateId, resolved.toGeocodingPlace());
                lastExtrasKey = "";
                message.postValue("Koordinat ditautkan & rute/cuaca diperbarui.");
            } catch (Exception e) {
                message.postValue(UiErrorMapper.toUserMessage(e));
            } finally {
                busy.postValue(false);
            }
        });
    }

    public void toggleTag(@NonNull Set<String> currentTags, @NonNull String tag) {
        Set<String> next = new java.util.LinkedHashSet<>(currentTags);
        if (next.contains(tag)) next.remove(tag);
        else next.add(tag);
        executors.diskIo().execute(() -> candidateRepository.setTags(candidateId, next));
    }

    public void setCrowd(@Nullable Integer level) {
        executors.diskIo().execute(() -> {
            try {
                candidateRepository.setCrowd(candidateId, level);
            } catch (Exception e) {
                message.postValue(UiErrorMapper.toUserMessage(e));
            }
        });
    }

    public void addOrUpdateBudgetItem(@Nullable Long editId, @NonNull String label, @NonNull String costText, @NonNull String qtyText) {
        long cost;
        int qty;
        try {
            String digits = costText.trim().replace(".", "").replace(",", "");
            cost = Long.parseLong(digits);
        } catch (Exception e) {
            message.setValue("Estimasi biaya tidak valid.");
            return;
        }
        try {
            qty = qtyText.trim().isEmpty() ? 1 : Integer.parseInt(qtyText.trim());
        } catch (Exception e) {
            message.setValue("Qty tidak valid.");
            return;
        }
        executors.diskIo().execute(() -> {
            try {
                if (editId == null) {
                    candidateRepository.addBudgetItem(candidateId, label, cost, qty);
                    message.postValue("Item biaya ditambahkan.");
                } else {
                    candidateRepository.updateBudgetItem(editId, label, cost, qty);
                    message.postValue("Item biaya diperbarui.");
                }
            } catch (Exception e) {
                message.postValue(UiErrorMapper.toUserMessage(e));
            }
        });
    }

    public void deleteBudgetItem(long itemId) {
        executors.diskIo().execute(() -> candidateRepository.deleteBudgetItem(itemId));
    }

    public void insertFuelEstimate() {
        executors.diskIo().execute(() -> {
            try {
                long amount = candidateRepository.insertFuelEstimate(candidateId);
                message.postValue("Perkiraan bensin ditambahkan: " + Scoring.formatRupiah(amount));
            } catch (Exception e) {
                message.postValue(UiErrorMapper.toUserMessage(e));
            }
        });
    }

    public void searchPlacesNearCandidate(@NonNull String query, @Nullable Double biasLat, @Nullable Double biasLng) {
        String trimmed = query.trim();
        if (trimmed.isEmpty()) {
            placeSearchResults.setValue(Collections.emptyList());
            return;
        }
        busy.setValue(true);
        executors.networkIo().execute(() -> {
            try {
                List<PlaceSearchItem> results = candidateRepository.searchUniversalPlaces(trimmed, biasLat, biasLng);
                placeSearchResults.postValue(results);
                if (results.isEmpty()) {
                    message.postValue("Tempat tidak ditemukan — coba kata lain atau tambah manual.");
                }
            } catch (Exception e) {
                message.postValue(UiErrorMapper.toUserMessage(e));
            } finally {
                busy.postValue(false);
            }
        });
    }

    public void clearPlaceSearchResults() {
        placeSearchResults.setValue(Collections.emptyList());
    }

    public void addPlaceFromSearch(@NonNull PlaceSearchItem item, @NonNull String category, long estCost) {
        executors.diskIo().execute(() -> {
            try {
                candidateRepository.addPlaceFromSearch(candidateId, item, category, estCost);
                placeSearchResults.postValue(Collections.emptyList());
                message.postValue("Tempat ditambahkan: " + item.name);
            } catch (Exception e) {
                message.postValue(UiErrorMapper.toUserMessage(e));
            }
        });
    }

    public void addPlaceFromMap(double lat, double lng, @NonNull String category, long estCost) {
        busy.setValue(true);
        executors.networkIo().execute(() -> {
            try {
                PlaceSearchItem item = candidateRepository.reverseGeocode(lat, lng);
                candidateRepository.addPlaceFromSearch(candidateId, item, category, estCost);
                message.postValue("Titik peta ditambahkan: " + item.name);
            } catch (Exception e) {
                message.postValue(UiErrorMapper.toUserMessage(e));
            } finally {
                busy.postValue(false);
            }
        });
    }

    public void addPlaceManual(@NonNull String name, @NonNull String category, @NonNull String costText) {
        long cost = 0L;
        if (!costText.trim().isEmpty()) {
            try {
                cost = Long.parseLong(costText.trim().replace(".", "").replace(",", ""));
            } catch (Exception e) {
                message.setValue("Estimasi biaya tempat tidak valid.");
                return;
            }
        }
        final long finalCost = cost;
        executors.diskIo().execute(() -> {
            try {
                candidateRepository.addPlaceManual(candidateId, name, category, finalCost);
                message.postValue("Tempat ditambahkan: " + name.trim());
            } catch (Exception e) {
                message.postValue(UiErrorMapper.toUserMessage(e));
            }
        });
    }

    public void addPlaceFromLandmark(@NonNull NearbyLandmark landmark) {
        executors.diskIo().execute(() -> {
            try {
                candidateRepository.addPlaceFromLandmark(candidateId, landmark, 0L);
                message.postValue(landmark.title + " ditambahkan ke daftar tempat.");
            } catch (Exception e) {
                message.postValue(UiErrorMapper.toUserMessage(e));
            }
        });
    }

    public void deletePlace(long placeId) {
        executors.diskIo().execute(() -> candidateRepository.deletePlace(placeId));
    }
}
