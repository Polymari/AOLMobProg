package com.bandingjalan.app.data.repository;

import android.util.Log;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.bandingjalan.app.data.api.Apis;
import com.bandingjalan.app.data.api.dto.GeocodingDtos;
import com.bandingjalan.app.data.api.dto.PhotonDtos;
import com.bandingjalan.app.data.db.HomeOriginDao;
import com.bandingjalan.app.data.db.HomeOriginEntity;
import com.bandingjalan.app.data.db.VehicleProfileDao;
import com.bandingjalan.app.data.db.VehicleProfileEntity;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import retrofit2.HttpException;
import retrofit2.Response;

/** Home origin + single-row vehicle profile repository. */
public final class HomeRepository {
    private static final String TAG = "BandingJalan";

    public interface UserIdSupplier {
        @NonNull
        String getUserId();
    }

    private final HomeOriginDao homeOriginDao;
    private final VehicleProfileDao vehicleProfileDao;
    private final Apis.OpenMeteoApi geocodingApi;
    private final Apis.PhotonApi photonApi;
    private final UserIdSupplier currentUserId;

    public HomeRepository(
            @NonNull HomeOriginDao homeOriginDao,
            @NonNull VehicleProfileDao vehicleProfileDao,
            @NonNull Apis.OpenMeteoApi geocodingApi,
            @NonNull Apis.PhotonApi photonApi,
            @NonNull UserIdSupplier currentUserId
    ) {
        this.homeOriginDao = homeOriginDao;
        this.vehicleProfileDao = vehicleProfileDao;
        this.geocodingApi = geocodingApi;
        this.photonApi = photonApi;
        this.currentUserId = currentUserId;
    }

    @NonNull
    public LiveData<HomeOriginEntity> observeOrigin() {
        return homeOriginDao.observeForUser(currentUserId.getUserId());
    }

    @NonNull
    public LiveData<VehicleProfileEntity> observeVehicle() {
        return vehicleProfileDao.observeForUser(currentUserId.getUserId());
    }

    @NonNull
    public List<GeocodingDtos.GeocodingPlace> searchPlaces(@NonNull String query) throws IOException {
        String trimmed = query.trim();
        if (trimmed.isEmpty()) return Collections.emptyList();
        Response<GeocodingDtos.GeocodingResponse> resp = geocodingApi.search(trimmed, 5, "id", "json").execute();
        if (!resp.isSuccessful()) throw new HttpException(resp);
        GeocodingDtos.GeocodingResponse body = resp.body();
        if (body == null || body.results == null) return Collections.emptyList();
        List<GeocodingDtos.GeocodingPlace> out = new ArrayList<>();
        for (GeocodingDtos.GeocodingPlace p : body.results) {
            if (p != null && p.name != null && !p.name.trim().isEmpty() && p.latitude != null && p.longitude != null) {
                out.add(p);
            }
        }
        return out;
    }

    /** Universal search via Photon with Open-Meteo fallback. */
    @NonNull
    public List<PlaceSearchItem> searchUniversal(@NonNull String query) throws IOException {
        String trimmed = query.trim();
        if (trimmed.isEmpty()) return Collections.emptyList();
        List<PlaceSearchItem> photonResults = new ArrayList<>();
        try {
            Response<PhotonDtos.PhotonResponse> resp = photonApi.search(trimmed, 12, -6.2, 106.8, 0.5).execute();
            if (resp.isSuccessful() && resp.body() != null && resp.body().features != null) {
                for (PhotonDtos.PhotonFeature f : resp.body().features) {
                    PlaceSearchItem item = Mappers.toPlaceSearchItem(f);
                    if (item != null) photonResults.add(item);
                }
            }
        } catch (Exception e) {
            Log.w(TAG, "Photon home search failed, falling back to Open-Meteo", e);
        }
        if (!photonResults.isEmpty()) {
            CandidateRepository.sortIndonesiaFirst(photonResults, -6.2, 106.8);
            return photonResults.size() > 6 ? photonResults.subList(0, 6) : photonResults;
        }

        List<PlaceSearchItem> fallback = new ArrayList<>();
        for (GeocodingDtos.GeocodingPlace p : searchPlaces(trimmed)) {
            PlaceSearchItem item = Mappers.toPlaceSearchItem(p);
            if (item != null) fallback.add(item);
        }
        return fallback;
    }

    @NonNull
    public PlaceSearchItem reverseGeocode(double lat, double lng) {
        try {
            Response<PhotonDtos.PhotonResponse> resp = photonApi.reverse(lat, lng, 1).execute();
            if (resp.isSuccessful() && resp.body() != null && resp.body().features != null && !resp.body().features.isEmpty()) {
                PlaceSearchItem item = Mappers.toPlaceSearchItem(resp.body().features.get(0));
                if (item != null) return item.withCoords(lat, lng);
            }
        } catch (Exception ignored) {
        }
        return new PlaceSearchItem(
                String.format(Locale.US, "Lokasi (%.4f, %.4f)", lat, lng),
                null,
                lat,
                lng,
                "Titik Peta"
        );
    }

    public void saveOrigin(@NonNull GeocodingDtos.GeocodingPlace place) {
        HomeOriginEntity base = Mappers.toHomeOrigin(place);
        if (base == null) {
            throw new IllegalArgumentException("Hasil pencarian tidak lengkap (koordinat kosong).");
        }
        String userId = currentUserId.getUserId();
        long now = System.currentTimeMillis();
        homeOriginDao.clearForUser(userId);
        homeOriginDao.upsert(new HomeOriginEntity(base.name, base.admin1, base.lat, base.lng, userId, now, 1));
    }

    public void saveOrigin(@NonNull PlaceSearchItem item) {
        String userId = currentUserId.getUserId();
        long now = System.currentTimeMillis();
        homeOriginDao.clearForUser(userId);
        homeOriginDao.upsert(new HomeOriginEntity(item.name, item.admin1, item.lat, item.lng, userId, now, 1));
    }

    public void saveVehicle(double consumptionKmpl, long fuelPricePerLiter) {
        if (consumptionKmpl <= 0.0) {
            throw new IllegalArgumentException("Konsumsi harus di atas 0 km/L.");
        }
        if (fuelPricePerLiter < 0L) {
            throw new IllegalArgumentException("Harga bensin tidak boleh negatif.");
        }
        String userId = currentUserId.getUserId();
        vehicleProfileDao.clearForUser(userId);
        vehicleProfileDao.upsert(new VehicleProfileEntity(
                consumptionKmpl,
                fuelPricePerLiter,
                userId,
                System.currentTimeMillis(),
                1
        ));
    }
}
