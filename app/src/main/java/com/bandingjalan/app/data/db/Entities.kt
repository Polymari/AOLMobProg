package com.bandingjalan.app.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

/** Candidate creation modes (FR-04). Stored as plain strings for rubric visibility. */
const val SOURCE_API = "API"
const val SOURCE_PRESET = "PRESET"
const val SOURCE_MANUAL = "MANUAL"

/** Place sources. NOMINATIM lookup lands in Phase 2 (FR-08b). */
const val PLACE_SOURCE_MANUAL = "MANUAL"
const val PLACE_SOURCE_NOMINATIM = "NOMINATIM"

/** Single-row table: the organizer's home origin (FR-01). DAO upserts one row. */
@Entity(tableName = "home_origin")
data class HomeOriginEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val admin1: String? = null,
    val lat: Double,
    val lng: Double,
    // FA-3 sync columns (FullApp spec §5.2): preferences are user-owned rows.
    @ColumnInfo(defaultValue = "''") val userId: String = "",
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = 0,
    @ColumnInfo(defaultValue = "1") val dirty: Int = 1,
)

/**
 * Single-row vehicle profile (TechSpec §4, inputs for the Phase 2 fuel
 * estimate FR-07). Table exists in v1 schema; UI arrives in Phase 2.
 */
@Entity(tableName = "vehicle_profile")
data class VehicleProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val consumptionKmpl: Double,
    val fuelPricePerLiter: Long,
    @ColumnInfo(defaultValue = "''") val userId: String = "",
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = 0,
    @ColumnInfo(defaultValue = "1") val dirty: Int = 1,
)

/** Trip group: the decision unit (FR-02). Money is integer IDR (Long, NFR-07). */
@Entity(
    tableName = "trip_group",
    indices = [Index(value = ["uuid"], unique = true)],
)
data class TripGroupEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val peopleCount: Int,
    val totalBudget: Long,
    /** CSV of activity tags from the fixed set (FR-02). */
    val activityTags: String = "",
    val createdAt: Long,
    // FA-3 sync columns (§5.2): uuid is the cloud identity; user_id denormalized
    // only here (D-FA5) — children inherit ownership through the group.
    @ColumnInfo(defaultValue = "''") val uuid: String = UUID.randomUUID().toString(),
    @ColumnInfo(defaultValue = "''") val userId: String = "",
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = 0,
    @ColumnInfo(defaultValue = "1") val dirty: Int = 1,
)

/**
 * A destination being compared (FR-04). Coordinates/distance/duration are
 * nullable so the manual-only fallback renders "—", never 0 (FR-04/FR-12).
 * expectedCrowd is the organizer's own estimate 1–5, null = "belum dinilai".
 */
@Entity(
    tableName = "candidate",
    foreignKeys = [
        ForeignKey(
            entity = TripGroupEntity::class,
            parentColumns = ["id"],
            childColumns = ["groupId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("groupId"), Index(value = ["uuid"], unique = true)],
)
data class CandidateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val groupId: Long,
    val source: String,
    val name: String,
    val admin1: String? = null,
    val lat: Double? = null,
    val lng: Double? = null,
    val distanceM: Double? = null,
    val durationS: Double? = null,
    /** CSV of activity tags (FR-09). */
    val activityTags: String = "",
    val expectedCrowd: Int? = null,
    val note: String = "",
    val createdAt: Long,
    @ColumnInfo(defaultValue = "''") val uuid: String = UUID.randomUUID().toString(),
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = 0,
    @ColumnInfo(defaultValue = "1") val dirty: Int = 1,
)

/** A named place inside a candidate (FR-08a manual; FR-08b Nominatim in Phase 2). */
@Entity(
    tableName = "place",
    foreignKeys = [
        ForeignKey(
            entity = CandidateEntity::class,
            parentColumns = ["id"],
            childColumns = ["candidateId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("candidateId"), Index(value = ["uuid"], unique = true)],
)
data class PlaceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val candidateId: Long,
    val name: String,
    val category: String,
    val address: String? = null,
    val lat: Double? = null,
    val lng: Double? = null,
    val estCost: Long = 0,
    val source: String = PLACE_SOURCE_MANUAL,
    val note: String = "",
    @ColumnInfo(defaultValue = "''") val uuid: String = UUID.randomUUID().toString(),
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = 0,
    @ColumnInfo(defaultValue = "1") val dirty: Int = 1,
)

/** One budget line (FR-06). Line value = estCost × qty. */
@Entity(
    tableName = "budget_item",
    foreignKeys = [
        ForeignKey(
            entity = CandidateEntity::class,
            parentColumns = ["id"],
            childColumns = ["candidateId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("candidateId"), Index(value = ["uuid"], unique = true)],
)
data class BudgetItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val candidateId: Long,
    val label: String,
    val estCost: Long,
    val qty: Int = 1,
    @ColumnInfo(defaultValue = "''") val uuid: String = UUID.randomUUID().toString(),
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = 0,
    @ColumnInfo(defaultValue = "1") val dirty: Int = 1,
)

/**
 * One day of cached weather (FR-05). Unique (candidateId, date) so a refresh
 * REPLACEs rows instead of duplicating them (FR-17 groundwork).
 */
@Entity(
    tableName = "weather_snapshot",
    foreignKeys = [
        ForeignKey(
            entity = CandidateEntity::class,
            parentColumns = ["id"],
            childColumns = ["candidateId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["candidateId", "date"], unique = true)],
)
data class WeatherSnapshotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val candidateId: Long,
    val date: String,
    val tempMin: Double? = null,
    val tempMax: Double? = null,
    val precipProb: Int? = null,
    val weatherCode: Int? = null,
    /** Fetch timestamp (epoch millis) — staleness is shown, never hidden. */
    val fetchedAt: Long,
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = 0,
    @ColumnInfo(defaultValue = "1") val dirty: Int = 1,
)

/** The organizer's chosen winner for a group (FR-10/FR-11). */
@Entity(
    tableName = "decision",
    foreignKeys = [
        ForeignKey(
            entity = TripGroupEntity::class,
            parentColumns = ["id"],
            childColumns = ["groupId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = CandidateEntity::class,
            parentColumns = ["id"],
            childColumns = ["candidateId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("groupId"), Index("candidateId")],
)
data class DecisionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val groupId: Long,
    val candidateId: Long,
    /** Planned trip date, ISO yyyy-MM-dd as entered by the organizer. */
    val plannedDate: String,
    val createdAt: Long,
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = 0,
    @ColumnInfo(defaultValue = "1") val dirty: Int = 1,
)

/**
 * FA-3 tombstone (§5.4): recorded at local hard-delete, pushed on sync, and
 * applied on pull so deletes propagate instead of resurrecting rows.
 */
@Entity(
    tableName = "tombstone",
    primaryKeys = ["uuid", "entityTable"],
    indices = [Index("deletedAt")],
)
data class TombstoneEntity(
    val uuid: String,
    val entityTable: String,
    val deletedAt: Long,
)
