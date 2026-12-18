package com.bandingjalan.app.data.repository;

import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;

import com.bandingjalan.app.data.PresetDestination;
import com.bandingjalan.app.data.api.Apis;
import com.bandingjalan.app.data.api.dto.ForecastDtos;
import com.bandingjalan.app.data.api.dto.GeocodingDtos;
import com.bandingjalan.app.data.api.dto.NominatimResult;
import com.bandingjalan.app.data.api.dto.OsrmDtos;
import com.bandingjalan.app.data.api.dto.PhotonDtos;
import com.bandingjalan.app.data.api.dto.WikiDtos;
import com.bandingjalan.app.data.db.BudgetItemDao;
import com.bandingjalan.app.data.db.BudgetItemEntity;
import com.bandingjalan.app.data.db.CandidateDao;
import com.bandingjalan.app.data.db.CandidateEntity;
import com.bandingjalan.app.data.db.DbConstants;
import com.bandingjalan.app.data.db.DecisionDao;
import com.bandingjalan.app.data.db.DecisionEntity;
import com.bandingjalan.app.data.db.HomeOriginDao;
import com.bandingjalan.app.data.db.HomeOriginEntity;
import com.bandingjalan.app.data.db.PlaceDao;
import com.bandingjalan.app.data.db.PlaceEntity;
import com.bandingjalan.app.data.db.VehicleProfileDao;
import com.bandingjalan.app.data.db.VehicleProfileEntity;
import com.bandingjalan.app.data.db.WeatherSnapshotDao;
import com.bandingjalan.app.data.db.WeatherSnapshotEntity;
import com.bandingjalan.app.domain.Scoring;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import retrofit2.HttpException;
import retrofit2.Response;

/** Candidates, budget lines, places, live/cached weather, OSRM routes, Wikipedia media/landmarks, and decisions. */
public final class CandidateRepository {
    private static final String TAG = "BandingJalan";

    private final CandidateDao candidateDao;
    private final PlaceDao placeDao;
    private final BudgetItemDao budgetItemDao;
    private final WeatherSnapshotDao weatherSnapshotDao;
    private final DecisionDao decisionDao;
    private final HomeOriginDao homeOriginDao;
    private final VehicleProfileDao vehicleProfileDao;
    private final Apis.OpenMeteoApi geocodingApi;
    private final Apis.OpenMeteoForecastApi forecastApi;
    private final Apis.OsrmApi osrmApi;
    private final Apis.NominatimApi nominatimApi;
    private final Apis.PhotonApi photonApi;
    private final Apis.WikipediaApi wikipediaApi;
    private final HomeRepository.UserIdSupplier currentUserId;

    private final ConcurrentHashMap<String, LiveWeatherBundle> liveWeatherCache = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, List<LatLngPoint>> routeGeometryCache = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, DestinationMedia> mediaCache = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, List<NearbyLandmark>> nearbyCache = new ConcurrentHashMap<>();

    public CandidateRepository(
            @NonNull CandidateDao candidateDao,
            @NonNull PlaceDao placeDao,
            @NonNull BudgetItemDao budgetItemDao,
            @NonNull WeatherSnapshotDao weatherSnapshotDao,
            @NonNull DecisionDao decisionDao,
            @NonNull HomeOriginDao homeOriginDao,
            @NonNull VehicleProfileDao vehicleProfileDao,
            @NonNull Apis.OpenMeteoApi geocodingApi,
            @NonNull Apis.OpenMeteoForecastApi forecastApi,
            @NonNull Apis.OsrmApi osrmApi,
            @NonNull Apis.NominatimApi nominatimApi,
            @NonNull Apis.PhotonApi photonApi,
            @NonNull Apis.WikipediaApi wikipediaApi,
            @NonNull HomeRepository.UserIdSupplier currentUserId
    ) {
        this.candidateDao = candidateDao;
        this.placeDao = placeDao;
        this.budgetItemDao = budgetItemDao;
        this.weatherSnapshotDao = weatherSnapshotDao;
        this.decisionDao = decisionDao;
        this.homeOriginDao = homeOriginDao;
        this.vehicleProfileDao = vehicleProfileDao;
        this.geocodingApi = geocodingApi;
        this.forecastApi = forecastApi;
        this.osrmApi = osrmApi;
        this.nominatimApi = nominatimApi;
        this.photonApi = photonApi;
        this.wikipediaApi = wikipediaApi;
        this.currentUserId = currentUserId;
    }

    private static String coordKey(double lat, double lng) {
        return String.format(Locale.US, "%.3f,%.3f", lat, lng);
    }

    // ---------- reads ----------

    @NonNull public LiveData<List<CandidateEntity>> observeCandidates(long groupId) { return candidateDao.observeForGroup(groupId); }
    @NonNull public LiveData<CandidateEntity> observeCandidate(long candidateId) { return candidateDao.observeById(candidateId); }
    @NonNull public LiveData<List<PlaceEntity>> observePlaces(long candidateId) { return placeDao.observeForCandidate(candidateId); }
    @NonNull public LiveData<List<BudgetItemEntity>> observeBudgetItems(long candidateId) { return budgetItemDao.observeForCandidate(candidateId); }
    @NonNull public LiveData<List<WeatherSnapshotEntity>> observeWeather(long candidateId) { return weatherSnapshotDao.observeForCandidate(candidateId); }
    @NonNull public LiveData<DecisionEntity> observeDecision(long groupId) { return decisionDao.observeForGroup(groupId); }
    @NonNull public LiveData<List<DecisionEntity>> observeAllDecisions() { return decisionDao.observeAll(); }
    @NonNull public LiveData<HomeOriginEntity> observeHomeOrigin() { return homeOriginDao.observeForUser(currentUserId.getUserId()); }
    @NonNull public LiveData<VehicleProfileEntity> observeVehicleProfile() { return vehicleProfileDao.observeForUser(currentUserId.getUserId()); }

    @Nullable public CandidateEntity candidateOnce(long candidateId) { return candidateDao.getByIdOnce(candidateId); }
    @NonNull public List<CandidateEntity> candidatesOnce(long groupId) { return candidateDao.getForGroupOnce(groupId); }
    @NonNull public List<PlaceEntity> placesOnce(long candidateId) { return placeDao.getForCandidateOnce(candidateId); }
    @NonNull public List<BudgetItemEntity> budgetItemsOnce(long candidateId) { return budgetItemDao.getForCandidateOnce(candidateId); }
    @NonNull public List<WeatherSnapshotEntity> weatherOnce(long candidateId) { return weatherSnapshotDao.getForCandidateOnce(candidateId); }
    public long budgetSumOnce(long candidateId) { return budgetItemDao.costSumOnce(candidateId); }
    public long placeSumOnce(long candidateId) { return placeDao.costSumOnce(candidateId); }

    // ---------- creation ----------

    public long addFromGeocoding(long groupId, @NonNull GeocodingDtos.GeocodingPlace place) {
        CandidateEntity shell = Mappers.toCandidateShell(place, groupId, System.currentTimeMillis());
        if (shell == null) {
            throw new IllegalArgumentException("Hasil pencarian tidak lengkap (koordinat kosong).");
        }
        long id = candidateDao.insert(shell);
        enrich(id);
        return id;
    }

    public long addFromPlaceSearch(long groupId, @NonNull PlaceSearchItem item) {
        CandidateEntity shell = Mappers.toCandidateShell(item, groupId, System.currentTimeMillis());
        long id = candidateDao.insert(shell);
        enrich(id);
        return id;
    }

    public long addFromPreset(
            long groupId,
            @NonNull String name,
            @NonNull String admin1,
            double lat,
            double lng,
            @NonNull Set<String> tags
    ) {
        long now = System.currentTimeMillis();
        long id = candidateDao.insert(new CandidateEntity(
                groupId,
                DbConstants.SOURCE_PRESET,
                name,
                admin1,
                lat,
                lng,
                Scoring.tagsToCsv(tags),
                now
        ));
        enrich(id);
        return id;
    }

    public long addFromPreset(long groupId, @NonNull PresetDestination preset) {
        return addFromPreset(groupId, preset.name, preset.admin1, preset.lat, preset.lng, preset.tags);
    }

    public long addManual(long groupId, @NonNull String name) {
        if (name.trim().isEmpty()) {
            throw new IllegalArgumentException("Nama destinasi wajib diisi.");
        }
        long now = System.currentTimeMillis();
        return candidateDao.insert(new CandidateEntity(
                groupId,
                DbConstants.SOURCE_MANUAL,
                name.trim(),
                null,
                null,
                null,
                "",
                now
        ));
    }

    // ---------- universal search ----------

    @NonNull
    public List<GeocodingDtos.GeocodingPlace> searchDestinations(@NonNull String query) throws IOException {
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

    @NonNull
    public List<PlaceSearchItem> searchUniversalPlaces(
            @NonNull String query,
            @Nullable Double biasLat,
            @Nullable Double biasLng
    ) throws IOException {
        String trimmed = query.trim();
        if (trimmed.isEmpty()) return Collections.emptyList();
        HomeOriginEntity home = (biasLat == null || biasLng == null)
                ? homeOriginDao.getForUserOnce(currentUserId.getUserId())
                : null;
        double lat = biasLat != null ? biasLat : (home != null ? home.lat : -6.2);
        double lng = biasLng != null ? biasLng : (home != null ? home.lng : 106.8);

        List<PlaceSearchItem> photonResults = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        try {
            Response<PhotonDtos.PhotonResponse> resp = photonApi.search(trimmed, 15, lat, lng, 0.5).execute();
            if (resp.isSuccessful() && resp.body() != null && resp.body().features != null) {
                for (PhotonDtos.PhotonFeature f : resp.body().features) {
                    PlaceSearchItem item = Mappers.toPlaceSearchItem(f);
                    if (item != null) {
                        String dedup = item.name.toLowerCase(Locale.ROOT) + "|" + coordKey(item.lat, item.lng);
                        if (seen.add(dedup)) {
                            photonResults.add(item);
                        }
                    }
                }
            }
        } catch (Exception e) {
            Log.w(TAG, "Photon search failed for '" + trimmed + "', falling back to Open-Meteo", e);
        }
        if (!photonResults.isEmpty()) {
            sortIndonesiaFirst(photonResults, lat, lng);
            return photonResults.size() > 8 ? photonResults.subList(0, 8) : photonResults;
        }

        List<PlaceSearchItem> fallback = new ArrayList<>();
        for (GeocodingDtos.GeocodingPlace p : searchDestinations(trimmed)) {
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
                String.format(Locale.US, "Titik (%.4f, %.4f)", lat, lng),
                null,
                lat,
                lng,
                "Titik Peta"
        );
    }

    // ---------- enrichment, live weather, routes, media ----------

    @NonNull
    public EnrichResult enrich(long candidateId) {
        CandidateEntity candidate = candidateDao.getByIdOnce(candidateId);
        if (candidate == null) {
            return new EnrichResult(false, false, false, false);
        }
        Double lat = candidate.lat;
        Double lng = candidate.lng;
        HomeOriginEntity home = homeOriginDao.getForUserOnce(currentUserId.getUserId());
        if (lat == null || lng == null) {
            return new EnrichResult(false, false, false, home != null);
        }

        boolean distanceOk = false;
        boolean weatherOk = false;

        if (home != null) {
            try {
                String coords = home.lng + "," + home.lat + ";" + lng + "," + lat;
                Response<OsrmDtos.OsrmResponse> resp = osrmApi.route(coords, "simplified", "geojson").execute();
                if (resp.isSuccessful() && resp.body() != null) {
                    double[] pair = Mappers.firstRouteDistanceDuration(resp.body());
                    if (pair != null) {
                        candidateDao.updateDistanceDuration(candidateId, pair[0], pair[1], System.currentTimeMillis());
                        List<LatLngPoint> geom = Mappers.firstRouteGeometry(resp.body());
                        if (!geom.isEmpty()) {
                            routeGeometryCache.put(coordKey(home.lat, home.lng) + "->" + coordKey(lat, lng), geom);
                        }
                        distanceOk = true;
                    }
                }
            } catch (Exception e) {
                Log.w(TAG, "OSRM enrichment failed for candidate " + candidateId, e);
            }
        }

        try {
            long fetchedAt = System.currentTimeMillis();
            Response<ForecastDtos.ForecastResponse> resp = forecastApi.forecast(
                    lat, lng, Apis.CURRENT_FIELDS, Apis.HOURLY_FIELDS, Apis.DAILY_FIELDS, "auto", 7
            ).execute();
            if (resp.isSuccessful() && resp.body() != null) {
                liveWeatherCache.put(coordKey(lat, lng), Mappers.toLiveWeatherBundle(resp.body(), fetchedAt));
                List<WeatherSnapshotEntity> snapshots = Mappers.toSnapshots(resp.body(), candidateId, fetchedAt);
                if (!snapshots.isEmpty()) {
                    weatherSnapshotDao.upsertAll(snapshots);
                    weatherOk = true;
                }
            }
        } catch (Exception e) {
            Log.w(TAG, "Weather enrichment failed for candidate " + candidateId, e);
        }

        return new EnrichResult(true, distanceOk, weatherOk, home != null);
    }

    public boolean refreshWeather(long candidateId) {
        CandidateEntity candidate = candidateDao.getByIdOnce(candidateId);
        if (candidate == null || candidate.lat == null || candidate.lng == null) return false;
        try {
            long fetchedAt = System.currentTimeMillis();
            Response<ForecastDtos.ForecastResponse> resp = forecastApi.forecast(
                    candidate.lat, candidate.lng, Apis.CURRENT_FIELDS, Apis.HOURLY_FIELDS, Apis.DAILY_FIELDS, "auto", 7
            ).execute();
            if (resp.isSuccessful() && resp.body() != null) {
                liveWeatherCache.put(coordKey(candidate.lat, candidate.lng), Mappers.toLiveWeatherBundle(resp.body(), fetchedAt));
                List<WeatherSnapshotEntity> snapshots = Mappers.toSnapshots(resp.body(), candidateId, fetchedAt);
                if (!snapshots.isEmpty()) {
                    weatherSnapshotDao.upsertAll(snapshots);
                    return true;
                }
            }
        } catch (Exception e) {
            Log.w(TAG, "Weather refresh failed for candidate " + candidateId, e);
        }
        return false;
    }

    @Nullable
    public LiveWeatherBundle fetchLiveWeather(double lat, double lng, @Nullable Long candidateId, boolean forceRefresh) {
        String key = coordKey(lat, lng);
        LiveWeatherBundle cached = liveWeatherCache.get(key);
        if (!forceRefresh && cached != null && (System.currentTimeMillis() - cached.fetchedAt) < 15 * 60_000L) {
            return cached;
        }
        try {
            long fetchedAt = System.currentTimeMillis();
            Response<ForecastDtos.ForecastResponse> resp = forecastApi.forecast(
                    lat, lng, Apis.CURRENT_FIELDS, Apis.HOURLY_FIELDS, Apis.DAILY_FIELDS, "auto", 7
            ).execute();
            if (resp.isSuccessful() && resp.body() != null) {
                LiveWeatherBundle bundle = Mappers.toLiveWeatherBundle(resp.body(), fetchedAt);
                liveWeatherCache.put(key, bundle);
                if (candidateId != null) {
                    List<WeatherSnapshotEntity> snapshots = Mappers.toSnapshots(resp.body(), candidateId, fetchedAt);
                    if (!snapshots.isEmpty()) weatherSnapshotDao.upsertAll(snapshots);
                }
                return bundle;
            }
        } catch (Exception e) {
            Log.w(TAG, "Live weather fetch failed for " + key, e);
        }
        return cached;
    }

    @NonNull
    public List<LatLngPoint> fetchRouteGeometry(double fromLat, double fromLng, double toLat, double toLng) {
        String key = coordKey(fromLat, fromLng) + "->" + coordKey(toLat, toLng);
        List<LatLngPoint> cached = routeGeometryCache.get(key);
        if (cached != null) return cached;
        try {
            String coords = fromLng + "," + fromLat + ";" + toLng + "," + toLat;
            Response<OsrmDtos.OsrmResponse> resp = osrmApi.route(coords, "simplified", "geojson").execute();
            if (resp.isSuccessful() && resp.body() != null) {
                List<LatLngPoint> geom = Mappers.firstRouteGeometry(resp.body());
                if (!geom.isEmpty()) {
                    routeGeometryCache.put(key, geom);
                    return geom;
                }
            }
        } catch (Exception e) {
            Log.w(TAG, "Route geometry fetch failed for " + key, e);
        }
        return Collections.emptyList();
    }

    /** Backfills or recalculates OSRM driving distance/duration for all user candidates with coordinates. */
    public void recalculateDistancesForUser() {
        HomeOriginEntity home = homeOriginDao.getForUserOnce(currentUserId.getUserId());
        if (home == null) return;
        List<CandidateEntity> all = candidateDao.getForUserOnce(currentUserId.getUserId());
        for (CandidateEntity cand : all) {
            if (cand.lat == null || cand.lng == null) continue;
            try {
                String coords = home.lng + "," + home.lat + ";" + cand.lng + "," + cand.lat;
                Response<OsrmDtos.OsrmResponse> resp = osrmApi.route(coords, "simplified", "geojson").execute();
                if (resp.isSuccessful() && resp.body() != null) {
                    double[] pair = Mappers.firstRouteDistanceDuration(resp.body());
                    if (pair != null) {
                        candidateDao.updateDistanceDuration(cand.id, pair[0], pair[1], System.currentTimeMillis());
                        List<LatLngPoint> geom = Mappers.firstRouteGeometry(resp.body());
                        if (!geom.isEmpty()) {
                            routeGeometryCache.put(coordKey(home.lat, home.lng) + "->" + coordKey(cand.lat, cand.lng), geom);
                        }
                    }
                }
            } catch (Exception e) {
                Log.w(TAG, "Distance refresh failed for candidate " + cand.id, e);
            }
        }
    }

    /** Refreshes OSRM distance/duration for a single candidate if home origin is set and coords exist. */
    public void refreshDistanceOnly(long candidateId) {
        HomeOriginEntity home = homeOriginDao.getForUserOnce(currentUserId.getUserId());
        CandidateEntity cand = candidateDao.getByIdOnce(candidateId);
        if (home == null || cand == null || cand.lat == null || cand.lng == null) return;
        try {
            String coords = home.lng + "," + home.lat + ";" + cand.lng + "," + cand.lat;
            Response<OsrmDtos.OsrmResponse> resp = osrmApi.route(coords, "simplified", "geojson").execute();
            if (resp.isSuccessful() && resp.body() != null) {
                double[] pair = Mappers.firstRouteDistanceDuration(resp.body());
                if (pair != null) {
                    candidateDao.updateDistanceDuration(cand.id, pair[0], pair[1], System.currentTimeMillis());
                    List<LatLngPoint> geom = Mappers.firstRouteGeometry(resp.body());
                    if (!geom.isEmpty()) {
                        routeGeometryCache.put(coordKey(home.lat, home.lng) + "->" + coordKey(cand.lat, cand.lng), geom);
                    }
                }
            }
        } catch (Exception e) {
            Log.w(TAG, "Distance backfill failed for candidate " + candidateId, e);
        }
    }

    /** Ranks Indonesian results ahead of foreign homonyms, then nearest to bias coordinates. */
    public static void sortIndonesiaFirst(@NonNull List<PlaceSearchItem> list, double biasLat, double biasLng) {
        list.sort((a, b) -> {
            boolean aId = isInIndonesia(a);
            boolean bId = isInIndonesia(b);
            if (aId != bId) return aId ? -1 : 1;
            double da = approxDistSq(a.lat, a.lng, biasLat, biasLng);
            double db = approxDistSq(b.lat, b.lng, biasLat, biasLng);
            return Double.compare(da, db);
        });
    }

    private static boolean isInIndonesia(@NonNull PlaceSearchItem item) {
        if (item.country != null && item.country.toLowerCase(Locale.ROOT).contains("indonesia")) {
            return true;
        }
        return item.lat >= -11.5 && item.lat <= 6.5 && item.lng >= 94.5 && item.lng <= 141.5;
    }

    private static double approxDistSq(double lat1, double lng1, double lat2, double lng2) {
        double dLat = lat1 - lat2;
        double dLng = lng1 - lng2;
        return dLat * dLat + dLng * dLng;
    }

    @NonNull
    public DestinationMedia fetchDestinationMedia(@NonNull String name, @Nullable Double lat, @Nullable Double lng) {
        String latKey = lat != null ? String.format(Locale.US, "%.2f", lat) : "null";
        String cacheKey = name.trim().toLowerCase(Locale.ROOT) + "|" + latKey;
        DestinationMedia cached = mediaCache.get(cacheKey);
        if (cached != null) return cached;

        String cleanTitle = name.trim();
        if (cleanTitle.startsWith("Kota ")) cleanTitle = cleanTitle.substring(5);
        if (cleanTitle.startsWith("Kabupaten ")) cleanTitle = cleanTitle.substring(10);
        cleanTitle = cleanTitle.replace(" ", "_");

        try {
            Response<WikiDtos.WikiSummaryResponse> resp = wikipediaApi.summary(cleanTitle).execute();
            if (resp.isSuccessful() && resp.body() != null) {
                WikiDtos.WikiSummaryResponse body = resp.body();
                String photo = body.thumbnail != null && body.thumbnail.source != null
                        ? body.thumbnail.source
                        : (body.originalImage != null ? body.originalImage.source : null);
                if (photo != null) {
                    DestinationMedia media = new DestinationMedia(photo, body.description);
                    mediaCache.put(cacheKey, media);
                    return media;
                }
            }
        } catch (Exception ignored) {
        }

        if (lat != null && lng != null) {
            for (NearbyLandmark landmark : fetchNearbyLandmarks(lat, lng)) {
                if (landmark.thumbnailUrl != null) {
                    DestinationMedia media = new DestinationMedia(landmark.thumbnailUrl, landmark.description);
                    mediaCache.put(cacheKey, media);
                    return media;
                }
            }
        }

        DestinationMedia empty = new DestinationMedia(null, null);
        mediaCache.put(cacheKey, empty);
        return empty;
    }

    @NonNull
    public List<NearbyLandmark> fetchNearbyLandmarks(double lat, double lng) {
        String key = coordKey(lat, lng);
        List<NearbyLandmark> cached = nearbyCache.get(key);
        if (cached != null) return cached;
        try {
            String coord = String.format(Locale.US, "%.5f|%.5f", lat, lng);
            Response<WikiDtos.WikiGeoResponse> resp = wikipediaApi.geosearch(
                    "query", "geosearch", coord, 10000, 8, "coordinates|pageimages|description", 480, "json"
            ).execute();
            if (resp.isSuccessful() && resp.body() != null) {
                List<NearbyLandmark> landmarks = Mappers.toNearbyLandmarks(resp.body());
                if (!landmarks.isEmpty()) {
                    nearbyCache.put(key, landmarks);
                }
                return landmarks;
            }
        } catch (Exception e) {
            Log.w(TAG, "Wikipedia geosearch failed for " + key, e);
        }
        return Collections.emptyList();
    }

    // ---------- candidate edits ----------

    public void setTags(long candidateId, @NonNull Set<String> tags) {
        candidateDao.updateTags(candidateId, Scoring.tagsToCsv(tags), System.currentTimeMillis());
    }

    public void setCrowd(long candidateId, @Nullable Integer level) {
        if (level != null && (level < 1 || level > 5)) {
            throw new IllegalArgumentException("Crowd harus 1–5.");
        }
        candidateDao.updateCrowd(candidateId, level, System.currentTimeMillis());
    }

    // ---------- budget lines ----------

    public long addBudgetItem(long candidateId, @NonNull String label, long estCost, int qty) {
        if (label.trim().isEmpty()) throw new IllegalArgumentException("Label budget wajib diisi.");
        if (estCost < 0L) throw new IllegalArgumentException("Estimasi biaya tidak boleh negatif.");
        if (qty < 1) throw new IllegalArgumentException("Qty minimal 1.");
        return budgetItemDao.insert(new BudgetItemEntity(
                candidateId,
                label.trim(),
                estCost,
                qty,
                System.currentTimeMillis()
        ));
    }

    public void updateBudgetItem(long itemId, @NonNull String label, long estCost, int qty) {
        if (label.trim().isEmpty()) throw new IllegalArgumentException("Label budget wajib diisi.");
        if (estCost < 0L) throw new IllegalArgumentException("Estimasi biaya tidak boleh negatif.");
        if (qty < 1) throw new IllegalArgumentException("Qty minimal 1.");
        BudgetItemEntity existing = budgetItemDao.getByIdOnce(itemId);
        if (existing == null) throw new IllegalArgumentException("Item budget tidak ditemukan.");
        budgetItemDao.update(new BudgetItemEntity(
                existing.id,
                existing.candidateId,
                label.trim(),
                estCost,
                qty,
                existing.uuid,
                System.currentTimeMillis(),
                1
        ));
    }

    public void deleteBudgetItem(long itemId) {
        budgetItemDao.deleteWithTombstone(itemId, System.currentTimeMillis());
    }

    public long insertFuelEstimate(long candidateId) {
        CandidateEntity candidate = candidateDao.getByIdOnce(candidateId);
        if (candidate == null) throw new IllegalArgumentException("Destinasi tidak ditemukan.");
        if (candidate.distanceM == null) {
            throw new IllegalArgumentException("Jarak dari kota asal belum tersedia — perkiraan bensin belum bisa dihitung.");
        }
        VehicleProfileEntity vehicle = vehicleProfileDao.getForUserOnce(currentUserId.getUserId());
        if (vehicle == null) {
            throw new IllegalArgumentException("Profil kendaraan belum diatur. Isi konsumsi & harga bensin di Profil dulu.");
        }
        Long amount = Scoring.fuelEstimate(candidate.distanceM, vehicle.consumptionKmpl, vehicle.fuelPricePerLiter);
        if (amount == null) {
            throw new IllegalArgumentException("Perkiraan bensin tidak bisa dihitung dari data saat ini.");
        }
        budgetItemDao.insert(new BudgetItemEntity(
                candidateId,
                "Bensin (perkiraan)",
                amount,
                1,
                System.currentTimeMillis()
        ));
        return amount;
    }

    // ---------- places ----------

    public long addPlaceManual(long candidateId, @NonNull String name, @NonNull String category, long estCost) {
        if (name.trim().isEmpty()) throw new IllegalArgumentException("Nama tempat wajib diisi.");
        if (estCost < 0L) throw new IllegalArgumentException("Estimasi biaya tidak boleh negatif.");
        return placeDao.insert(new PlaceEntity(
                candidateId,
                name.trim(),
                category.trim(),
                null,
                null,
                null,
                estCost,
                DbConstants.PLACE_SOURCE_MANUAL,
                System.currentTimeMillis()
        ));
    }

    public long addPlaceFromSearch(long candidateId, @NonNull PlaceSearchItem item, @NonNull String category, long estCost) {
        if (estCost < 0L) throw new IllegalArgumentException("Estimasi biaya tidak boleh negatif.");
        String resolvedCat = category.trim();
        if (resolvedCat.isEmpty()) {
            resolvedCat = !item.suggestedTags.isEmpty() ? item.suggestedTags.iterator().next() : item.typeLabel;
        }
        String sub = item.subtitle();
        String addr = item.address != null ? item.address : (sub.isEmpty() ? null : sub);
        return placeDao.insert(new PlaceEntity(
                candidateId,
                item.name.trim(),
                resolvedCat,
                addr,
                item.lat,
                item.lng,
                estCost,
                DbConstants.PLACE_SOURCE_NOMINATIM,
                System.currentTimeMillis()
        ));
    }

    public long addPlaceFromLandmark(long candidateId, @NonNull NearbyLandmark landmark, long estCost) {
        return placeDao.insert(new PlaceEntity(
                candidateId,
                landmark.title.trim(),
                "museum/budaya",
                landmark.description,
                landmark.lat,
                landmark.lng,
                estCost,
                DbConstants.PLACE_SOURCE_NOMINATIM,
                System.currentTimeMillis()
        ));
    }

    public void deletePlace(long placeId) {
        placeDao.deleteWithTombstone(placeId, System.currentTimeMillis());
    }

    @NonNull
    public List<NominatimResult> searchNamedPlaces(@NonNull String query) throws IOException {
        String trimmed = query.trim();
        if (trimmed.isEmpty()) return Collections.emptyList();
        Response<List<NominatimResult>> resp = nominatimApi.search(trimmed, "jsonv2", 5, 1, "id").execute();
        if (!resp.isSuccessful()) throw new HttpException(resp);
        List<NominatimResult> body = resp.body();
        if (body == null) return Collections.emptyList();
        List<NominatimResult> out = new ArrayList<>();
        for (NominatimResult r : body) {
            if (r != null && Mappers.shortName(r) != null && Mappers.coords(r) != null) {
                out.add(r);
            }
        }
        return out;
    }

    public long addPlaceFromNominatim(long candidateId, @NonNull NominatimResult result, @NonNull String category, long estCost) {
        if (estCost < 0L) throw new IllegalArgumentException("Estimasi biaya tidak boleh negatif.");
        PlaceEntity entity = Mappers.toPlaceEntity(result, candidateId, category, estCost);
        if (entity == null) throw new IllegalArgumentException("Hasil pencarian tempat tidak lengkap.");
        return placeDao.insert(entity);
    }

    // ---------- manual candidate upgrade ----------

    public void attachGeocodedCoords(long candidateId, @NonNull GeocodingDtos.GeocodingPlace place) {
        CandidateEntity existing = candidateDao.getByIdOnce(candidateId);
        if (existing == null) throw new IllegalArgumentException("Destinasi tidak ditemukan.");
        if (place.latitude == null || place.longitude == null) {
            throw new IllegalArgumentException("Hasil pencarian tidak lengkap (koordinat kosong).");
        }
        String region = Mappers.regionLabel(place);
        candidateDao.updateAttachedCoords(
                candidateId,
                place.latitude,
                place.longitude,
                region != null ? region : existing.admin1,
                DbConstants.SOURCE_API,
                System.currentTimeMillis()
        );
    }

    @NonNull
    public EnrichResult upgradeCandidate(long candidateId, @NonNull GeocodingDtos.GeocodingPlace place) {
        attachGeocodedCoords(candidateId, place);
        return enrich(candidateId);
    }

    // ---------- decision ----------

    public void decide(long groupId, long candidateId, @NonNull String plannedDate) {
        String trimmed = plannedDate.trim();
        if (!Scoring.isIsoDate(trimmed)) {
            throw new IllegalArgumentException("Tanggal harus format yyyy-MM-dd.");
        }
        long now = System.currentTimeMillis();
        decisionDao.replaceDecision(new DecisionEntity(groupId, candidateId, trimmed, now, now, 1));
    }
}
