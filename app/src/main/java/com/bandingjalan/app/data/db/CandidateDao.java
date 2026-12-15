package com.bandingjalan.app.data.db;

import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;

import java.util.List;

@Dao
public interface CandidateDao {
    @Query("SELECT * FROM candidate WHERE groupId = :groupId ORDER BY createdAt ASC, id ASC")
    LiveData<List<CandidateEntity>> observeForGroup(long groupId);

    @Query("SELECT * FROM candidate WHERE id = :candidateId")
    LiveData<CandidateEntity> observeById(long candidateId);

    @Query("SELECT * FROM candidate WHERE id = :candidateId")
    CandidateEntity getByIdOnce(long candidateId);

    @Query("SELECT * FROM candidate WHERE groupId = :groupId")
    List<CandidateEntity> getForGroupOnce(long groupId);

    @Insert
    long insert(CandidateEntity entity);

    @Update
    void update(CandidateEntity entity);

    @Query("UPDATE candidate SET distanceM = :distanceM, durationS = :durationS, "
            + "updatedAt = :updatedAt, dirty = 1 WHERE id = :candidateId")
    void updateDistanceDuration(long candidateId, @Nullable Double distanceM, @Nullable Double durationS, long updatedAt);

    @Query("UPDATE candidate SET activityTags = :tagsCsv, updatedAt = :updatedAt, dirty = 1 WHERE id = :candidateId")
    void updateTags(long candidateId, String tagsCsv, long updatedAt);

    @Query("UPDATE candidate SET expectedCrowd = :crowd, updatedAt = :updatedAt, dirty = 1 WHERE id = :candidateId")
    void updateCrowd(long candidateId, @Nullable Integer crowd, long updatedAt);

    @Query("UPDATE candidate SET lat = :lat, lng = :lng, admin1 = :admin1, source = :source, "
            + "updatedAt = :updatedAt, dirty = 1 WHERE id = :candidateId")
    void updateAttachedCoords(
            long candidateId,
            double lat,
            double lng,
            @Nullable String admin1,
            String source,
            long updatedAt
    );

    @Query("UPDATE candidate SET updatedAt = :updatedAt, dirty = 1 WHERE groupId IN "
            + "(SELECT id FROM trip_group WHERE userId = :userId)")
    int markDirtyForGroupUser(String userId, long updatedAt);

    @Query("SELECT * FROM candidate WHERE uuid = :uuid LIMIT 1")
    CandidateEntity getByUuidOnce(String uuid);

    @Query("SELECT c.* FROM candidate c JOIN trip_group g ON c.groupId = g.id "
            + "WHERE g.userId = :userId ORDER BY c.createdAt ASC, c.id ASC")
    List<CandidateEntity> getForUserOnce(String userId);

    @Query("UPDATE candidate SET dirty = 0 WHERE uuid = :uuid")
    int clearDirtyByUuid(String uuid);

    @Query("DELETE FROM candidate WHERE uuid = :uuid")
    void deleteByUuid(String uuid);
}
