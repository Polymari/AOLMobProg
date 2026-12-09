package com.bandingjalan.app.data.repository

import android.util.Log
import com.bandingjalan.app.data.PresetDestination
import com.bandingjalan.app.data.api.NominatimApi
import com.bandingjalan.app.data.api.OpenMeteoApi
import com.bandingjalan.app.data.api.OpenMeteoForecastApi
import com.bandingjalan.app.data.api.OsrmApi
import com.bandingjalan.app.data.api.dto.GeocodingPlace
import com.bandingjalan.app.data.api.dto.NominatimResult
import com.bandingjalan.app.data.db.BudgetItemDao
import com.bandingjalan.app.data.db.BudgetItemEntity
import com.bandingjalan.app.data.db.CandidateDao
import com.bandingjalan.app.data.db.CandidateEntity
import com.bandingjalan.app.data.db.DecisionDao
import com.bandingjalan.app.data.db.DecisionEntity
import com.bandingjalan.app.data.db.HomeOriginDao
import com.bandingjalan.app.data.db.VehicleProfileDao
import com.bandingjalan.app.data.db.VehicleProfileEntity
import com.bandingjalan.app.data.db.PLACE_SOURCE_MANUAL
import com.bandingjalan.app.data.db.PlaceDao
import com.bandingjalan.app.data.db.PlaceEntity
import com.bandingjalan.app.data.db.SOURCE_API
import com.bandingjalan.app.data.db.SOURCE_MANUAL
import com.bandingjalan.app.data.db.SOURCE_PRESET
import com.bandingjalan.app.data.db.WeatherSnapshotDao
import com.bandingjalan.app.domain.fuelEstimate
import com.bandingjalan.app.domain.isIsoDate
import com.bandingjalan.app.domain.tagsToCsv
import kotlinx.coroutines.flow.Flow

/** Outcome of an enrichment pass, so the UI can offer a retry per leg (FR-05). */
data class EnrichResult(
    val hasCoordinates: Boolean,
    val distanceOk: Boolean,
    val weatherOk: Boolean,
    val homeOriginSet: Boolean,
)

/**
 * Candidates, budget lines, places, weather snapshots, and decisions.
 *
 * Data provenance (TechSpec §8): the API shell (name/region/coords) comes
 * from Open-Meteo geocoding or the preset seed list; distance/duration from
 * OSRM; weather from the forecast API. Costs, tags, and crowd are always
 * the organizer's own entries — never fabricated here.
 *
 * FA-3 (FullApp spec §5): every mutation stamps `updatedAt` + `dirty = 1`;
 * deletes go through tombstone-recording DAO calls. Preference reads
 * (home origin / vehicle) are scoped by [currentUserId]; group-scoped
 * reads are enforced at the TripGroupRepository layer (D-FA5).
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
) {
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

    /** All decisions across groups (History FA-FR-05 + Dashboard recent decisions). */
    fun observeAllDecisions(): Flow<List<DecisionEntity>> =
        decisionDao.observeAll()

    suspend fun candidateOnce(candidateId: Long): CandidateEntity? = candidateDao.getByIdOnce(candidateId)

    suspend fun candidatesOnce(groupId: Long): List<CandidateEntity> = candidateDao.getForGroupOnce(groupId)

    suspend fun placesOnce(candidateId: Long): List<PlaceEntity> = placeDao.getForCandidateOnce(candidateId)

    suspend fun budgetItemsOnce(candidateId: Long): List<BudgetItemEntity> =
        budgetItemDao.getForCandidateOnce(candidateId)

    suspend fun weatherOnce(candidateId: Long): List<com.bandingjalan.app.data.db.WeatherSnapshotEntity> =
        weatherSnapshotDao.getForCandidateOnce(candidateId)

    suspend fun budgetSumOnce(candidateId: Long): Long = budgetItemDao.costSumOnce(candidateId)

    suspend fun placeSumOnce(candidateId: Long): Long = placeDao.costSumOnce(candidateId)

    suspend fun decisionOnce(groupId: Long): DecisionEntity? = decisionDao.getForGroupOnce(groupId)

    fun observeVehicleProfile(): Flow<VehicleProfileEntity?> =
        vehicleProfileDao.observeForUser(currentUserId())

    // ---------- creation: the three FR-04 modes ----------

    /** Mode (a): API search shell, then auto-enrichment (FR-03 + FR-05). */
    suspend fun addFromGeocoding(groupId: Long, place: GeocodingPlace): Long {
        val shell = place.toCandidateShell(groupId, System.currentTimeMillis())
            ?: throw IllegalArgumentException("Hasil pencarian tidak lengkap (koordinat kosong).")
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

    /** Mode (b) convenience overload used by the preset tap-to-add UI. */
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

    // ---------- search & enrichment ----------

    suspend fun searchDestinations(query: String): List<GeocodingPlace> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return emptyList() // FR-03: empty query = no call
        val response = geocodingApi.search(name = trimmed, count = 5, language = "id")
        return response.results.orEmpty().filter {
            !it.name.isNullOrBlank() && it.latitude != null && it.longitude != null
        }
    }

    /**
     * FR-05: fetch OSRM distance/duration (when a home origin exists) and a
     * 4-day weather snapshot, storing both with fetch timestamps. Each leg
     * fails independently — a network error leaves the candidate usable
     * with "—" values and a retry affordance, never a crash (FR-12).
     */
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
                val route = osrmApi.route(coords).firstRouteDistanceDuration()
                if (route != null) {
                    candidateDao.updateDistanceDuration(
                        candidateId, route.first, route.second, System.currentTimeMillis(),
                    )
                    distanceOk = true
                } else {
                    Log.w(TAG, "OSRM returned no route for candidate $candidateId")
                }
            } catch (e: Exception) {
                Log.w(TAG, "OSRM enrichment failed for candidate $candidateId", e)
            }
        }

        try {
            val fetchedAt = System.currentTimeMillis()
            val snapshots = forecastApi.forecast(lat, lng).toSnapshots(candidateId, fetchedAt)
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

    /** Manual weather refresh (FR-17 groundwork; reused by the detail retry button). */
    suspend fun refreshWeather(candidateId: Long): Boolean {
        val candidate = candidateDao.getByIdOnce(candidateId) ?: return false
        val lat = candidate.lat ?: return false
        val lng = candidate.lng ?: return false
        return try {
            val snapshots = forecastApi.forecast(lat, lng)
                .toSnapshots(candidateId, System.currentTimeMillis())
            if (snapshots.isNotEmpty()) weatherSnapshotDao.upsertAll(snapshots)
            snapshots.isNotEmpty()
        } catch (e: Exception) {
            Log.w(TAG, "Weather refresh failed for candidate $candidateId", e)
            false // old snapshots + timestamp stay untouched (FR-17)
        }
    }

    // ---------- candidate edits (FR-09, FR-13) ----------

    suspend fun setTags(candidateId: Long, tags: Set<String>) {
        candidateDao.updateTags(candidateId, tagsToCsv(tags), System.currentTimeMillis())
    }

    suspend fun setCrowd(candidateId: Long, level: Int?) {
        require(level == null || level in 1..5) { "Crowd harus 1–5." }
        candidateDao.updateCrowd(candidateId, level, System.currentTimeMillis())
    }

    suspend fun setNote(candidateId: Long, note: String) {
        candidateDao.updateNote(candidateId, note, System.currentTimeMillis())
    }

    suspend fun deleteCandidate(candidateId: Long) {
        candidateDao.deleteWithTombstones(candidateId, System.currentTimeMillis())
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

    /**
     * FR-07: insert one editable "Bensin (perkiraan)" line on explicit tap —
     * never automatic. Throws with a user-facing reason when distance or the
     * vehicle profile is missing. Returns the inserted amount (Rp).
     */
    suspend fun insertFuelEstimate(candidateId: Long): Long {
        val candidate = candidateDao.getByIdOnce(candidateId)
            ?: throw IllegalArgumentException("Destinasi tidak ditemukan.")
        if (candidate.distanceM == null) {
            throw IllegalArgumentException("Jarak dari kota asal belum tersedia — perkiraan bensin belum bisa dihitung.")
        }
        val vehicle = vehicleProfileDao.getForUserOnce(currentUserId())
            ?: throw IllegalArgumentException("Profil kendaraan belum diatur. Isi konsumsi & harga bensin di Beranda dulu.")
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

    // ---------- places (FR-08a manual) ----------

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

    suspend fun deletePlace(placeId: Long) {
        placeDao.deleteWithTombstone(placeId, System.currentTimeMillis())
    }

    // ---------- places (FR-08b Nominatim named lookup) ----------

    /** Specific-name search only; blank query = no call (mirrors FR-03 rule). */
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

    /**
     * Attach geocoded coordinates to an existing (manual) candidate without
     * losing entered lines/places/tags/crowd. Name stays the organizer's;
     * admin1 fills in from the pick; source becomes API. DB-only (testable).
     */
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

    /** FR-15 full upgrade: attach coordinates, then enrich distance + weather. */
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
