package com.bandingjalan.app.data.sync

/**
 * FA-3 sync core (FullApp spec §5.3/§5.4): last-write-wins merge planning
 * over Room rows projected as [SyncRecord]s. This layer is transport-free —
 * the live Supabase/Postgrest [RemoteDataSource] lands when the user's
 * project keys exist (§11); until then [FakeRemoteDataSource] exercises the
 * full lifecycle in tests. Sync is never on a user-visible path: failures
 * simply leave `dirty` flags set for the next trigger.
 */
data class SyncRecord(
    val table: String,
    val uuid: String,
    val updatedAt: Long,
    val dirty: Boolean = false,
    val deleted: Boolean = false,
    /** Opaque row payload; the Room mapping layer fills this in FA-3 wiring. */
    val payload: String = "",
) {
    val key: String get() = "$table|$uuid"
}

interface RemoteDataSource {
    /** Rows for [userId] changed after [sinceEpochMs], oldest first. */
    suspend fun pull(userId: String, sinceEpochMs: Long): List<SyncRecord>

    /** Upsert [records] for [userId]; returns how many were accepted (LWW). */
    suspend fun push(userId: String, records: List<SyncRecord>): Int
}

/**
 * In-memory remote double: same LWW acceptance rule as the planner, so unit
 * tests cover the dirty lifecycle end to end without a network.
 */
class FakeRemoteDataSource : RemoteDataSource {
    private data class Stored(val userId: String, val record: SyncRecord)

    private val store = LinkedHashMap<String, Stored>()

    override suspend fun pull(userId: String, sinceEpochMs: Long): List<SyncRecord> =
        store.values
            .filter { it.userId == userId && it.record.updatedAt > sinceEpochMs }
            .map { it.record }
            .sortedBy { it.updatedAt }

    override suspend fun push(userId: String, records: List<SyncRecord>): Int {
        var accepted = 0
        for (record in records) {
            val k = "$userId|${record.key}"
            val existing = store[k]
            if (existing == null || record.updatedAt >= existing.record.updatedAt) {
                store[k] = Stored(userId, record)
                accepted++
            }
        }
        return accepted
    }

    /** Test inspection helper: all stored rows for a user. */
    fun allFor(userId: String): List<SyncRecord> =
        store.values.filter { it.userId == userId }.map { it.record }
}

data class SyncPlan(
    /** Dirty local rows to push (local wins ties, spec §5.3). */
    val push: List<SyncRecord>,
    /** Remote rows (incl. tombstones) newer than local — caller applies to Room. */
    val apply: List<SyncRecord>,
)

object SyncPlanner {
    fun plan(
        local: List<SyncRecord>,
        remote: List<SyncRecord>,
        tombstones: List<SyncRecord>,
    ): SyncPlan {
        val localByKey = local.associateBy { it.key }
        val remoteByKey = remote.associateBy { it.key }
        val tombstoneByKey = tombstones.associateBy { it.key }

        // Remote wins only when strictly newer; a newer local tombstone
        // suppresses an older remote row for the same key.
        val apply = remote.filter { r ->
            val l = localByKey[r.key]
            val t = tombstoneByKey[r.key]
            when {
                r.deleted -> l == null || r.updatedAt > l.updatedAt
                t != null && t.updatedAt >= r.updatedAt -> false
                l == null -> true
                else -> r.updatedAt > l.updatedAt
            }
        }

        // Push dirty rows unless a strictly newer remote row exists
        // (that row will be applied instead; local change is superseded).
        val push = local.filter { l ->
            if (!l.dirty || l.deleted) return@filter false
            val r = remoteByKey[l.key]
            r == null || l.updatedAt >= r.updatedAt
        }

        // Parents before children on push (spec §5.3): trip_group first.
        val orderedPush = push.sortedBy { tableRank(it.table) }
        return SyncPlan(push = orderedPush, apply = apply.sortedBy { it.updatedAt })
    }

    /** After a successful push the caller clears dirty flags in Room. */
    fun markPushed(records: List<SyncRecord>): List<SyncRecord> =
        records.map { it.copy(dirty = false) }

    private fun tableRank(table: String): Int = when (table) {
        "trip_group" -> 0
        "candidate" -> 1
        "place", "budget_item" -> 2
        else -> 3
    }
}

data class SyncOutcome(
    val plan: SyncPlan,
    val acceptedPushes: Int,
    /** Dirty-cleared copies of pushed rows, ready for the caller to persist. */
    val pushedClean: List<SyncRecord>,
    val newLastPullAt: Long,
)

class SyncEngine(private val remote: RemoteDataSource) {
    /**
     * One sync pass: pull → plan → push first → report what to apply.
     * Room writes stay with the caller (needs per-table mappers); the
     * engine guarantees ordering and LWW decisions. Any transport failure
     * propagates as-is — callers leave dirty flags untouched (spec §5.3).
     */
    suspend fun syncOnce(
        userId: String,
        local: List<SyncRecord>,
        tombstones: List<SyncRecord>,
        lastPullAt: Long,
    ): SyncOutcome {
        val remoteRows = remote.pull(userId, lastPullAt)
        val plan = SyncPlanner.plan(local, remoteRows, tombstones)
        val accepted = if (plan.push.isEmpty()) 0 else remote.push(userId, plan.push)
        val newSince = maxOf(
            lastPullAt,
            remoteRows.maxOfOrNull { it.updatedAt } ?: lastPullAt,
            plan.push.maxOfOrNull { it.updatedAt } ?: lastPullAt,
        )
        return SyncOutcome(
            plan = plan,
            acceptedPushes = accepted,
            pushedClean = SyncPlanner.markPushed(plan.push),
            newLastPullAt = newSince,
        )
    }
}
