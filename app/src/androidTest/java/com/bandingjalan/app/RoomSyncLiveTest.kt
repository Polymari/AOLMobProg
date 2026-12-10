package com.bandingjalan.app.data.sync

import android.content.Context
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.bandingjalan.app.data.db.BandingJalanDatabase
import com.bandingjalan.app.data.db.BudgetItemEntity
import com.bandingjalan.app.data.db.CandidateEntity
import com.bandingjalan.app.data.db.DecisionEntity
import com.bandingjalan.app.data.db.PlaceEntity
import com.bandingjalan.app.data.db.TripGroupEntity
import com.bandingjalan.app.data.db.WeatherSnapshotEntity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * FA-3 live apply step: remote records land in Room with local FKs resolved,
 * update in place by uuid, and remote tombstones delete + self-record.
 */
@RunWith(AndroidJUnit4::class)
class RoomSyncLiveTest {

    private lateinit var db: BandingJalanDatabase
    private lateinit var runner: RoomSyncRunner

    private val group = TripGroupEntity(
        name = "RemoteTrip", peopleCount = 4, totalBudget = 800_000L,
        activityTags = "alam,kuliner", createdAt = 1_000L,
        userId = "user-a", updatedAt = 2_000L,
    )
    private val candidate = CandidateEntity(
        groupId = 1L, source = "API", name = "Kota Bandung", admin1 = "Jawa Barat",
        lat = -6.9, lng = 107.6, distanceM = 123_600.0, durationS = 5_580.0,
        activityTags = "alam", expectedCrowd = 3, createdAt = 1_100L, updatedAt = 2_100L,
    )
    private val place = PlaceEntity(
        candidateId = 1L, name = "Farmhouse Lembang", category = "alam",
        estCost = 25_000L, source = "NOMINATIM", updatedAt = 2_200L,
    )
    private val budget = BudgetItemEntity(
        candidateId = 1L, label = "Bensin (perkiraan)", estCost = 103_000L,
        qty = 1, updatedAt = 2_300L,
    )
    private val weather = WeatherSnapshotEntity(
        candidateId = 1L, date = "2026-12-13", tempMin = 20.0, tempMax = 28.0,
        precipProb = 80, weatherCode = 61, fetchedAt = 2_400L, updatedAt = 2_400L,
    )
    private val decision = DecisionEntity(
        groupId = 1L, candidateId = 1L, plannedDate = "2026-12-13",
        createdAt = 2_500L, updatedAt = 2_500L,
    )

    private fun graphRecords(): List<SyncRecord> = listOf(
        SyncMappers.placeRecord(place, candidate.uuid),
        SyncMappers.budgetRecord(budget, candidate.uuid),
        SyncMappers.weatherRecord(weather, candidate.uuid),
        SyncMappers.decisionRecord(decision, group.uuid, candidate.uuid),
        SyncMappers.candidateRecord(candidate, group.uuid),
        SyncMappers.groupRecord(group),
    )

    @Before
    fun setUp() {
        val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, BandingJalanDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        runner = RoomSyncRunner(context, db, FakeRemoteDataSource())
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun applyRemoteGraphResolvesFksAndUpdatesInPlace() = runBlocking {
        val applied = runner.applyRemoteRecords(graphRecords(), "user-a")
        assertEquals(6, applied)

        val localGroup = db.tripGroupDao().getByUuidOnce(group.uuid)
        assertNotNull(localGroup)
        assertEquals("user-a", localGroup!!.userId)
        assertEquals(0, localGroup.dirty)

        val localCandidate = db.candidateDao().getByUuidOnce(candidate.uuid)
        assertNotNull(localCandidate)
        assertEquals(localGroup.id, localCandidate!!.groupId)
        assertEquals(123_600.0, localCandidate.distanceM)
        assertEquals(0, localCandidate.dirty)

        val localPlace = db.placeDao().getByUuidOnce(place.uuid)
        assertNotNull(localPlace)
        assertEquals(localCandidate.id, localPlace!!.candidateId)
        assertEquals(25_000L, localPlace.estCost)

        assertEquals(103_000L, db.budgetItemDao().costSumOnce(localCandidate.id))

        val localWeather = db.weatherSnapshotDao().getForCandidateOnce(localCandidate.id)
        assertEquals(1, localWeather.size)
        assertEquals(28.0, localWeather[0].tempMax)

        val localDecision = db.decisionDao().getForGroupOnce(localGroup.id)
        assertNotNull(localDecision)
        assertEquals("2026-12-13", localDecision!!.plannedDate)
        assertEquals(localCandidate.id, localDecision.candidateId)

        // Re-applying the same uuid updates in place (no duplicate row).
        val renamed = group.copy(name = "RemoteTrip2", updatedAt = 3_000L)
        val applied2 = runner.applyRemoteRecords(listOf(SyncMappers.groupRecord(renamed)), "user-a")
        assertEquals(1, applied2)
        val groups = db.tripGroupDao().getAllForUserOnce("user-a")
        assertEquals(1, groups.size)
        assertEquals("RemoteTrip2", groups[0].name)
        assertEquals(localGroup.id, groups[0].id)
    }

    @Test
    fun applyRemoteTombstoneDeletesAndRecordsLocally() = runBlocking {
        runner.applyRemoteRecords(graphRecords(), "user-a")
        assertNotNull(db.candidateDao().getByUuidOnce(candidate.uuid))

        val tombstone = SyncRecord(
            table = "candidate",
            uuid = candidate.uuid,
            updatedAt = 9_999L,
            deleted = true,
            payload = SyncMappers.toJson(mapOf("uuid" to candidate.uuid)),
        )
        val applied = runner.applyRemoteRecords(listOf(tombstone), "user-a")
        assertEquals(1, applied)

        assertNull(db.candidateDao().getByUuidOnce(candidate.uuid))
        assertNull(db.placeDao().getByUuidOnce(place.uuid)) // cascade

        val tombstones = db.tombstoneDao().getAllOnce()
        assertTrue(tombstones.any { it.uuid == candidate.uuid && it.entityTable == "candidate" && it.deletedAt == 9_999L })

        // Parent group survives a child tombstone.
        assertNotNull(db.tripGroupDao().getByUuidOnce(group.uuid))
    }
}
