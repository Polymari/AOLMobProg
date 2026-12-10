package com.bandingjalan.app.data.sync

import android.content.Context
import android.util.Log
import com.bandingjalan.app.data.db.BandingJalanDatabase
import com.bandingjalan.app.data.db.BudgetItemEntity
import com.bandingjalan.app.data.db.CandidateEntity
import com.bandingjalan.app.data.db.DecisionEntity
import com.bandingjalan.app.data.db.HomeOriginEntity
import com.bandingjalan.app.data.db.PLACE_SOURCE_MANUAL
import com.bandingjalan.app.data.db.PlaceEntity
import com.bandingjalan.app.data.db.TombstoneEntity
import com.bandingjalan.app.data.db.TripGroupEntity
import com.bandingjalan.app.data.db.VehicleProfileEntity
import com.bandingjalan.app.data.db.WeatherSnapshotEntity
import com.bandingjalan.app.data.sync.SyncMappers.pDouble
import com.bandingjalan.app.data.sync.SyncMappers.pEpoch
import com.bandingjalan.app.data.sync.SyncMappers.pInt
import com.bandingjalan.app.data.sync.SyncMappers.pLong
import com.bandingjalan.app.data.sync.SyncMappers.pStr
import kotlinx.coroutines.CancellationException

data class SyncRunResult(
    val ok: Boolean,
    val pushed: Int = 0,
    val applied: Int = 0,
    val message: String = "",
)

/**
 * FA-3 live wiring (FullApp spec §5.3/§5.4): gathers Room rows as
 * [SyncRecord]s, runs one [SyncEngine] pass against the remote, applies
 * remote winners back into Room (parents before children, FK uuids
 * resolved to local ids), clears dirty flags for accepted pushes, and
 * pushes local tombstones. Any failure leaves dirty flags untouched and
 * returns a pending result — sync never blocks or dialogs on the UI path.
 */
class RoomSyncRunner(
    context: Context,
    private val database: BandingJalanDatabase,
    private val remote: RemoteDataSource,
    private val engine: SyncEngine = SyncEngine(remote),
) {
    private val prefs = context.applicationContext.getSharedPreferences("sync_state", Context.MODE_PRIVATE)

    private fun lastPullKey(userId: String) = "last_pull_$userId"

    suspend fun syncNow(userId: String): SyncRunResult {
        if (userId.isBlank()) return SyncRunResult(false, message = "Belum masuk.")
        return try {
            val (local, tombstoneEntities) = gatherLocal(userId)
            val tombstoneRecords = tombstoneEntities.map {
                SyncRecord(it.entityTable, it.uuid, it.deletedAt, dirty = true, deleted = true)
            }
            val lastPull = prefs.getLong(lastPullKey(userId), 0L)
            val outcome = engine.syncOnce(userId, local, tombstoneRecords, lastPull)
            val applied = applyRemoteRecords(outcome.plan.apply, userId)
            clearDirtyForPushed(outcome.pushedClean, userId)
            pushTombstones(userId, tombstoneEntities)
            prefs.edit().putLong(lastPullKey(userId), outcome.newLastPullAt).apply()
            SyncRunResult(
                ok = true,
                pushed = outcome.acceptedPushes,
                applied = applied,
                message = "Sinkronisasi selesai.",
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "syncNow gagal untuk user: ${e.message}")
            SyncRunResult(false, message = "Sinkronisasi tertunda — coba lagi nanti.")
        }
    }

    private suspend fun gatherLocal(userId: String): Pair<List<SyncRecord>, List<TombstoneEntity>> {
        val groups = database.tripGroupDao().getAllForUserOnce(userId)
        val groupUuidById = groups.filter { it.uuid.isNotBlank() }.associate { it.id to it.uuid }
        val candidates = database.candidateDao().getForUserOnce(userId)
        val candidateUuidById = candidates.filter { it.uuid.isNotBlank() }.associate { it.id to it.uuid }

        val records = mutableListOf<SyncRecord>()
        for (g in groups) if (g.uuid.isNotBlank()) records += SyncMappers.groupRecord(g)
        for (c in candidates) {
            val gu = groupUuidById[c.groupId] ?: continue
            if (c.uuid.isNotBlank()) records += SyncMappers.candidateRecord(c, gu)
        }
        for (p in database.placeDao().getForUserOnce(userId)) {
            val cu = candidateUuidById[p.candidateId] ?: continue
            if (p.uuid.isNotBlank()) records += SyncMappers.placeRecord(p, cu)
        }
        for (b in database.budgetItemDao().getForUserOnce(userId)) {
            val cu = candidateUuidById[b.candidateId] ?: continue
            if (b.uuid.isNotBlank()) records += SyncMappers.budgetRecord(b, cu)
        }
        for (w in database.weatherSnapshotDao().getForUserOnce(userId)) {
            val cu = candidateUuidById[w.candidateId] ?: continue
            records += SyncMappers.weatherRecord(w, cu)
        }
        for (d in database.decisionDao().getAllForUserOnce(userId)) {
            val gu = groupUuidById[d.groupId] ?: continue
            val cu = candidateUuidById[d.candidateId] ?: continue
            records += SyncMappers.decisionRecord(d, gu, cu)
        }
        database.homeOriginDao().getForUserOnce(userId)?.let {
            if (it.userId.isNotBlank()) records += SyncMappers.homeRecord(it)
        }
        database.vehicleProfileDao().getForUserOnce(userId)?.let {
            if (it.userId.isNotBlank()) records += SyncMappers.vehicleRecord(it)
        }
        val tombstones = database.tombstoneDao().getAllOnce().filter { it.uuid.isNotBlank() }
        return records to tombstones
    }

    /** Push local tombstones, then prune them locally once the cloud has them. */
    private suspend fun pushTombstones(userId: String, tombstones: List<TombstoneEntity>) {
        if (tombstones.isEmpty()) return
        try {
            remote.push(userId, tombstones.map { SyncMappers.tombstoneRecord(it) })
            for (t in tombstones) database.tombstoneDao().deleteByUuid(t.uuid, t.entityTable)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "pushTombstones gagal (akan dicoba lagi): ${e.message}")
        }
    }

    private suspend fun clearDirtyForPushed(records: List<SyncRecord>, userId: String) {
        for (record in records) {
            try {
                when (record.table) {
                    "trip_group" -> database.tripGroupDao().clearDirtyByUuid(record.uuid)
                    "candidate" -> database.candidateDao().clearDirtyByUuid(record.uuid)
                    "place" -> database.placeDao().clearDirtyByUuid(record.uuid)
                    "budget_item" -> database.budgetItemDao().clearDirtyByUuid(record.uuid)
                    "home_origin" -> database.homeOriginDao().clearDirtyForUser(userId)
                    "vehicle_profile" -> database.vehicleProfileDao().clearDirtyForUser(userId)
                    "weather_snapshot" -> {
                        val p = SyncMappers.parsePayload(record)
                        val candidate = p.pStr("candidate_uuid")?.let { database.candidateDao().getByUuidOnce(it) }
                        val date = p.pStr("date")
                        if (candidate != null && date != null) {
                            database.weatherSnapshotDao().clearDirty(candidate.id, date)
                        }
                    }
                    "decision" -> {
                        database.tripGroupDao().getByUuidOnce(record.uuid)?.let {
                            database.decisionDao().clearDirtyForGroup(it.id)
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "clearDirty ${record.key} gagal: ${e.message}")
            }
        }
    }

    /**
     * Applies remote winners into Room: deletes first (children before
     * parents), then upserts parents-first resolving uuid FKs to local ids.
     * Rows whose parent can't be resolved are skipped (they arrive with
     * their parent in a full pull; logged, never half-written).
     */
    suspend fun applyRemoteRecords(records: List<SyncRecord>, userId: String): Int {
        var applied = 0
        val deletes = records.filter { it.deleted }.sortedByDescending { SyncMappers.applyRank(it.table) }
        for (record in deletes) {
            try {
                if (applyDelete(record)) applied++
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "applyDelete ${record.key} gagal: ${e.message}")
            }
        }
        val upserts = records.filter { !it.deleted }.sortedBy { SyncMappers.applyRank(it.table) }
        for (record in upserts) {
            try {
                if (applyUpsert(record, userId)) applied++
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "applyUpsert ${record.key} gagal: ${e.message}")
            }
        }
        return applied
    }

    private suspend fun applyDelete(record: SyncRecord): Boolean {
        when (record.table) {
            "trip_group" -> database.tripGroupDao().deleteByUuid(record.uuid)
            "candidate" -> database.candidateDao().deleteByUuid(record.uuid)
            "place" -> database.placeDao().deleteByUuid(record.uuid)
            "budget_item" -> database.budgetItemDao().deleteByUuid(record.uuid)
            "weather_snapshot" -> {
                val p = SyncMappers.parsePayload(record)
                val candidate = p.pStr("candidate_uuid")?.let { database.candidateDao().getByUuidOnce(it) }
                val date = p.pStr("date")
                if (candidate != null && date != null) {
                    database.weatherSnapshotDao().deleteForCandidateDate(candidate.id, date)
                }
            }
            "decision" -> {
                database.tripGroupDao().getByUuidOnce(record.uuid)?.let {
                    database.decisionDao().deleteForGroup(it.id)
                }
            }
            else -> return false
        }
        // Remember the delete locally so an older remote row can't resurrect it.
        if (record.table in setOf("trip_group", "candidate", "place", "budget_item") && record.uuid.isNotBlank()) {
            database.tombstoneDao().insertAll(
                listOf(TombstoneEntity(record.uuid, record.table, record.updatedAt)),
            )
        }
        return true
    }

    private suspend fun applyUpsert(record: SyncRecord, userId: String): Boolean {
        val p = SyncMappers.parsePayload(record)
        return when (record.table) {
            "trip_group" -> {
                val existing = database.tripGroupDao().getByUuidOnce(record.uuid)
                val entity = TripGroupEntity(
                    id = existing?.id ?: 0L,
                    name = p.pStr("name") ?: existing?.name ?: return false,
                    peopleCount = p.pInt("people_count") ?: existing?.peopleCount ?: 1,
                    totalBudget = p.pLong("total_budget") ?: existing?.totalBudget ?: 0L,
                    activityTags = p.pStr("activity_tags") ?: "",
                    createdAt = p.pEpoch("created_at") ?: existing?.createdAt ?: record.updatedAt,
                    uuid = record.uuid,
                    userId = userId,
                    updatedAt = record.updatedAt,
                    dirty = 0,
                )
                if (existing != null) database.tripGroupDao().update(entity) else database.tripGroupDao().insert(entity)
                true
            }
            "candidate" -> {
                val groupUuid = p.pStr("group_uuid") ?: return false
                val group = database.tripGroupDao().getByUuidOnce(groupUuid) ?: return false
                val existing = database.candidateDao().getByUuidOnce(record.uuid)
                val entity = CandidateEntity(
                    id = existing?.id ?: 0L,
                    groupId = group.id,
                    source = p.pStr("source") ?: existing?.source ?: "API",
                    name = p.pStr("name") ?: existing?.name ?: return false,
                    admin1 = p.pStr("admin1"),
                    lat = p.pDouble("lat"),
                    lng = p.pDouble("lng"),
                    distanceM = p.pDouble("distance_m"),
                    durationS = p.pDouble("duration_s"),
                    activityTags = p.pStr("tags") ?: "",
                    expectedCrowd = p.pInt("expected_crowd"),
                    note = p.pStr("note") ?: "",
                    createdAt = existing?.createdAt ?: record.updatedAt,
                    uuid = record.uuid,
                    updatedAt = record.updatedAt,
                    dirty = 0,
                )
                if (existing != null) database.candidateDao().update(entity) else database.candidateDao().insert(entity)
                true
            }
            "place" -> {
                val candidate = resolveCandidate(p) ?: return false
                val existing = database.placeDao().getByUuidOnce(record.uuid)
                val entity = PlaceEntity(
                    id = existing?.id ?: 0L,
                    candidateId = candidate.id,
                    name = p.pStr("name") ?: existing?.name ?: return false,
                    category = p.pStr("category") ?: "",
                    address = p.pStr("address"),
                    lat = p.pDouble("lat"),
                    lng = p.pDouble("lng"),
                    estCost = p.pLong("est_cost") ?: 0L,
                    source = p.pStr("source") ?: PLACE_SOURCE_MANUAL,
                    note = existing?.note ?: "",
                    uuid = record.uuid,
                    updatedAt = record.updatedAt,
                    dirty = 0,
                )
                if (existing != null) database.placeDao().update(entity) else database.placeDao().insert(entity)
                true
            }
            "budget_item" -> {
                val candidate = resolveCandidate(p) ?: return false
                val existing = database.budgetItemDao().getByUuidOnce(record.uuid)
                val entity = BudgetItemEntity(
                    id = existing?.id ?: 0L,
                    candidateId = candidate.id,
                    label = p.pStr("label") ?: existing?.label ?: return false,
                    estCost = p.pLong("est_cost") ?: 0L,
                    qty = p.pInt("qty") ?: 1,
                    uuid = record.uuid,
                    updatedAt = record.updatedAt,
                    dirty = 0,
                )
                if (existing != null) database.budgetItemDao().update(entity) else database.budgetItemDao().insert(entity)
                true
            }
            "weather_snapshot" -> {
                val candidate = resolveCandidate(p) ?: return false
                val date = p.pStr("date") ?: return false
                val existing = database.weatherSnapshotDao().getForCandidateOnce(candidate.id)
                    .firstOrNull { it.date == date }
                database.weatherSnapshotDao().upsertAll(
                    listOf(
                        WeatherSnapshotEntity(
                            id = existing?.id ?: 0L,
                            candidateId = candidate.id,
                            date = date,
                            tempMin = p.pDouble("temp_min"),
                            tempMax = p.pDouble("temp_max"),
                            precipProb = p.pInt("precip_prob"),
                            weatherCode = p.pInt("weather_code"),
                            fetchedAt = p.pEpoch("fetched_at") ?: record.updatedAt,
                            updatedAt = record.updatedAt,
                            dirty = 0,
                        ),
                    ),
                )
                true
            }
            "decision" -> {
                val group = database.tripGroupDao().getByUuidOnce(record.uuid) ?: return false
                val candidate = resolveCandidate(p) ?: return false
                val date = p.pStr("date") ?: return false
                database.decisionDao().replaceDecision(
                    DecisionEntity(
                        groupId = group.id,
                        candidateId = candidate.id,
                        plannedDate = date,
                        createdAt = p.pEpoch("created_at") ?: record.updatedAt,
                        updatedAt = record.updatedAt,
                        dirty = 0,
                    ),
                )
                true
            }
            "home_origin" -> {
                val existing = database.homeOriginDao().getForUserOnce(userId)
                database.homeOriginDao().upsert(
                    HomeOriginEntity(
                        id = existing?.id ?: 0L,
                        name = p.pStr("name") ?: existing?.name ?: return false,
                        admin1 = p.pStr("admin1"),
                        lat = p.pDouble("lat") ?: existing?.lat ?: return false,
                        lng = p.pDouble("lng") ?: existing?.lng ?: return false,
                        userId = userId,
                        updatedAt = record.updatedAt,
                        dirty = 0,
                    ),
                )
                true
            }
            "vehicle_profile" -> {
                val existing = database.vehicleProfileDao().getForUserOnce(userId)
                database.vehicleProfileDao().upsert(
                    VehicleProfileEntity(
                        id = existing?.id ?: 0L,
                        consumptionKmpl = p.pDouble("consumption_kmpl") ?: existing?.consumptionKmpl ?: return false,
                        fuelPricePerLiter = p.pLong("fuel_price_per_liter") ?: existing?.fuelPricePerLiter ?: return false,
                        userId = userId,
                        updatedAt = record.updatedAt,
                        dirty = 0,
                    ),
                )
                true
            }
            else -> false
        }
    }

    private suspend fun resolveCandidate(payload: Map<String, Any?>): CandidateEntity? =
        payload.pStr("candidate_uuid")?.let { database.candidateDao().getByUuidOnce(it) }

    private companion object {
        const val TAG = "BandingJalanSync"
    }
}
