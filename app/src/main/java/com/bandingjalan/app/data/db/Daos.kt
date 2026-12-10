package com.bandingjalan.app.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface HomeOriginDao {
    /** FA-3 scoping (§5.5): the signed-in user's own preference row. */
    @Query("SELECT * FROM home_origin WHERE userId = :userId ORDER BY id ASC LIMIT 1")
    fun observeForUser(userId: String): Flow<HomeOriginEntity?>

    @Query("SELECT * FROM home_origin WHERE userId = :userId ORDER BY id ASC LIMIT 1")
    suspend fun getForUserOnce(userId: String): HomeOriginEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: HomeOriginEntity): Long

    @Query("DELETE FROM home_origin")
    suspend fun clear()

    @Query("DELETE FROM home_origin WHERE userId = :userId")
    suspend fun clearForUser(userId: String)

    /** FA-3 claim rule (§5.2): legacy '' rows belong to the first user who logs in. */
    @Query("UPDATE home_origin SET userId = :userId, updatedAt = :updatedAt, dirty = 1 WHERE userId = ''")
    suspend fun claimLegacy(userId: String, updatedAt: Long): Int

    /** FA-3 live sync: clear dirty after a successful push. */
    @Query("UPDATE home_origin SET dirty = 0 WHERE userId = :userId")
    suspend fun clearDirtyForUser(userId: String): Int
}

@Dao
interface VehicleProfileDao {
    @Query("SELECT * FROM vehicle_profile WHERE userId = :userId ORDER BY id ASC LIMIT 1")
    fun observeForUser(userId: String): Flow<VehicleProfileEntity?>

    @Query("SELECT * FROM vehicle_profile WHERE userId = :userId ORDER BY id ASC LIMIT 1")
    suspend fun getForUserOnce(userId: String): VehicleProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: VehicleProfileEntity): Long

    @Query("DELETE FROM vehicle_profile")
    suspend fun clear()

    @Query("DELETE FROM vehicle_profile WHERE userId = :userId")
    suspend fun clearForUser(userId: String)

    @Query("UPDATE vehicle_profile SET userId = :userId, updatedAt = :updatedAt, dirty = 1 WHERE userId = ''")
    suspend fun claimLegacy(userId: String, updatedAt: Long): Int

    /** FA-3 live sync: clear dirty after a successful push. */
    @Query("UPDATE vehicle_profile SET dirty = 0 WHERE userId = :userId")
    suspend fun clearDirtyForUser(userId: String): Int
}

@Dao
interface TripGroupDao {
    /** FA-3 scoping (§5.5): only the current user's groups are visible. */
    @Query("SELECT * FROM trip_group WHERE userId = :userId ORDER BY createdAt DESC")
    fun observeAllForUser(userId: String): Flow<List<TripGroupEntity>>

    @Query("SELECT * FROM trip_group WHERE id = :groupId AND userId = :userId")
    fun observeByIdForUser(groupId: Long, userId: String): Flow<TripGroupEntity?>

    @Query("SELECT * FROM trip_group WHERE id = :groupId")
    suspend fun getByIdOnce(groupId: Long): TripGroupEntity?

    @Query("SELECT * FROM trip_group WHERE id = :groupId AND userId = :userId")
    suspend fun getByIdOnceForUser(groupId: Long, userId: String): TripGroupEntity?

    @Insert
    suspend fun insert(entity: TripGroupEntity): Long

    @Update
    suspend fun update(entity: TripGroupEntity)

    @Delete
    suspend fun delete(entity: TripGroupEntity)

    @Query("DELETE FROM trip_group WHERE id = :groupId")
    suspend fun deleteById(groupId: Long)

    @Query("UPDATE trip_group SET userId = :userId, updatedAt = :updatedAt, dirty = 1 WHERE userId = ''")
    suspend fun claimLegacy(userId: String, updatedAt: Long): Int

    // --- FA-3 live sync accessors (uuid-keyed) ---

    @Query("SELECT * FROM trip_group WHERE uuid = :uuid LIMIT 1")
    suspend fun getByUuidOnce(uuid: String): TripGroupEntity?

    @Query("SELECT * FROM trip_group WHERE userId = :userId ORDER BY createdAt ASC")
    suspend fun getAllForUserOnce(userId: String): List<TripGroupEntity>

    @Query("UPDATE trip_group SET dirty = 0 WHERE uuid = :uuid")
    suspend fun clearDirtyByUuid(uuid: String): Int

    @Query("DELETE FROM trip_group WHERE uuid = :uuid")
    suspend fun deleteByUuid(uuid: String)

    // --- FA-3 tombstones (§5.4): delete records the whole graph's UUIDs first ---

    @Query(
        "INSERT OR IGNORE INTO tombstone(uuid, entityTable, deletedAt) " +
            "SELECT uuid, 'trip_group', :deletedAt FROM trip_group WHERE id = :groupId AND uuid <> ''",
    )
    suspend fun insertGroupTombstone(groupId: Long, deletedAt: Long)

    @Query(
        "INSERT OR IGNORE INTO tombstone(uuid, entityTable, deletedAt) " +
            "SELECT uuid, 'candidate', :deletedAt FROM candidate WHERE groupId = :groupId AND uuid <> ''",
    )
    suspend fun insertCandidateTombstonesForGroup(groupId: Long, deletedAt: Long)

    @Query(
        "INSERT OR IGNORE INTO tombstone(uuid, entityTable, deletedAt) " +
            "SELECT p.uuid, 'place', :deletedAt FROM place p " +
            "JOIN candidate c ON p.candidateId = c.id WHERE c.groupId = :groupId AND p.uuid <> ''",
    )
    suspend fun insertPlaceTombstonesForGroup(groupId: Long, deletedAt: Long)

    @Query(
        "INSERT OR IGNORE INTO tombstone(uuid, entityTable, deletedAt) " +
            "SELECT b.uuid, 'budget_item', :deletedAt FROM budget_item b " +
            "JOIN candidate c ON b.candidateId = c.id WHERE c.groupId = :groupId AND b.uuid <> ''",
    )
    suspend fun insertBudgetTombstonesForGroup(groupId: Long, deletedAt: Long)

    @Transaction
    suspend fun deleteWithTombstones(groupId: Long, deletedAt: Long) {
        insertGroupTombstone(groupId, deletedAt)
        insertCandidateTombstonesForGroup(groupId, deletedAt)
        insertPlaceTombstonesForGroup(groupId, deletedAt)
        insertBudgetTombstonesForGroup(groupId, deletedAt)
        deleteById(groupId) // cascades to candidates/children/decision
    }
}

@Dao
interface CandidateDao {
    @Query("SELECT * FROM candidate WHERE groupId = :groupId ORDER BY createdAt ASC, id ASC")
    fun observeForGroup(groupId: Long): Flow<List<CandidateEntity>>

    @Query("SELECT * FROM candidate WHERE id = :candidateId")
    fun observeById(candidateId: Long): Flow<CandidateEntity?>

    @Query("SELECT * FROM candidate WHERE id = :candidateId")
    suspend fun getByIdOnce(candidateId: Long): CandidateEntity?

    @Query("SELECT * FROM candidate WHERE groupId = :groupId")
    suspend fun getForGroupOnce(groupId: Long): List<CandidateEntity>

    @Insert
    suspend fun insert(entity: CandidateEntity): Long

    @Update
    suspend fun update(entity: CandidateEntity)

    @Query("DELETE FROM candidate WHERE id = :candidateId")
    suspend fun deleteById(candidateId: Long)

    @Query(
        "UPDATE candidate SET distanceM = :distanceM, durationS = :durationS, " +
            "updatedAt = :updatedAt, dirty = 1 WHERE id = :candidateId",
    )
    suspend fun updateDistanceDuration(candidateId: Long, distanceM: Double?, durationS: Double?, updatedAt: Long)

    @Query("UPDATE candidate SET activityTags = :tagsCsv, updatedAt = :updatedAt, dirty = 1 WHERE id = :candidateId")
    suspend fun updateTags(candidateId: Long, tagsCsv: String, updatedAt: Long)

    @Query("UPDATE candidate SET expectedCrowd = :crowd, updatedAt = :updatedAt, dirty = 1 WHERE id = :candidateId")
    suspend fun updateCrowd(candidateId: Long, crowd: Int?, updatedAt: Long)

    @Query("UPDATE candidate SET note = :note, updatedAt = :updatedAt, dirty = 1 WHERE id = :candidateId")
    suspend fun updateNote(candidateId: Long, note: String, updatedAt: Long)

    /**
     * FR-15 upgrade: attach geocoded coordinates to an existing candidate.
     * Only coords/admin1/source change — name, tags, crowd, note, budget
     * lines, and places are preserved. FA-3: also stamps updatedAt/dirty.
     */
    @Query(
        "UPDATE candidate SET lat = :lat, lng = :lng, admin1 = :admin1, source = :source, " +
            "updatedAt = :updatedAt, dirty = 1 WHERE id = :candidateId",
    )
    suspend fun updateAttachedCoords(
        candidateId: Long,
        lat: Double,
        lng: Double,
        admin1: String?,
        source: String,
        updatedAt: Long,
    )

    /** FA-3 claim support (§5.2): children of claimed groups become dirty. */
    @Query(
        "UPDATE candidate SET updatedAt = :updatedAt, dirty = 1 WHERE groupId IN " +
            "(SELECT id FROM trip_group WHERE userId = :userId)",
    )
    suspend fun markDirtyForGroupUser(userId: String, updatedAt: Long): Int

    // --- FA-3 live sync accessors (uuid-keyed; ownership via parent group) ---

    @Query("SELECT * FROM candidate WHERE uuid = :uuid LIMIT 1")
    suspend fun getByUuidOnce(uuid: String): CandidateEntity?

    @Query(
        "SELECT c.* FROM candidate c JOIN trip_group g ON c.groupId = g.id " +
            "WHERE g.userId = :userId ORDER BY c.createdAt ASC, c.id ASC",
    )
    suspend fun getForUserOnce(userId: String): List<CandidateEntity>

    @Query("UPDATE candidate SET dirty = 0 WHERE uuid = :uuid")
    suspend fun clearDirtyByUuid(uuid: String): Int

    @Query("DELETE FROM candidate WHERE uuid = :uuid")
    suspend fun deleteByUuid(uuid: String)

    // --- FA-3 tombstones (§5.4) ---

    @Query(
        "INSERT OR IGNORE INTO tombstone(uuid, entityTable, deletedAt) " +
            "SELECT uuid, 'candidate', :deletedAt FROM candidate WHERE id = :candidateId AND uuid <> ''",
    )
    suspend fun insertCandidateTombstone(candidateId: Long, deletedAt: Long)

    @Query(
        "INSERT OR IGNORE INTO tombstone(uuid, entityTable, deletedAt) " +
            "SELECT uuid, 'place', :deletedAt FROM place WHERE candidateId = :candidateId AND uuid <> ''",
    )
    suspend fun insertPlaceTombstonesForCandidate(candidateId: Long, deletedAt: Long)

    @Query(
        "INSERT OR IGNORE INTO tombstone(uuid, entityTable, deletedAt) " +
            "SELECT uuid, 'budget_item', :deletedAt FROM budget_item WHERE candidateId = :candidateId AND uuid <> ''",
    )
    suspend fun insertBudgetTombstonesForCandidate(candidateId: Long, deletedAt: Long)

    @Transaction
    suspend fun deleteWithTombstones(candidateId: Long, deletedAt: Long) {
        insertCandidateTombstone(candidateId, deletedAt)
        insertPlaceTombstonesForCandidate(candidateId, deletedAt)
        insertBudgetTombstonesForCandidate(candidateId, deletedAt)
        deleteById(candidateId) // cascades to places/budgets/snapshots
    }
}

@Dao
interface PlaceDao {
    @Query("SELECT * FROM place WHERE candidateId = :candidateId ORDER BY id ASC")
    fun observeForCandidate(candidateId: Long): Flow<List<PlaceEntity>>

    @Query("SELECT * FROM place WHERE candidateId = :candidateId ORDER BY id ASC")
    suspend fun getForCandidateOnce(candidateId: Long): List<PlaceEntity>

    @Query("SELECT COALESCE(SUM(estCost), 0) FROM place WHERE candidateId = :candidateId")
    fun observeCostSum(candidateId: Long): Flow<Long>

    @Query("SELECT COALESCE(SUM(estCost), 0) FROM place WHERE candidateId = :candidateId")
    suspend fun costSumOnce(candidateId: Long): Long

    @Insert
    suspend fun insert(entity: PlaceEntity): Long

    @Update
    suspend fun update(entity: PlaceEntity)

    @Query("DELETE FROM place WHERE id = :placeId")
    suspend fun deleteById(placeId: Long)

    @Query(
        "UPDATE place SET updatedAt = :updatedAt, dirty = 1 WHERE candidateId IN " +
            "(SELECT c.id FROM candidate c JOIN trip_group g ON c.groupId = g.id WHERE g.userId = :userId)",
    )
    suspend fun markDirtyForGroupUser(userId: String, updatedAt: Long): Int

    // --- FA-3 live sync accessors (uuid-keyed; ownership via candidate->group) ---

    @Query("SELECT * FROM place WHERE uuid = :uuid LIMIT 1")
    suspend fun getByUuidOnce(uuid: String): PlaceEntity?

    @Query(
        "SELECT p.* FROM place p JOIN candidate c ON p.candidateId = c.id " +
            "JOIN trip_group g ON c.groupId = g.id WHERE g.userId = :userId ORDER BY p.id ASC",
    )
    suspend fun getForUserOnce(userId: String): List<PlaceEntity>

    @Query("UPDATE place SET dirty = 0 WHERE uuid = :uuid")
    suspend fun clearDirtyByUuid(uuid: String): Int

    @Query("DELETE FROM place WHERE uuid = :uuid")
    suspend fun deleteByUuid(uuid: String)

    @Query(
        "INSERT OR IGNORE INTO tombstone(uuid, entityTable, deletedAt) " +
            "SELECT uuid, 'place', :deletedAt FROM place WHERE id = :placeId AND uuid <> ''",
    )
    suspend fun insertPlaceTombstone(placeId: Long, deletedAt: Long)

    @Transaction
    suspend fun deleteWithTombstone(placeId: Long, deletedAt: Long) {
        insertPlaceTombstone(placeId, deletedAt)
        deleteById(placeId)
    }
}

@Dao
interface BudgetItemDao {
    @Query("SELECT * FROM budget_item WHERE candidateId = :candidateId ORDER BY id ASC")
    fun observeForCandidate(candidateId: Long): Flow<List<BudgetItemEntity>>

    @Query("SELECT * FROM budget_item WHERE candidateId = :candidateId ORDER BY id ASC")
    suspend fun getForCandidateOnce(candidateId: Long): List<BudgetItemEntity>

    @Query("SELECT COALESCE(SUM(estCost * qty), 0) FROM budget_item WHERE candidateId = :candidateId")
    fun observeCostSum(candidateId: Long): Flow<Long>

    @Query("SELECT COALESCE(SUM(estCost * qty), 0) FROM budget_item WHERE candidateId = :candidateId")
    suspend fun costSumOnce(candidateId: Long): Long

    @Query("SELECT * FROM budget_item WHERE id = :itemId")
    suspend fun getByIdOnce(itemId: Long): BudgetItemEntity?

    @Insert
    suspend fun insert(entity: BudgetItemEntity): Long

    @Update
    suspend fun update(entity: BudgetItemEntity)

    @Query("DELETE FROM budget_item WHERE id = :itemId")
    suspend fun deleteById(itemId: Long)

    @Query(
        "UPDATE budget_item SET updatedAt = :updatedAt, dirty = 1 WHERE candidateId IN " +
            "(SELECT c.id FROM candidate c JOIN trip_group g ON c.groupId = g.id WHERE g.userId = :userId)",
    )
    suspend fun markDirtyForGroupUser(userId: String, updatedAt: Long): Int

    // --- FA-3 live sync accessors (uuid-keyed; ownership via candidate->group) ---

    @Query("SELECT * FROM budget_item WHERE uuid = :uuid LIMIT 1")
    suspend fun getByUuidOnce(uuid: String): BudgetItemEntity?

    @Query(
        "SELECT b.* FROM budget_item b JOIN candidate c ON b.candidateId = c.id " +
            "JOIN trip_group g ON c.groupId = g.id WHERE g.userId = :userId ORDER BY b.id ASC",
    )
    suspend fun getForUserOnce(userId: String): List<BudgetItemEntity>

    @Query("UPDATE budget_item SET dirty = 0 WHERE uuid = :uuid")
    suspend fun clearDirtyByUuid(uuid: String): Int

    @Query("DELETE FROM budget_item WHERE uuid = :uuid")
    suspend fun deleteByUuid(uuid: String)

    @Query(
        "INSERT OR IGNORE INTO tombstone(uuid, entityTable, deletedAt) " +
            "SELECT uuid, 'budget_item', :deletedAt FROM budget_item WHERE id = :itemId AND uuid <> ''",
    )
    suspend fun insertBudgetTombstone(itemId: Long, deletedAt: Long)

    @Transaction
    suspend fun deleteWithTombstone(itemId: Long, deletedAt: Long) {
        insertBudgetTombstone(itemId, deletedAt)
        deleteById(itemId)
    }
}

@Dao
interface WeatherSnapshotDao {
    @Query("SELECT * FROM weather_snapshot WHERE candidateId = :candidateId ORDER BY date ASC")
    fun observeForCandidate(candidateId: Long): Flow<List<WeatherSnapshotEntity>>

    @Query("SELECT * FROM weather_snapshot WHERE candidateId = :candidateId ORDER BY date ASC")
    suspend fun getForCandidateOnce(candidateId: Long): List<WeatherSnapshotEntity>

    /** REPLACE keyed by the unique (candidateId, date) index — refresh never duplicates. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(snapshots: List<WeatherSnapshotEntity>)

    @Query(
        "UPDATE weather_snapshot SET updatedAt = :updatedAt, dirty = 1 WHERE candidateId IN " +
            "(SELECT c.id FROM candidate c JOIN trip_group g ON c.groupId = g.id WHERE g.userId = :userId)",
    )
    suspend fun markDirtyForGroupUser(userId: String, updatedAt: Long): Int

    // --- FA-3 live sync accessors (keyed by candidateId+date; ownership via group) ---

    @Query(
        "SELECT w.* FROM weather_snapshot w JOIN candidate c ON w.candidateId = c.id " +
            "JOIN trip_group g ON c.groupId = g.id WHERE g.userId = :userId ORDER BY w.date ASC",
    )
    suspend fun getForUserOnce(userId: String): List<WeatherSnapshotEntity>

    @Query("UPDATE weather_snapshot SET dirty = 0 WHERE candidateId = :candidateId AND date = :date")
    suspend fun clearDirty(candidateId: Long, date: String): Int

    @Query("DELETE FROM weather_snapshot WHERE candidateId = :candidateId AND date = :date")
    suspend fun deleteForCandidateDate(candidateId: Long, date: String)
}

@Dao
interface DecisionDao {
    @Query("SELECT * FROM decision WHERE groupId = :groupId ORDER BY createdAt DESC LIMIT 1")
    fun observeForGroup(groupId: Long): Flow<DecisionEntity?>

    @Query("SELECT * FROM decision ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<DecisionEntity>>

    @Query("SELECT * FROM decision WHERE groupId = :groupId ORDER BY createdAt DESC LIMIT 1")
    suspend fun getForGroupOnce(groupId: Long): DecisionEntity?

    @Query("DELETE FROM decision WHERE groupId = :groupId")
    suspend fun deleteForGroup(groupId: Long)

    @Query(
        "UPDATE decision SET updatedAt = :updatedAt, dirty = 1 WHERE groupId IN " +
            "(SELECT id FROM trip_group WHERE userId = :userId)",
    )
    suspend fun markDirtyForGroupUser(userId: String, updatedAt: Long): Int

    // --- FA-3 live sync accessors (keyed by group; ownership via group row) ---

    @Query("SELECT * FROM decision WHERE groupId IN (SELECT id FROM trip_group WHERE userId = :userId)")
    suspend fun getAllForUserOnce(userId: String): List<DecisionEntity>

    @Query("UPDATE decision SET dirty = 0 WHERE groupId = :groupId")
    suspend fun clearDirtyForGroup(groupId: Long): Int

    @Insert
    suspend fun insert(entity: DecisionEntity): Long

    /** Picking a new winner replaces the previous decision for the group. */
    @Transaction
    suspend fun replaceDecision(entity: DecisionEntity): Long {
        deleteForGroup(entity.groupId)
        return insert(entity)
    }
}

@Dao
interface TombstoneDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(tombstones: List<TombstoneEntity>)

    @Query("SELECT * FROM tombstone ORDER BY deletedAt ASC")
    suspend fun getAllOnce(): List<TombstoneEntity>

    /** Prune groundwork (§5.6 detail deferred): drop tombstones older than the cutoff. */
    @Query("DELETE FROM tombstone WHERE deletedAt < :cutoff")
    suspend fun deleteOlderThan(cutoff: Long): Int

    /** FA-3 live sync: drop a local tombstone once the cloud accepted it. */
    @Query("DELETE FROM tombstone WHERE uuid = :uuid AND entityTable = :entityTable")
    suspend fun deleteByUuid(uuid: String, entityTable: String)
}
