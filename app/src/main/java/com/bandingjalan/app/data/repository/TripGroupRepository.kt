package com.bandingjalan.app.data.repository

import com.bandingjalan.app.data.db.TripGroupDao
import com.bandingjalan.app.data.db.TripGroupEntity
import com.bandingjalan.app.domain.tagsToCsv
import kotlinx.coroutines.flow.Flow

/**
 * Trip groups (FR-02): create/edit with validation, delete cascades in Room
 * (FR-13) and records tombstones for sync (FA-3, spec §5.4).
 *
 * FA-3 scoping: every read/write is filtered by [currentUserId] (D-FA5 — the
 * group carries user_id; children inherit through it). The default supplier
 * "" keeps pre-auth tests and the legacy (unclaimed) view working.
 */
class TripGroupRepository(
    private val tripGroupDao: TripGroupDao,
    private val currentUserId: () -> String = { "" },
) {
    fun observeGroups(): Flow<List<TripGroupEntity>> =
        tripGroupDao.observeAllForUser(currentUserId())

    fun observeGroup(groupId: Long): Flow<TripGroupEntity?> =
        tripGroupDao.observeByIdForUser(groupId, currentUserId())

    suspend fun groupOnce(groupId: Long): TripGroupEntity? =
        tripGroupDao.getByIdOnceForUser(groupId, currentUserId())

    suspend fun create(
        name: String,
        peopleCount: Int,
        totalBudget: Long,
        tags: Set<String>,
    ): Long {
        require(name.isNotBlank()) { "Nama trip-group wajib diisi." }
        require(peopleCount >= 1) { "Jumlah orang minimal 1." }
        require(totalBudget > 0) { "Total budget harus lebih dari Rp0." }
        val now = System.currentTimeMillis()
        return tripGroupDao.insert(
            TripGroupEntity(
                name = name.trim(),
                peopleCount = peopleCount,
                totalBudget = totalBudget,
                activityTags = tagsToCsv(tags),
                createdAt = now,
                userId = currentUserId(),
                updatedAt = now,
                dirty = 1,
            ),
        )
    }

    suspend fun update(
        groupId: Long,
        name: String,
        peopleCount: Int,
        totalBudget: Long,
        tags: Set<String>,
    ) {
        require(name.isNotBlank()) { "Nama trip-group wajib diisi." }
        require(peopleCount >= 1) { "Jumlah orang minimal 1." }
        require(totalBudget > 0) { "Total budget harus lebih dari Rp0." }
        val existing = tripGroupDao.getByIdOnceForUser(groupId, currentUserId())
            ?: throw IllegalArgumentException("Trip-group tidak ditemukan.")
        tripGroupDao.update(
            existing.copy(
                name = name.trim(),
                peopleCount = peopleCount,
                totalBudget = totalBudget,
                activityTags = tagsToCsv(tags),
                // Claim legacy rows on first edit by a signed-in user.
                userId = existing.userId.ifBlank { currentUserId() },
                updatedAt = System.currentTimeMillis(),
                dirty = 1,
            ),
        )
    }

    /**
     * Delete cascades to candidates, places, budgets, snapshots, decision
     * (FR-13); FA-3: tombstones for the group and every synced child are
     * inserted first so the delete can propagate on the next pull (spec §5.4).
     * Scoped: another user's group cannot be deleted through this repository.
     */
    suspend fun delete(groupId: Long) {
        tripGroupDao.getByIdOnceForUser(groupId, currentUserId()) ?: return
        tripGroupDao.deleteWithTombstones(groupId, System.currentTimeMillis())
    }
}
