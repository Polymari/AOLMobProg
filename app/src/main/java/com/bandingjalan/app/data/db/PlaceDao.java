package com.bandingjalan.app.data.db;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Transaction;
import androidx.room.Update;

import java.util.List;

@Dao
public abstract class PlaceDao {
    @Query("SELECT * FROM place WHERE candidateId = :candidateId ORDER BY id ASC")
    public abstract LiveData<List<PlaceEntity>> observeForCandidate(long candidateId);

    @Query("SELECT * FROM place WHERE candidateId = :candidateId ORDER BY id ASC")
    public abstract List<PlaceEntity> getForCandidateOnce(long candidateId);

    @Query("SELECT COALESCE(SUM(estCost), 0) FROM place WHERE candidateId = :candidateId")
    public abstract LiveData<Long> observeCostSum(long candidateId);

    @Query("SELECT COALESCE(SUM(estCost), 0) FROM place WHERE candidateId = :candidateId")
    public abstract long costSumOnce(long candidateId);

    @Insert
    public abstract long insert(PlaceEntity entity);

    @Update
    public abstract void update(PlaceEntity entity);

    @Query("DELETE FROM place WHERE id = :placeId")
    public abstract void deleteById(long placeId);

    @Query("UPDATE place SET updatedAt = :updatedAt, dirty = 1 WHERE candidateId IN "
            + "(SELECT c.id FROM candidate c JOIN trip_group g ON c.groupId = g.id WHERE g.userId = :userId)")
    public abstract int markDirtyForGroupUser(String userId, long updatedAt);

    @Query("SELECT * FROM place WHERE uuid = :uuid LIMIT 1")
    public abstract PlaceEntity getByUuidOnce(String uuid);

    @Query("SELECT p.* FROM place p JOIN candidate c ON p.candidateId = c.id "
            + "JOIN trip_group g ON c.groupId = g.id WHERE g.userId = :userId ORDER BY p.id ASC")
    public abstract List<PlaceEntity> getForUserOnce(String userId);

    @Query("UPDATE place SET dirty = 0 WHERE uuid = :uuid")
    public abstract int clearDirtyByUuid(String uuid);

    @Query("DELETE FROM place WHERE uuid = :uuid")
    public abstract void deleteByUuid(String uuid);

    @Query("INSERT OR IGNORE INTO tombstone(uuid, entityTable, deletedAt) "
            + "SELECT uuid, 'place', :deletedAt FROM place WHERE id = :placeId AND uuid <> ''")
    public abstract void insertPlaceTombstone(long placeId, long deletedAt);

    @Transaction
    public void deleteWithTombstone(long placeId, long deletedAt) {
        insertPlaceTombstone(placeId, deletedAt);
        deleteById(placeId);
    }
}
