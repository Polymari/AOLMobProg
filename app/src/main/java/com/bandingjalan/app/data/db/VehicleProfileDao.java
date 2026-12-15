package com.bandingjalan.app.data.db;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

@Dao
public interface VehicleProfileDao {
    @Query("SELECT * FROM vehicle_profile WHERE userId = :userId ORDER BY id ASC LIMIT 1")
    LiveData<VehicleProfileEntity> observeForUser(String userId);

    @Query("SELECT * FROM vehicle_profile WHERE userId = :userId ORDER BY id ASC LIMIT 1")
    VehicleProfileEntity getForUserOnce(String userId);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    long upsert(VehicleProfileEntity entity);

    @Query("DELETE FROM vehicle_profile")
    void clear();

    @Query("DELETE FROM vehicle_profile WHERE userId = :userId")
    void clearForUser(String userId);

    @Query("UPDATE vehicle_profile SET userId = :userId, updatedAt = :updatedAt, dirty = 1 WHERE userId = ''")
    int claimLegacy(String userId, long updatedAt);

    @Query("UPDATE vehicle_profile SET dirty = 0 WHERE userId = :userId")
    int clearDirtyForUser(String userId);
}
