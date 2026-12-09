package com.bandingjalan.app

import com.bandingjalan.app.data.sync.FakeRemoteDataSource
import com.bandingjalan.app.data.sync.SyncEngine
import com.bandingjalan.app.data.sync.SyncPlanner
import com.bandingjalan.app.data.sync.SyncRecord
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** FA-3 sync planner + fake-remote lifecycle (spec §10, no network). */
class SyncEngineTest {

    private fun rec(
        table: String = "trip_group",
        uuid: String = "u1",
        updatedAt: Long,
        dirty: Boolean = false,
        deleted: Boolean = false,
    ) = SyncRecord(table, uuid, updatedAt, dirty, deleted)

    @Test
    fun `dirty local row without remote is pushed`() {
        val plan = SyncPlanner.plan(
            local = listOf(rec(updatedAt = 100, dirty = true)),
            remote = emptyList(),
            tombstones = emptyList(),
        )
        assertEquals(1, plan.push.size)
        assertTrue(plan.apply.isEmpty())
    }

    @Test
    fun `clean local row without remote is not pushed`() {
        val plan = SyncPlanner.plan(
            local = listOf(rec(updatedAt = 100, dirty = false)),
            remote = emptyList(),
            tombstones = emptyList(),
        )
        assertTrue(plan.push.isEmpty())
    }

    @Test
    fun `strictly newer remote is applied and older dirty local is superseded`() {
        val plan = SyncPlanner.plan(
            local = listOf(rec(updatedAt = 100, dirty = true)),
            remote = listOf(rec(updatedAt = 200)),
            tombstones = emptyList(),
        )
        assertEquals(1, plan.apply.size)
        assertTrue(plan.push.isEmpty())
    }

    @Test
    fun `tie on updatedAt keeps local dirty change (local wins)`() {
        val plan = SyncPlanner.plan(
            local = listOf(rec(updatedAt = 100, dirty = true)),
            remote = listOf(rec(updatedAt = 100)),
            tombstones = emptyList(),
        )
        assertEquals(1, plan.push.size)
        assertTrue(plan.apply.isEmpty())
    }

    @Test
    fun `remote row without local counterpart is applied`() {
        val plan = SyncPlanner.plan(
            local = emptyList(),
            remote = listOf(rec(updatedAt = 50)),
            tombstones = emptyList(),
        )
        assertEquals(1, plan.apply.size)
    }

    @Test
    fun `newer tombstone suppresses older remote row`() {
        val plan = SyncPlanner.plan(
            local = listOf(rec(updatedAt = 100)),
            remote = listOf(rec(updatedAt = 150)),
            tombstones = listOf(rec(updatedAt = 300, deleted = true)),
        )
        assertTrue(plan.apply.isEmpty())
    }

    @Test
    fun `remote row newer than tombstone is applied`() {
        val plan = SyncPlanner.plan(
            local = listOf(rec(updatedAt = 100)),
            remote = listOf(rec(updatedAt = 400)),
            tombstones = listOf(rec(updatedAt = 300, deleted = true)),
        )
        assertEquals(1, plan.apply.size)
    }

    @Test
    fun `remote tombstone newer than local is applied as deletion`() {
        val plan = SyncPlanner.plan(
            local = listOf(rec(updatedAt = 100)),
            remote = listOf(rec(updatedAt = 200, deleted = true)),
            tombstones = emptyList(),
        )
        assertEquals(1, plan.apply.size)
        assertTrue(plan.apply.single().deleted)
    }

    @Test
    fun `markPushed clears dirty`() {
        val cleaned = SyncPlanner.markPushed(listOf(rec(updatedAt = 10, dirty = true)))
        assertEquals(false, cleaned.single().dirty)
        assertEquals(10L, cleaned.single().updatedAt)
    }

    @Test
    fun `push is ordered parents before children`() {
        val plan = SyncPlanner.plan(
            local = listOf(
                rec(table = "budget_item", uuid = "b1", updatedAt = 10, dirty = true),
                rec(table = "candidate", uuid = "c1", updatedAt = 10, dirty = true),
                rec(table = "trip_group", uuid = "g1", updatedAt = 10, dirty = true),
            ),
            remote = emptyList(),
            tombstones = emptyList(),
        )
        assertEquals(listOf("trip_group", "candidate", "budget_item"), plan.push.map { it.table })
    }

    @Test
    fun `fake remote lifecycle - engine pushes dirty once then stays clean`() = runTest {
        val remote = FakeRemoteDataSource()
        val engine = SyncEngine(remote)
        val local = listOf(rec(updatedAt = 100, dirty = true))

        val first = engine.syncOnce("user-a", local, emptyList(), lastPullAt = 0)
        assertEquals(1, first.acceptedPushes)
        assertEquals(1, remote.allFor("user-a").size)
        assertEquals(false, first.pushedClean.single().dirty)
        assertEquals(100L, first.newLastPullAt)

        // Second pass with cleaned rows: nothing to push, nothing to apply.
        val second = engine.syncOnce("user-a", first.pushedClean, emptyList(), first.newLastPullAt)
        assertEquals(0, second.acceptedPushes)
        assertTrue(second.plan.push.isEmpty())
        assertTrue(second.plan.apply.isEmpty())
    }

    @Test
    fun `fake remote rejects older push (LWW)`() = runTest {
        val remote = FakeRemoteDataSource()
        assertEquals(1, remote.push("user-a", listOf(rec(updatedAt = 200, dirty = true))))
        assertEquals(0, remote.push("user-a", listOf(rec(updatedAt = 100, dirty = true))))
        assertEquals(200L, remote.allFor("user-a").single().updatedAt)
    }

    @Test
    fun `pull is scoped per user`() = runTest {
        val remote = FakeRemoteDataSource()
        remote.push("user-a", listOf(rec(uuid = "a1", updatedAt = 10, dirty = true)))
        remote.push("user-b", listOf(rec(uuid = "b1", updatedAt = 10, dirty = true)))
        assertEquals(listOf("a1"), remote.pull("user-a", 0).map { it.uuid })
        assertEquals(listOf("b1"), remote.pull("user-b", 0).map { it.uuid })
    }
}
