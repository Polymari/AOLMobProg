package com.bandingjalan.app.data.db;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Transaction;
import androidx.room.Update;

import java.util.List;

@Dao
public abstract class BudgetItemDao {
    @Query("SELECT * FROM budget_item WHERE candidateId = :candidateId ORDER BY id ASC")
    public abstract LiveData<List<BudgetItemEntity>> observeForCandidate(long candidateId);

    @Query("SELECT * FROM budget_item WHERE candidateId = :candidateId ORDER BY id ASC")
    public abstract List<BudgetItemEntity> getForCandidateOnce(long candidateId);

    @Query("SELECT COALESCE(SUM(estCost * qty), 0) FROM budget_item WHERE candidateId = :candidateId")
    public abstract LiveData<Long> observeCostSum(long candidateId);

    @Query("SELECT COALESCE(SUM(estCost * qty), 0) FROM budget_item WHERE candidateId = :candidateId")
    public abstract long costSumOnce(long candidateId);

    @Query("SELECT * FROM budget_item WHERE id = :itemId")
    public abstract BudgetItemEntity getByIdOnce(long itemId);

    @Insert
    public abstract long insert(BudgetItemEntity entity);

    @Update
    public abstract void update(BudgetItemEntity entity);

    @Query("DELETE FROM budget_item WHERE id = :itemId")
    public abstract void deleteById(long itemId);

    @Query("UPDATE budget_item SET updatedAt = :updatedAt, dirty = 1 WHERE candidateId IN "
            + "(SELECT c.id FROM candidate c JOIN trip_group g ON c.groupId = g.id WHERE g.userId = :userId)")
    public abstract int markDirtyForGroupUser(String userId, long updatedAt);

    @Query("SELECT * FROM budget_item WHERE uuid = :uuid LIMIT 1")
    public abstract BudgetItemEntity getByUuidOnce(String uuid);

    @Query("SELECT b.* FROM budget_item b JOIN candidate c ON b.candidateId = c.id "
            + "JOIN trip_group g ON c.groupId = g.id WHERE g.userId = :userId ORDER BY b.id ASC")
    public abstract List<BudgetItemEntity> getForUserOnce(String userId);

    @Query("UPDATE budget_item SET dirty = 0 WHERE uuid = :uuid")
    public abstract int clearDirtyByUuid(String uuid);

    @Query("DELETE FROM budget_item WHERE uuid = :uuid")
    public abstract void deleteByUuid(String uuid);

    @Query("INSERT OR IGNORE INTO tombstone(uuid, entityTable, deletedAt) "
            + "SELECT uuid, 'budget_item', :deletedAt FROM budget_item WHERE id = :itemId AND uuid <> ''")
    public abstract void insertBudgetTombstone(long itemId, long deletedAt);

    @Transaction
    public void deleteWithTombstone(long itemId, long deletedAt) {
        insertBudgetTombstone(itemId, deletedAt);
        deleteById(itemId);
    }
}
