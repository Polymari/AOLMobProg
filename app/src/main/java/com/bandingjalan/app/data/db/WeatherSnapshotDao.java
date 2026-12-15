package com.bandingjalan.app.data.db;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

@Dao
public interface WeatherSnapshotDao {
    @Query("SELECT * FROM weather_snapshot WHERE candidateId = :candidateId ORDER BY date ASC")
    LiveData<List<WeatherSnapshotEntity>> observeForCandidate(long candidateId);

    @Query("SELECT * FROM weather_snapshot WHERE candidateId = :candidateId ORDER BY date ASC")
    List<WeatherSnapshotEntity> getForCandidateOnce(long candidateId);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsertAll(List<WeatherSnapshotEntity> snapshots);

    @Query("UPDATE weather_snapshot SET updatedAt = :updatedAt, dirty = 1 WHERE candidateId IN "
            + "(SELECT c.id FROM candidate c JOIN trip_group g ON c.groupId = g.id WHERE g.userId = :userId)")
    int markDirtyForGroupUser(String userId, long updatedAt);

    @Query("SELECT w.* FROM weather_snapshot w JOIN candidate c ON w.candidateId = c.id "
            + "JOIN trip_group g ON c.groupId = g.id WHERE g.userId = :userId ORDER BY w.date ASC")
    List<WeatherSnapshotEntity> getForUserOnce(String userId);

    @Query("UPDATE weather_snapshot SET dirty = 0 WHERE candidateId = :candidateId AND date = :date")
    int clearDirty(long candidateId, String date);

    @Query("DELETE FROM weather_snapshot WHERE candidateId = :candidateId AND date = :date")
    void deleteForCandidateDate(long candidateId, String date);
}
