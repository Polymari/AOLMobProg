package com.bandingjalan.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.bandingjalan.app.data.db.BandingJalanDatabase
import com.bandingjalan.app.data.db.BudgetItemEntity
import com.bandingjalan.app.data.db.CandidateEntity
import com.bandingjalan.app.data.db.DecisionEntity
import com.bandingjalan.app.data.db.PlaceEntity
import com.bandingjalan.app.data.db.SOURCE_MANUAL
import com.bandingjalan.app.data.db.TripGroupEntity
import com.bandingjalan.app.data.db.WeatherSnapshotEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Room integrity (FR-13 + TestPlan): cascade delete leaves no orphans, cost
 * sums are exact, and snapshot REPLACE on (candidate, date) never duplicates.
 * Runs on device/emulator via connectedDebugAndroidTest when available.
 */
@RunWith(AndroidJUnit4::class)
class RoomCascadeTest {

    private lateinit var database: BandingJalanDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, BandingJalanDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun cascadeDelete_removesCandidatesPlacesBudgetsSnapshotsDecision() = runBlocking {
        val groupId = database.tripGroupDao().insert(
            TripGroupEntity(name = "Keluarga", peopleCount = 4, totalBudget = 800_000L, createdAt = 1L),
        )
        val candidateId = database.candidateDao().insert(
            CandidateEntity(groupId = groupId, source = SOURCE_MANUAL, name = "Bandung", createdAt = 2L),
        )
        database.placeDao().insert(
            PlaceEntity(candidateId = candidateId, name = "Farmhouse", category = "family-friendly", estCost = 25_000L),
        )
        database.budgetItemDao().insert(
            BudgetItemEntity(candidateId = candidateId, label = "Bensin", estCost = 100_000L, qty = 2),
        )
        database.weatherSnapshotDao().upsertAll(
            listOf(WeatherSnapshotEntity(candidateId = candidateId, date = "2026-12-13", fetchedAt = 3L)),
        )
        database.decisionDao().insert(
            DecisionEntity(groupId = groupId, candidateId = candidateId, plannedDate = "2026-12-13", createdAt = 4L),
        )

        assertEquals(200_000L, database.budgetItemDao().costSumOnce(candidateId))
        assertEquals(25_000L, database.placeDao().costSumOnce(candidateId))

        database.tripGroupDao().deleteById(groupId)

        assertTrue(database.candidateDao().observeForGroup(groupId).first().isEmpty())
        assertTrue(database.placeDao().observeForCandidate(candidateId).first().isEmpty())
        assertTrue(database.budgetItemDao().observeForCandidate(candidateId).first().isEmpty())
        assertTrue(database.weatherSnapshotDao().observeForCandidate(candidateId).first().isEmpty())
        assertEquals(null, database.decisionDao().getForGroupOnce(groupId))
    }

    @Test
    fun weatherUpsert_sameDateReplacesInsteadOfDuplicating() = runBlocking {
        val groupId = database.tripGroupDao().insert(
            TripGroupEntity(name = "G", peopleCount = 2, totalBudget = 100_000L, createdAt = 1L),
        )
        val candidateId = database.candidateDao().insert(
            CandidateEntity(groupId = groupId, source = SOURCE_MANUAL, name = "Bogor", createdAt = 2L),
        )
        database.weatherSnapshotDao().upsertAll(
            listOf(WeatherSnapshotEntity(candidateId = candidateId, date = "2026-12-13", tempMax = 28.0, fetchedAt = 3L)),
        )
        database.weatherSnapshotDao().upsertAll(
            listOf(WeatherSnapshotEntity(candidateId = candidateId, date = "2026-12-13", tempMax = 30.0, fetchedAt = 4L)),
        )
        val snapshots = database.weatherSnapshotDao().getForCandidateOnce(candidateId)
        assertEquals(1, snapshots.size)
        assertEquals(30.0, snapshots[0].tempMax!!, 0.001)
    }
}
