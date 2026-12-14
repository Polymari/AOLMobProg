package com.bandingjalan.app.data.repository

import android.util.Log
import com.bandingjalan.app.data.PresetDestination
import com.bandingjalan.app.data.api.ApiClients
import com.bandingjalan.app.data.api.NominatimApi
import com.bandingjalan.app.data.api.OpenMeteoApi
import com.bandingjalan.app.data.api.OpenMeteoForecastApi
import com.bandingjalan.app.data.api.OsrmApi
import com.bandingjalan.app.data.api.PhotonApi
import com.bandingjalan.app.data.api.WikipediaApi
import com.bandingjalan.app.data.api.dto.GeocodingPlace
import com.bandingjalan.app.data.api.dto.NominatimResult
import com.bandingjalan.app.data.db.BudgetItemDao
import com.bandingjalan.app.data.db.BudgetItemEntity
import com.bandingjalan.app.data.db.CandidateDao
import com.bandingjalan.app.data.db.CandidateEntity
import com.bandingjalan.app.data.db.DecisionDao
import com.bandingjalan.app.data.db.DecisionEntity
import com.bandingjalan.app.data.db.HomeOriginDao
import com.bandingjalan.app.data.db.HomeOriginEntity
import com.bandingjalan.app.data.db.PLACE_SOURCE_MANUAL
import com.bandingjalan.app.data.db.PLACE_SOURCE_NOMINATIM
import com.bandingjalan.app.data.db.PlaceDao
import com.bandingjalan.app.data.db.PlaceEntity
import com.bandingjalan.app.data.db.SOURCE_API
import com.bandingjalan.app.data.db.SOURCE_MANUAL
import com.bandingjalan.app.data.db.SOURCE_PRESET
import com.bandingjalan.app.data.db.VehicleProfileDao
import com.bandingjalan.app.data.db.VehicleProfileEntity
import com.bandingjalan.app.data.db.WeatherSnapshotDao
import com.bandingjalan.app.domain.fuelEstimate
import com.bandingjalan.app.domain.isIsoDate
import com.bandingjalan.app.domain.tagsToCsv
import kotlinx.coroutines.flow.Flow
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/** Outcome of an enrichment pass, so the UI can offer a retry per leg (FR-05). */
data class EnrichResult(
    val hasCoordinates: Boolean,
    val distanceOk: Boolean,
    val weatherOk: Boolean,
    val homeOriginSet: Boolean,
)

/**
 * Candidates, budget lines, places, live/cached weather, OSRM routes,
 * Wikipedia media/nearby discovery, and decisions.
 */
class CandidateRepository(
    private val candidateDao: CandidateDao,
    private val placeDao: PlaceDao,
    private val budgetItemDao: BudgetItemDao,
    private val weatherSnapshotDao: WeatherSnapshotDao,
    private val decisionDao: DecisionDao,
    private val homeOriginDao: HomeOriginDao,
    private val vehicleProfileDao: VehicleProfileDao,
    private val geocodingApi: OpenMeteoApi,
    private val forecastApi: OpenMeteoForecastApi,
    private val osrmApi: OsrmApi,
    private val nominatimApi: NominatimApi,
    private val currentUserId: () -> String = { "" },
    private val photonApi: PhotonApi = ApiClients.photon,
    private val wikipediaApi: WikipediaApi = ApiClients.wikipediaId,
) {
    private val liveWeatherCache = ConcurrentHashMap<String, LiveWeatherBundle>()
    private val routeGeometryCache = ConcurrentHashMap<String, List<Pair<Double, Double>>>()
    private val mediaCache = ConcurrentHashMap<String, DestinationMedia>()
    private val nearbyCache = ConcurrentHashMap<String, List<NearbyLandmark>>()

    private fun coordKey(lat: Double, lng: Double): String =
        String.format(Locale.US, "%.3f,%.3f", lat, lng)

    // ---------- reads ----------

    fun observeCandidates(groupId: Long): Flow<List<CandidateEntity>> =
        candidateDao.observeForGroup(groupId)

    fun observeCandidate(candidateId: Long): Flow<CandidateEntity?> =
        candidateDao.observeById(candidateId)

    fun observePlaces(candidateId: Long): Flow<List<PlaceEntity>> =
        placeDao.observeForCandidate(candidateId)

    fun observeBudgetItems(candidateId: Long): Flow<List<BudgetItemEntity>> =
        budgetItemDao.observeForCandidate(candidateId)

    fun observeWeather(candidateId: Long): Flow<List<com.bandingjalan.app.data.db.WeatherSnapshotEntity>> =
        weatherSnapshotDao.observeForCandidate(candidateId)

    fun observeDecision(groupId: Long): Flow<DecisionEntity?> =
        decisionDao.observeForGroup(groupId)

    fun observeAllDecisions(): Flow<List<DecisionEntity>> =
        decisionDao.observeAll()

    fun observeHomeOrigin(): Flow<HomeOriginEntity?> =
        homeOriginDao.observeForUser(currentUserId())

    suspend fun candidateOnce(candidateId: Long): CandidateEntity? = candidateDao.getByIdOnce(candidateId)

    suspend fun candidatesOnce(groupId: Long): List<CandidateEntity> = candidateDao.getForGroupOnce(groupId)

    suspend fun placesOnce(candidateId: Long): List<PlaceEntity> = placeDao.getForCandidateOnce(candidateId)

    suspend fun budgetItemsOnce(candidateId: Long): List<BudgetItemEntity> =
        budgetItemDao.getForCandidateOnce(candidateId)

    suspend fun weatherOnce(candidateId: Long): List<com.bandingjalan.app.data.db.WeatherSnapshotEntity> =
        weatherSnapshotDao.getForCandidateOnce(candidateId)

    suspend fun budgetSumOnce(candidateId: Long): Long = budgetItemDao.costSumOnce(candidateId)

    suspend fun placeSumOnce(candidateId: Long): Long = placeDao.costSumOnce(candidateId)

    fun observeVehicleProfile(): Flow<VehicleProfileEntity?> =
        vehicleProfileDao.observeForUser(currentUserId())

    // ---------- creation ----------

    /** Mode (a): API search shell (GeocodingPlace), then auto-enrichment (FR-03 + FR-05). */
    suspend fun addFromGeocoding(groupId: Long, place: GeocodingPlace): Long {
        val shell = place.toCandidateShell(groupId, System.currentTimeMillis())
            ?: throw IllegalArgumentException("Hasil pencarian tidak lengkap (koordinat kosong).")
        val id = candidateDao.insert(shell)
        enrich(id)
        return id
    }

    /** Mode (a2): Universal place/POI/city/map-pin add via PlaceSearchItem. */
    suspend fun addFromPlaceSearch(groupId: Long, item: PlaceSearchItem): Long {
        val shell = item.toCandidateShell(groupId, System.currentTimeMillis())
        val id = candidateDao.insert(shell)
        enrich(id)
        return id
    }

    /** Mode (b): curated preset copy; distance computed from home at add time (FR-14). */
    suspend fun addFromPreset(
        groupId: Long,
        name: String,
        admin1: String,
        lat: Double,
        lng: Double,
        tags: Set<String>,
    ): Long {
        val now = System.currentTimeMillis()
        val id = candidateDao.insert(
            CandidateEntity(
                groupId = groupId,
                source = SOURCE_PRESET,
                name = name,
                admin1 = admin1,
                lat = lat,
                lng = lng,
                activityTags = tagsToCsv(tags),
                createdAt = now,
                updatedAt = now,
                dirty = 1,
            ),
        )
        enrich(id)
        return id
    }

    suspend fun addFromPreset(groupId: Long, preset: PresetDestination): Long =
        addFromPreset(groupId, preset.name, preset.admin1, preset.lat, preset.lng, preset.tags)

    /** Mode (c): manual name-only fallback — no fake coordinates, UI shows "—" (FR-04). */
    suspend fun addManual(groupId: Long, name: String): Long {
        require(name.isNotBlank()) { "Nama destinasi wajib diisi." }
        val now = System.currentTimeMillis()
        return candidateDao.insert(
            CandidateEntity(
                groupId = groupId,
                source = SOURCE_MANUAL,
                name = name.trim(),
                createdAt = now,
                updatedAt = now,
                dirty = 1,
            ),
        )
    }

    // ---------- universal search (Photon + Open-Meteo fallback) ----------

    suspend fun searchDestinations(query: String): List<GeocodingPlace> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return emptyList()
        val response = geocodingApi.search(name = trimmed, count = 5, language = "id")
        return response.results.orEmpty().filter {
            !it.name.isNullOrBlank() && it.latitude != null && it.longitude != null
        }
    }

    /**
     * Universal search returning cities, cafes, beaches, parks, theme parks,
     * malls, and landmarks via Photon (biased near [biasLat]/[biasLng], the
     * user's home origin, or Java/Indonesia center), falling back to Open-Meteo.
     */
    suspend fun searchUniversalPlaces(
        query: String,
        biasLat: Double? = null,
        biasLng: Double? = null,
    ): List<PlaceSearchItem> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return emptyList()
        val home = if (biasLat == null || biasLng == null) {
            homeOriginDao.getForUserOnce(currentUserId())
        } else {
            null
        }
        val lat = biasLat ?: home?.lat ?: -6.2
        val lng = biasLng ?: home?.lng ?: 106.8

        val photonResults = runCatching {
            photonApi.search(query = trimmed, limit = 8, lat = lat, lon = lng)
                .features.orEmpty()
                .mapNotNull { it.toPlaceSearchItem() }
                .distinctBy { "${it.name.lowercase()}|${coordKey(it.lat, it.lng)}" }
        }.onFailure {
            Log.w(TAG, "Photon search failed for '$trimmed', falling back to Open-Meteo", it)
        }.getOrDefault(emptyList())

        if (photonResults.isNotEmpty()) return photonResults
        return searchDestinations(trimmed).mapNotNull { it.toPlaceSearchItem() }
    }

    suspend fun reverseGeocode(lat: Double, lng: Double): PlaceSearchItem {
        val resolved = runCatching {
            photonApi.reverse(lat = lat, lon = lng, limit = 1)
                .features.orEmpty()
                .firstOrNull()
                ?.toPlaceSearchItem()
        }.getOrNull()
        return resolved?.copy(lat = lat, lng = lng) ?: PlaceSearchItem(
            name = "Titik (${"%.4f, %.4f".format(lat, lng)})",
            lat = lat,
            lng = lng,
            typeLabel = "Titik Peta",
        )
    }

    // ---------- enrichment, live weather, routes, media ----------

    suspend fun enrich(candidateId: Long): EnrichResult {
        val candidate = candidateDao.getByIdOnce(candidateId)
            ?: return EnrichResult(hasCoordinates = false, distanceOk = false, weatherOk = false, homeOriginSet = false)
        val lat = candidate.lat
        val lng = candidate.lng
        if (lat == null || lng == null) {
            return EnrichResult(
                hasCoordinates = false,
                distanceOk = false,
                weatherOk = false,
                homeOriginSet = homeOriginDao.getForUserOnce(currentUserId()) != null,
            )
        }

        var distanceOk = false
        var weatherOk = false
        val home = homeOriginDao.getForUserOnce(currentUserId())

        if (home != null) {
            try {
                val coords = "${home.lng},${home.lat};$lng,$lat"
                val osrmResp = osrmApi.route(coords)
                val route = osrmResp.firstRouteDistanceDuration()
                if (route != null) {
                    candidateDao.updateDistanceDuration(
                        candidateId, route.first, route.second, System.currentTimeMillis(),
                    )
                    val geom = osrmResp.firstRouteGeometry()
                    if (geom.isNotEmpty()) {
                        routeGeometryCache["${coordKey(home.lat, home.lng)}->${coordKey(lat, lng)}"] = geom
                    }
                    distanceOk = true
                }
            } catch (e: Exception) {
                Log.w(TAG, "OSRM enrichment failed for candidate $candidateId", e)
            }
        }

        try {
            val fetchedAt = System.currentTimeMillis()
            val response = forecastApi.forecast(lat, lng)
            liveWeatherCache[coordKey(lat, lng)] = response.toLiveWeatherBundle(fetchedAt)
            val snapshots = response.toSnapshots(candidateId, fetchedAt)
            if (snapshots.isNotEmpty()) {
                weatherSnapshotDao.upsertAll(snapshots)
                weatherOk = true
            }
        } catch (e: Exception) {
            Log.w(TAG, "Weather enrichment failed for candidate $candidateId", e)
        }

        return EnrichResult(
            hasCoordinates = true,
            distanceOk = distanceOk,
            weatherOk = weatherOk,
            homeOriginSet = home != null,
        )
    }

    suspend fun refreshWeather(candidateId: Long): Boolean {
        val candidate = candidateDao.getByIdOnce(candidateId) ?: return false
        val lat = candidate.lat ?: return false
        val lng = candidate.lng ?: return false
        return try {
            val fetchedAt = System.currentTimeMillis()
            val response = forecastApi.forecast(lat, lng)
            liveWeatherCache[coordKey(lat, lng)] = response.toLiveWeatherBundle(fetchedAt)
            val snapshots = response.toSnapshots(candidateId, fetchedAt)
            if (snapshots.isNotEmpty()) weatherSnapshotDao.upsertAll(snapshots)
            snapshots.isNotEmpty()
        } catch (e: Exception) {
            Log.w(TAG, "Weather refresh failed for candidate $candidateId", e)
            false
        }
    }

    /** Fetch live current + 24h hourly weather (cached for 15 minutes; optional Room daily upsert). */
    suspend fun fetchLiveWeather(
        lat: Double,
        lng: Double,
        candidateId: Long? = null,
        forceRefresh: Boolean = false,
    ): LiveWeatherBundle? {
        val key = coordKey(lat, lng)
        val cached = liveWeatherCache[key]
        if (!forceRefresh && cached != null && (System.currentTimeMillis() - cached.fetchedAt) < 15 * 60_000L) {
            return cached
        }
        return runCatching {
            val fetchedAt = System.currentTimeMillis()
            val response = forecastApi.forecast(lat, lng)
            val bundle = response.toLiveWeatherBundle(fetchedAt)
            liveWeatherCache[key] = bundle
            if (candidateId != null) {
                val snapshots = response.toSnapshots(candidateId, fetchedAt)
                if (snapshots.isNotEmpty()) weatherSnapshotDao.upsertAll(snapshots)
            }
            bundle
        }.onFailure {
            Log.w(TAG, "Live weather fetch failed for $key", it)
        }.getOrDefault(cached)
    }

    /** Fetch OSRM driving route geometry (lat, lng pairs) between two coordinates (cached in memory). */
    suspend fun fetchRouteGeometry(
        fromLat: Double,
        fromLng: Double,
        toLat: Double,
        toLng: Double,
    ): List<Pair<Double, Double>> {
        val key = "${coordKey(fromLat, fromLng)}->${coordKey(toLat, toLng)}"
        routeGeometryCache[key]?.let { return it }
        return runCatching {
            val coords = "$fromLng,$fromLat;$toLng,$toLat"
            val geom = osrmApi.route(coords).firstRouteGeometry()
            if (geom.isNotEmpty()) routeGeometryCache[key] = geom
            geom
        }.onFailure {
            Log.w(TAG, "Route geometry fetch failed for $key", it)
        }.getOrDefault(emptyList())
    }

    /** Fetch real destination hero photo + summary from Indonesian Wikipedia (cached in memory). */
    suspend fun fetchDestinationMedia(name: String, lat: Double?, lng: Double?): DestinationMedia {
        val cacheKey = "${name.trim().lowercase()}|${lat?.let { "%.2f".format(Locale.US, it) }}"
        mediaCache[cacheKey]?.let { return it }

        val cleanTitle = name.trim()
            .removePrefix("Kota ")
            .removePrefix("Kabupaten ")
            .replace(" ", "_")

        val direct = runCatching {
            val resp = wikipediaApi.summary(cleanTitle)
            val photo = resp.thumbnail?.source ?: resp.originalImage?.source
            if (photo != null) DestinationMedia(photoUrl = photo, description = resp.description) else null
        }.getOrNull()

        if (direct != null) {
            mediaCache[cacheKey] = direct
            return direct
        }

        // Fallback: first nearby Wikipedia article with a photo
        if (lat != null && lng != null) {
            val nearbyPhoto = fetchNearbyLandmarks(lat, lng).firstOrNull { it.thumbnailUrl != null }
            if (nearbyPhoto != null) {
                val media = DestinationMedia(photoUrl = nearbyPhoto.thumbnailUrl, description = nearbyPhoto.description)
                mediaCache[cacheKey] = media
                return media
            }
        }

        val empty = DestinationMedia(photoUrl = null, description = null)
        mediaCache[cacheKey] = empty
        return empty
    }

    /** Discover nearby landmarks around (lat, lng) using Indonesian Wikipedia Geosearch. */
    suspend fun fetchNearbyLandmarks(lat: Double, lng: Double): List<NearbyLandmark> {
        val key = coordKey(lat, lng)
        nearbyCache[key]?.let { return it }
        val landmarks = runCatching {
            val coord = String.format(Locale.US, "%.5f|%.5f", lat, lng)
            wikipediaApi.geosearch(coord = coord).toNearbyLandmarks()
        }.onFailure {
            Log.w(TAG, "Wikipedia geosearch failed for $key", it)
        }.getOrDefault(emptyList())
        if (landmarks.isNotEmpty()) nearbyCache[key] = landmarks
        return landmarks
    }

    // ---------- candidate edits (FR-09, FR-13) ----------

    suspend fun setTags(candidateId: Long, tags: Set<String>) {
        candidateDao.updateTags(candidateId, tagsToCsv(tags), System.currentTimeMillis())
    }

    suspend fun setCrowd(candidateId: Long, level: Int?) {
        require(level == null || level in 1..5) { "Crowd harus 1–5." }
        candidateDao.updateCrowd(candidateId, level, System.currentTimeMillis())
    }

    // ---------- budget lines (FR-06) ----------

    suspend fun addBudgetItem(candidateId: Long, label: String, estCost: Long, qty: Int): Long {
        require(label.isNotBlank()) { "Label budget wajib diisi." }
        require(estCost >= 0) { "Estimasi biaya tidak boleh negatif." }
        require(qty >= 1) { "Qty minimal 1." }
        return budgetItemDao.insert(
            BudgetItemEntity(
                candidateId = candidateId,
                label = label.trim(),
                estCost = estCost,
                qty = qty,
                updatedAt = System.currentTimeMillis(),
                dirty = 1,
            ),
        )
    }

    suspend fun updateBudgetItem(itemId: Long, label: String, estCost: Long, qty: Int) {
        require(label.isNotBlank()) { "Label budget wajib diisi." }
        require(estCost >= 0) { "Estimasi biaya tidak boleh negatif." }
        require(qty >= 1) { "Qty minimal 1." }
        val existing = budgetItemDao.getByIdOnce(itemId)
            ?: throw IllegalArgumentException("Item budget tidak ditemukan.")
        budgetItemDao.update(
            existing.copy(
                label = label.trim(),
                estCost = estCost,
                qty = qty,
                updatedAt = System.currentTimeMillis(),
                dirty = 1,
            ),
        )
    }

    suspend fun deleteBudgetItem(itemId: Long) {
        budgetItemDao.deleteWithTombstone(itemId, System.currentTimeMillis())
    }

    suspend fun insertFuelEstimate(candidateId: Long): Long {
        val candidate = candidateDao.getByIdOnce(candidateId)
            ?: throw IllegalArgumentException("Destinasi tidak ditemukan.")
        if (candidate.distanceM == null) {
            throw IllegalArgumentException("Jarak dari kota asal belum tersedia — perkiraan bensin belum bisa dihitung.")
        }
        val vehicle = vehicleProfileDao.getForUserOnce(currentUserId())
            ?: throw IllegalArgumentException("Profil kendaraan belum diatur. Isi konsumsi & harga bensin di Profil dulu.")
        val amount = fuelEstimate(candidate.distanceM, vehicle.consumptionKmpl, vehicle.fuelPricePerLiter)
            ?: throw IllegalArgumentException("Perkiraan bensin tidak bisa dihitung dari data saat ini.")
        budgetItemDao.insert(
            BudgetItemEntity(
                candidateId = candidateId,
                label = "Bensin (perkiraan)",
                estCost = amount,
                qty = 1,
                updatedAt = System.currentTimeMillis(),
                dirty = 1,
            ),
        )
        return amount
    }

    // ---------- places (manual, Photon, Nominatim, Wikipedia Nearby, Map Pin) ----------

    suspend fun addPlaceManual(
        candidateId: Long,
        name: String,
        category: String,
        estCost: Long,
    ): Long {
        require(name.isNotBlank()) { "Nama tempat wajib diisi." }
        require(estCost >= 0) { "Estimasi biaya tidak boleh negatif." }
        return placeDao.insert(
            PlaceEntity(
                candidateId = candidateId,
                name = name.trim(),
                category = category.trim(),
                estCost = estCost,
                source = PLACE_SOURCE_MANUAL,
                updatedAt = System.currentTimeMillis(),
                dirty = 1,
            ),
        )
    }

    suspend fun addPlaceFromSearch(
        candidateId: Long,
        item: PlaceSearchItem,
        category: String,
        estCost: Long,
    ): Long {
        require(estCost >= 0) { "Estimasi biaya tidak boleh negatif." }
        val resolvedCategory = category.trim().ifBlank {
            item.suggestedTags.firstOrNull() ?: item.typeLabel
        }
        return placeDao.insert(
            PlaceEntity(
                candidateId = candidateId,
                name = item.name.trim(),
                category = resolvedCategory,
                address = item.address ?: item.subtitle().ifBlank { null },
                lat = item.lat,
                lng = item.lng,
                estCost = estCost,
                source = PLACE_SOURCE_NOMINATIM,
                updatedAt = System.currentTimeMillis(),
                dirty = 1,
            ),
        )
    }

    suspend fun addPlaceFromLandmark(
        candidateId: Long,
        landmark: NearbyLandmark,
        estCost: Long = 0L,
    ): Long {
        return placeDao.insert(
            PlaceEntity(
                candidateId = candidateId,
                name = landmark.title.trim(),
                category = "museum/budaya",
                address = landmark.description,
                lat = landmark.lat,
                lng = landmark.lng,
                estCost = estCost,
                source = PLACE_SOURCE_NOMINATIM,
                updatedAt = System.currentTimeMillis(),
                dirty = 1,
            ),
        )
    }

    suspend fun deletePlace(placeId: Long) {
        placeDao.deleteWithTombstone(placeId, System.currentTimeMillis())
    }

    suspend fun searchNamedPlaces(query: String): List<NominatimResult> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return emptyList()
        return nominatimApi.search(query = trimmed, limit = 5)
            .filter { it.shortName() != null && it.coords() != null }
    }

    suspend fun addPlaceFromNominatim(
        candidateId: Long,
        result: NominatimResult,
        category: String,
        estCost: Long,
    ): Long {
        require(estCost >= 0) { "Estimasi biaya tidak boleh negatif." }
        val entity = result.toPlaceEntity(candidateId, category, estCost)
            ?: throw IllegalArgumentException("Hasil pencarian tempat tidak lengkap.")
        return placeDao.insert(entity)
    }

    // ---------- manual candidate upgrade (FR-15) ----------

    suspend fun attachGeocodedCoords(candidateId: Long, place: GeocodingPlace) {
        val existing = candidateDao.getByIdOnce(candidateId)
            ?: throw IllegalArgumentException("Destinasi tidak ditemukan.")
        val lat = place.latitude ?: throw IllegalArgumentException("Hasil pencarian tidak lengkap (koordinat kosong).")
        val lng = place.longitude ?: throw IllegalArgumentException("Hasil pencarian tidak lengkap (koordinat kosong).")
        candidateDao.updateAttachedCoords(
            candidateId = candidateId,
            lat = lat,
            lng = lng,
            admin1 = place.regionLabel() ?: existing.admin1,
            source = SOURCE_API,
            updatedAt = System.currentTimeMillis(),
        )
    }

    suspend fun upgradeCandidate(candidateId: Long, place: GeocodingPlace): EnrichResult {
        attachGeocodedCoords(candidateId, place)
        return enrich(candidateId)
    }

    // ---------- decision (FR-10/FR-11) ----------

    suspend fun decide(groupId: Long, candidateId: Long, plannedDate: String) {
        require(isIsoDate(plannedDate.trim())) { "Tanggal harus format yyyy-MM-dd." }
        val now = System.currentTimeMillis()
        decisionDao.replaceDecision(
            DecisionEntity(
                groupId = groupId,
                candidateId = candidateId,
                plannedDate = plannedDate.trim(),
                createdAt = now,
                updatedAt = now,
                dirty = 1,
            ),
        )
    }

    private companion object {
        const val TAG = "BandingJalan"
    }
}
