package com.bandingjalan.app.data.db;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

@Dao
public interface TombstoneDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    void insertAll(List<TombstoneEntity> tombstones);

    @Query("SELECT * FROM tombstone ORDER BY deletedAt ASC")
    List<TombstoneEntity> getAllOnce();

    @Query("DELETE FROM tombstone WHERE uuid = :uuid AND entityTable = :entityTable")
    void deleteByUuid(String uuid, String entityTable);
}
