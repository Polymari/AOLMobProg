package com.bandingjalan.app.data.sync

import com.bandingjalan.app.data.db.BudgetItemEntity
import com.bandingjalan.app.data.db.CandidateEntity
import com.bandingjalan.app.data.db.DecisionEntity
import com.bandingjalan.app.data.db.HomeOriginEntity
import com.bandingjalan.app.data.db.PlaceEntity
import com.bandingjalan.app.data.db.TombstoneEntity
import com.bandingjalan.app.data.db.TripGroupEntity
import com.bandingjalan.app.data.db.VehicleProfileEntity
import com.bandingjalan.app.data.db.WeatherSnapshotEntity
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.reflect.TypeToken
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Room <-> cloud mapping for the live FA-3 sync (FullApp spec §4/§5.2).
 * Cloud rows are addressed by uuid (children carry their parent's uuid);
 * [SyncRecord.payload] is the JSON of the cloud-shaped row. minSdk 24 has
 * no java.time, so ISO-8601 handling is manual SimpleDateFormat in UTC.
 */
object SyncMappers {

    val CLOUD_TABLE: Map<String, String> = mapOf(
        "trip_group" to "trip_groups",
        "candidate" to "candidates",
        "place" to "places",
        "budget_item" to "budget_items",
        "weather_snapshot" to "weather_snapshots",
        "decision" to "decisions",
        "home_origin" to "home_origins",
        "vehicle_profile" to "vehicle_profiles",
        "tombstone" to "tombstones",
    )

    val ON_CONFLICT: Map<String, String> = mapOf(
        "trip_groups" to "uuid",
        "candidates" to "uuid",
        "places" to "uuid",
        "budget_items" to "uuid",
        "weather_snapshots" to "candidate_uuid,date",
        "decisions" to "group_uuid",
        "home_origins" to "user_id",
        "vehicle_profiles" to "user_id",
        "tombstones" to "uuid",
    )

    val ALL_RECORD_TABLES: List<String> = listOf(
        "trip_group", "candidate", "place", "budget_item",
        "weather_snapshot", "decision", "home_origin", "vehicle_profile", "tombstone",
    )

    /** Apply order: parents before children (reverse for deletes). */
    fun applyRank(table: String): Int = when (table) {
        "trip_group", "home_origin", "vehicle_profile" -> 0
        "candidate" -> 1
        "decision" -> 2
        else -> 3
    }

    // --- ISO-8601 (UTC) <-> epoch millis ---

    fun epochMsToIso(ms: Long): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
        fmt.timeZone = TimeZone.getTimeZone("UTC")
        return fmt.format(Date(ms))
    }

    /**
     * Parses Postgrest timestamptz output ("2026-12-09T12:00:00.123456+00:00",
     * "...Z", or without fraction). Offset is treated as UTC (Postgrest
     * returns +00:00 by default); fractional digits beyond millis truncate.
     */
    fun isoToEpochMs(s: String?): Long {
        if (s.isNullOrBlank() || s.length < 19) return 0L
        return try {
            val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)
            fmt.timeZone = TimeZone.getTimeZone("UTC")
            val base = fmt.parse(s.substring(0, 19))?.time ?: return 0L
            var ms = 0L
            val dot = s.indexOf('.', 19)
            if (dot >= 0) {
                val frac = s.substring(dot + 1).takeWhile { it.isDigit() }
                if (frac.isNotEmpty()) ms = frac.padEnd(3, '0').substring(0, 3).toLong()
            }
            base + ms
        } catch (e: Exception) {
            0L
        }
    }

    // --- payload JSON helpers ---

    private val gson = Gson()

    fun toJson(payload: Map<String, Any?>): String = gson.toJson(payload)

    fun parsePayload(record: SyncRecord): Map<String, Any?> = try {
        gson.fromJson<Map<String, Any?>>(
            record.payload,
            object : TypeToken<Map<String, Any?>>() {}.type,
        ) ?: emptyMap()
    } catch (e: Exception) {
        emptyMap()
    }

    fun Map<String, Any?>.pStr(key: String): String? =
        (this[key] as? String) ?: this[key]?.toString()

    fun Map<String, Any?>.pLong(key: String): Long? = when (val v = this[key]) {
        is Number -> v.toLong()
        is String -> v.toDoubleOrNull()?.toLong()
        else -> null
    }

    fun Map<String, Any?>.pInt(key: String): Int? = pLong(key)?.toInt()

    fun Map<String, Any?>.pDouble(key: String): Double? = when (val v = this[key]) {
        is Number -> v.toDouble()
        is String -> v.toDoubleOrNull()
        else -> null
    }

    fun Map<String, Any?>.pEpoch(key: String): Long? =
        isoToEpochMs(pStr(key)).takeIf { it > 0L }

    // --- entity -> cloud payload map (user_id is stamped by the transport) ---

    fun groupPayload(e: TripGroupEntity): Map<String, Any?> = linkedMapOf(
        "uuid" to e.uuid,
        "name" to e.name,
        "people_count" to e.peopleCount,
        "total_budget" to e.totalBudget,
        "activity_tags" to e.activityTags,
        "created_at" to epochMsToIso(e.createdAt),
        "updated_at" to epochMsToIso(e.updatedAt),
    )

    fun candidatePayload(e: CandidateEntity, groupUuid: String): Map<String, Any?> = linkedMapOf(
        "uuid" to e.uuid,
        "group_uuid" to groupUuid,
        "name" to e.name,
        "admin1" to e.admin1,
        "source" to e.source,
        "lat" to e.lat,
        "lng" to e.lng,
        "distance_m" to e.distanceM,
        "duration_s" to e.durationS,
        "tags" to e.activityTags,
        "expected_crowd" to e.expectedCrowd,
        "note" to e.note,
        "updated_at" to epochMsToIso(e.updatedAt),
    )

    // Cloud places has no note column (Room note stays local-only in FA-3).
    fun placePayload(e: PlaceEntity, candidateUuid: String): Map<String, Any?> = linkedMapOf(
        "uuid" to e.uuid,
        "candidate_uuid" to candidateUuid,
        "name" to e.name,
        "category" to e.category,
        "est_cost" to e.estCost,
        "source" to e.source,
        "address" to e.address,
        "lat" to e.lat,
        "lng" to e.lng,
        "updated_at" to epochMsToIso(e.updatedAt),
    )

    fun budgetPayload(e: BudgetItemEntity, candidateUuid: String): Map<String, Any?> = linkedMapOf(
        "uuid" to e.uuid,
        "candidate_uuid" to candidateUuid,
        "label" to e.label,
        "est_cost" to e.estCost,
        "qty" to e.qty,
        "note" to "",
        "updated_at" to epochMsToIso(e.updatedAt),
    )

    fun weatherPayload(e: WeatherSnapshotEntity, candidateUuid: String): Map<String, Any?> = linkedMapOf(
        "candidate_uuid" to candidateUuid,
        "date" to e.date,
        "temp_min" to e.tempMin,
        "temp_max" to e.tempMax,
        "precip_prob" to e.precipProb,
        "weather_code" to e.weatherCode,
        "fetched_at" to epochMsToIso(e.fetchedAt),
        "updated_at" to epochMsToIso(e.updatedAt),
    )

    fun decisionPayload(e: DecisionEntity, groupUuid: String, candidateUuid: String): Map<String, Any?> =
        linkedMapOf(
            "group_uuid" to groupUuid,
            "candidate_uuid" to candidateUuid,
            "date" to e.plannedDate,
            "created_at" to epochMsToIso(e.createdAt),
            "updated_at" to epochMsToIso(e.updatedAt),
        )

    fun homePayload(e: HomeOriginEntity): Map<String, Any?> = linkedMapOf(
        "name" to e.name,
        "admin1" to e.admin1,
        "lat" to e.lat,
        "lng" to e.lng,
        "updated_at" to epochMsToIso(e.updatedAt),
    )

    fun vehiclePayload(e: VehicleProfileEntity): Map<String, Any?> = linkedMapOf(
        "consumption_kmpl" to e.consumptionKmpl,
        "fuel_price_per_liter" to e.fuelPricePerLiter,
        "updated_at" to epochMsToIso(e.updatedAt),
    )

    fun tombstonePayload(t: TombstoneEntity): Map<String, Any?> = linkedMapOf(
        "uuid" to t.uuid,
        "entity_table" to t.entityTable,
        "deleted_at" to epochMsToIso(t.deletedAt),
    )

    // --- entity -> SyncRecord ---

    fun groupRecord(e: TripGroupEntity): SyncRecord =
        SyncRecord("trip_group", e.uuid, e.updatedAt, e.dirty == 1, false, toJson(groupPayload(e)))

    fun candidateRecord(e: CandidateEntity, groupUuid: String): SyncRecord =
        SyncRecord("candidate", e.uuid, e.updatedAt, e.dirty == 1, false, toJson(candidatePayload(e, groupUuid)))

    fun placeRecord(e: PlaceEntity, candidateUuid: String): SyncRecord =
        SyncRecord("place", e.uuid, e.updatedAt, e.dirty == 1, false, toJson(placePayload(e, candidateUuid)))

    fun budgetRecord(e: BudgetItemEntity, candidateUuid: String): SyncRecord =
        SyncRecord("budget_item", e.uuid, e.updatedAt, e.dirty == 1, false, toJson(budgetPayload(e, candidateUuid)))

    fun weatherRecord(e: WeatherSnapshotEntity, candidateUuid: String): SyncRecord =
        SyncRecord(
            "weather_snapshot",
            "$candidateUuid#${e.date}",
            e.updatedAt,
            e.dirty == 1,
            false,
            toJson(weatherPayload(e, candidateUuid)),
        )

    fun decisionRecord(e: DecisionEntity, groupUuid: String, candidateUuid: String): SyncRecord =
        SyncRecord("decision", groupUuid, e.updatedAt, e.dirty == 1, false, toJson(decisionPayload(e, groupUuid, candidateUuid)))

    fun homeRecord(e: HomeOriginEntity): SyncRecord =
        SyncRecord("home_origin", e.userId, e.updatedAt, e.dirty == 1, false, toJson(homePayload(e)))

    fun vehicleRecord(e: VehicleProfileEntity): SyncRecord =
        SyncRecord("vehicle_profile", e.userId, e.updatedAt, e.dirty == 1, false, toJson(vehiclePayload(e)))

    fun tombstoneRecord(t: TombstoneEntity): SyncRecord =
        SyncRecord("tombstone", t.uuid, t.deletedAt, true, false, toJson(tombstonePayload(t)))

    // --- cloud row -> SyncRecord ---

    private fun JsonObject.jStr(key: String): String? {
        val el = get(key) ?: return null
        return if (el.isJsonPrimitive) el.asString else null
    }

    fun recordFromCloudRow(recordTable: String, row: JsonObject): SyncRecord {
        val uuid = when (recordTable) {
            "weather_snapshot" -> "${row.jStr("candidate_uuid") ?: ""}#${row.jStr("date") ?: ""}"
            "decision" -> row.jStr("group_uuid") ?: ""
            "home_origin", "vehicle_profile" -> row.jStr("user_id") ?: ""
            else -> row.jStr("uuid") ?: ""
        }
        val updatedAt = isoToEpochMs(row.jStr("updated_at")).takeIf { it > 0L }
            ?: isoToEpochMs(row.jStr("fetched_at")).takeIf { it > 0L }
            ?: isoToEpochMs(row.jStr("created_at"))
        return SyncRecord(recordTable, uuid, updatedAt, dirty = false, deleted = false, payload = row.toString())
    }

    fun deletedRecordFromTombstoneRow(row: JsonObject): SyncRecord = SyncRecord(
        table = row.jStr("entity_table") ?: "",
        uuid = row.jStr("uuid") ?: "",
        updatedAt = isoToEpochMs(row.jStr("deleted_at")),
        dirty = false,
        deleted = true,
        payload = row.toString(),
    )
}
