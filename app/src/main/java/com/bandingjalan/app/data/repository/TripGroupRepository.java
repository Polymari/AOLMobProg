package com.bandingjalan.app.data.repository;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;

import com.bandingjalan.app.data.db.TripGroupDao;
import com.bandingjalan.app.data.db.TripGroupEntity;
import com.bandingjalan.app.domain.Scoring;

import java.util.List;
import java.util.Set;

/** Trip groups CRUD with validation, cascading deletes, and tombstones. */
public final class TripGroupRepository {
    private final TripGroupDao tripGroupDao;
    private final HomeRepository.UserIdSupplier currentUserId;

    public TripGroupRepository(
            @NonNull TripGroupDao tripGroupDao,
            @NonNull HomeRepository.UserIdSupplier currentUserId
    ) {
        this.tripGroupDao = tripGroupDao;
        this.currentUserId = currentUserId;
    }

    @NonNull
    public LiveData<List<TripGroupEntity>> observeGroups() {
        return tripGroupDao.observeAllForUser(currentUserId.getUserId());
    }

    @NonNull
    public LiveData<TripGroupEntity> observeGroup(long groupId) {
        return tripGroupDao.observeByIdForUser(groupId, currentUserId.getUserId());
    }

    @Nullable
    public TripGroupEntity groupOnce(long groupId) {
        return tripGroupDao.getByIdOnceForUser(groupId, currentUserId.getUserId());
    }

    public long create(@NonNull String name, int peopleCount, long totalBudget, @NonNull Set<String> tags) {
        validate(name, peopleCount, totalBudget);
        long now = System.currentTimeMillis();
        return tripGroupDao.insert(new TripGroupEntity(
                name.trim(),
                peopleCount,
                totalBudget,
                Scoring.tagsToCsv(tags),
                now,
                currentUserId.getUserId(),
                now,
                1
        ));
    }

    public void update(long groupId, @NonNull String name, int peopleCount, long totalBudget, @NonNull Set<String> tags) {
        validate(name, peopleCount, totalBudget);
        String userId = currentUserId.getUserId();
        TripGroupEntity existing = tripGroupDao.getByIdOnceForUser(groupId, userId);
        if (existing == null) {
            throw new IllegalArgumentException("Trip-group tidak ditemukan.");
        }
        String resolvedUserId = existing.userId.trim().isEmpty() ? userId : existing.userId;
        tripGroupDao.update(new TripGroupEntity(
                existing.id,
                name.trim(),
                peopleCount,
                totalBudget,
                Scoring.tagsToCsv(tags),
                existing.createdAt,
                existing.uuid,
                resolvedUserId,
                System.currentTimeMillis(),
                1
        ));
    }

    public void delete(long groupId) {
        if (tripGroupDao.getByIdOnceForUser(groupId, currentUserId.getUserId()) == null) {
            return;
        }
        tripGroupDao.deleteWithTombstones(groupId, System.currentTimeMillis());
    }

    private static void validate(@NonNull String name, int peopleCount, long totalBudget) {
        if (name.trim().isEmpty()) throw new IllegalArgumentException("Nama trip-group wajib diisi.");
        if (peopleCount < 1) throw new IllegalArgumentException("Jumlah orang minimal 1.");
        if (totalBudget <= 0L) throw new IllegalArgumentException("Total budget harus lebih dari Rp0.");
    }
}
