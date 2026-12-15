package com.bandingjalan.app.data.db;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Transaction;

import java.util.List;

@Dao
public abstract class DecisionDao {
    @Query("SELECT * FROM decision WHERE groupId = :groupId ORDER BY createdAt DESC LIMIT 1")
    public abstract LiveData<DecisionEntity> observeForGroup(long groupId);

    @Query("SELECT * FROM decision ORDER BY createdAt DESC")
    public abstract LiveData<List<DecisionEntity>> observeAll();

    @Query("SELECT * FROM decision WHERE groupId = :groupId ORDER BY createdAt DESC LIMIT 1")
    public abstract DecisionEntity getForGroupOnce(long groupId);

    @Query("DELETE FROM decision WHERE groupId = :groupId")
    public abstract void deleteForGroup(long groupId);

    @Query("UPDATE decision SET updatedAt = :updatedAt, dirty = 1 WHERE groupId IN "
            + "(SELECT id FROM trip_group WHERE userId = :userId)")
    public abstract int markDirtyForGroupUser(String userId, long updatedAt);

    @Query("SELECT * FROM decision WHERE groupId IN (SELECT id FROM trip_group WHERE userId = :userId)")
    public abstract List<DecisionEntity> getAllForUserOnce(String userId);

    @Query("UPDATE decision SET dirty = 0 WHERE groupId = :groupId")
    public abstract int clearDirtyForGroup(long groupId);

    @Insert
    public abstract long insert(DecisionEntity entity);

    @Transaction
    public long replaceDecision(DecisionEntity entity) {
        deleteForGroup(entity.groupId);
        return insert(entity);
    }
}
