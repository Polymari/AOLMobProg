package com.bandingjalan.app.data.db;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

@Dao
public interface HomeOriginDao {
    @Query("SELECT * FROM home_origin WHERE userId = :userId ORDER BY id ASC LIMIT 1")
    LiveData<HomeOriginEntity> observeForUser(String userId);

    @Query("SELECT * FROM home_origin WHERE userId = :userId ORDER BY id ASC LIMIT 1")
    HomeOriginEntity getForUserOnce(String userId);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    long upsert(HomeOriginEntity entity);

    @Query("DELETE FROM home_origin")
    void clear();

    @Query("DELETE FROM home_origin WHERE userId = :userId")
    void clearForUser(String userId);

    @Query("UPDATE home_origin SET userId = :userId, updatedAt = :updatedAt, dirty = 1 WHERE userId = ''")
    int claimLegacy(String userId, long updatedAt);

    @Query("UPDATE home_origin SET dirty = 0 WHERE userId = :userId")
    int clearDirtyForUser(String userId);
}
