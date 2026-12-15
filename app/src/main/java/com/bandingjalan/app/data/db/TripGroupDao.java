package com.bandingjalan.app.data.db;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Transaction;
import androidx.room.Update;

import java.util.List;

@Dao
public abstract class TripGroupDao {
    @Query("SELECT * FROM trip_group WHERE userId = :userId ORDER BY createdAt DESC")
    public abstract LiveData<List<TripGroupEntity>> observeAllForUser(String userId);

    @Query("SELECT * FROM trip_group WHERE id = :groupId AND userId = :userId")
    public abstract LiveData<TripGroupEntity> observeByIdForUser(long groupId, String userId);

    @Query("SELECT * FROM trip_group WHERE id = :groupId")
    public abstract TripGroupEntity getByIdOnce(long groupId);

    @Query("SELECT * FROM trip_group WHERE id = :groupId AND userId = :userId")
    public abstract TripGroupEntity getByIdOnceForUser(long groupId, String userId);

    @Insert
    public abstract long insert(TripGroupEntity entity);

    @Update
    public abstract void update(TripGroupEntity entity);

    @Delete
    public abstract void delete(TripGroupEntity entity);

    @Query("DELETE FROM trip_group WHERE id = :groupId")
    public abstract void deleteById(long groupId);

    @Query("UPDATE trip_group SET userId = :userId, updatedAt = :updatedAt, dirty = 1 WHERE userId = ''")
    public abstract int claimLegacy(String userId, long updatedAt);

    @Query("SELECT * FROM trip_group WHERE uuid = :uuid LIMIT 1")
    public abstract TripGroupEntity getByUuidOnce(String uuid);

    @Query("SELECT * FROM trip_group WHERE userId = :userId ORDER BY createdAt ASC")
    public abstract List<TripGroupEntity> getAllForUserOnce(String userId);

    @Query("UPDATE trip_group SET dirty = 0 WHERE uuid = :uuid")
    public abstract int clearDirtyByUuid(String uuid);

    @Query("DELETE FROM trip_group WHERE uuid = :uuid")
    public abstract void deleteByUuid(String uuid);

    @Query("INSERT OR IGNORE INTO tombstone(uuid, entityTable, deletedAt) "
            + "SELECT uuid, 'trip_group', :deletedAt FROM trip_group WHERE id = :groupId AND uuid <> ''")
    public abstract void insertGroupTombstone(long groupId, long deletedAt);

    @Query("INSERT OR IGNORE INTO tombstone(uuid, entityTable, deletedAt) "
            + "SELECT uuid, 'candidate', :deletedAt FROM candidate WHERE groupId = :groupId AND uuid <> ''")
    public abstract void insertCandidateTombstonesForGroup(long groupId, long deletedAt);

    @Query("INSERT OR IGNORE INTO tombstone(uuid, entityTable, deletedAt) "
            + "SELECT p.uuid, 'place', :deletedAt FROM place p "
            + "JOIN candidate c ON p.candidateId = c.id WHERE c.groupId = :groupId AND p.uuid <> ''")
    public abstract void insertPlaceTombstonesForGroup(long groupId, long deletedAt);

    @Query("INSERT OR IGNORE INTO tombstone(uuid, entityTable, deletedAt) "
            + "SELECT b.uuid, 'budget_item', :deletedAt FROM budget_item b "
            + "JOIN candidate c ON b.candidateId = c.id WHERE c.groupId = :groupId AND b.uuid <> ''")
    public abstract void insertBudgetTombstonesForGroup(long groupId, long deletedAt);

    @Transaction
    public void deleteWithTombstones(long groupId, long deletedAt) {
        insertGroupTombstone(groupId, deletedAt);
        insertCandidateTombstonesForGroup(groupId, deletedAt);
        insertPlaceTombstonesForGroup(groupId, deletedAt);
        insertBudgetTombstonesForGroup(groupId, deletedAt);
        deleteById(groupId);
    }
}
