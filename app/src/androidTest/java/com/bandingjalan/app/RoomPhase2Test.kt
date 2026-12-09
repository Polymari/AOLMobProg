package com.bandingjalan.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.bandingjalan.app.data.api.ApiClients
import com.bandingjalan.app.data.api.dto.GeocodingPlace
import com.bandingjalan.app.data.db.BandingJalanDatabase
import com.bandingjalan.app.data.db.BudgetItemEntity
import com.bandingjalan.app.data.db.CandidateEntity
import com.bandingjalan.app.data.db.PlaceEntity
import com.bandingjalan.app.data.db.SOURCE_API
import com.bandingjalan.app.data.db.SOURCE_MANUAL
import com.bandingjalan.app.data.db.TripGroupEntity
import com.bandingjalan.app.data.db.VehicleProfileEntity
import com.bandingjalan.app.data.repository.CandidateRepository
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Phase 2 Room behavior (FR-15 + FR-07): attaching geocoded coordinates to a
 * manual candidate preserves every organizer-entered value, and the fuel
 * estimate inserts exactly one editable budget line. DB-only paths — the
 * repository methods exercised here make no network calls.
 */
@RunWith(AndroidJUnit4::class)
class RoomPhase2Test {

    private lateinit var database: BandingJalanDatabase
    private lateinit var candidateRepository: CandidateRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, BandingJalanDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        candidateRepository = CandidateRepository(
            candidateDao = database.candidateDao(),
            placeDao = database.placeDao(),
            budgetItemDao = database.budgetItemDao(),
            weatherSnapshotDao = database.weatherSnapshotDao(),
            decisionDao = database.decisionDao(),
            homeOriginDao = database.homeOriginDao(),
            vehicleProfileDao = database.vehicleProfileDao(),
            geocodingApi = ApiClients.openMeteo,
            forecastApi = ApiClients.openMeteoForecast,
            osrmApi = ApiClients.osrm,
            nominatimApi = ApiClients.nominatim,
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    private suspend fun newGroup(): Long = database.tripGroupDao().insert(
        TripGroupEntity(name = "Keluarga", peopleCount = 4, totalBudget = 800_000L, createdAt = 1L),
    )

    @Test
    fun attachGeocodedCoords_preservesManualData() = runBlocking {
        val groupId = newGroup()
        val candidateId = database.candidateDao().insert(
            CandidateEntity(
                groupId = groupId,
                source = SOURCE_MANUAL,
                name = "Cibodas Mandiri",
                activityTags = "alam",
                expectedCrowd = 4,
                createdAt = 2L,
            ),
        )
        database.budgetItemDao().insert(
            BudgetItemEntity(candidateId = candidateId, label = "Parkir", estCost = 50_000L, qty = 1),
        )
        database.placeDao().insert(
            PlaceEntity(candidateId = candidateId, name = "Kebun Raya Cibodas", category = "alam", estCost = 30_000L),
        )

        candidateRepository.attachGeocodedCoords(
            candidateId,
            GeocodingPlace(name = "Cibodas", latitude = -6.74, longitude = 107.0, admin1 = "Jawa Barat"),
        )

        val upgraded = database.candidateDao().getByIdOnce(candidateId)!!
        assertEquals(-6.74, upgraded.lat!!, 0.00001)
        assertEquals(107.0, upgraded.lng!!, 0.00001)
        assertEquals("Jawa Barat", upgraded.admin1)
        assertEquals(SOURCE_API, upgraded.source)
        // Organizer-entered data intact (FR-15):
        assertEquals("Cibodas Mandiri", upgraded.name)
        assertEquals("alam", upgraded.activityTags)
        assertEquals(4, upgraded.expectedCrowd)
        assertEquals(50_000L, database.budgetItemDao().costSumOnce(candidateId))
        assertEquals(30_000L, database.placeDao().costSumOnce(candidateId))
        assertEquals(1, database.placeDao().getForCandidateOnce(candidateId).size)
    }

    @Test
    fun insertFuelEstimate_createsOneEditableLine() = runBlocking {
        val groupId = newGroup()
        val candidateId = database.candidateDao().insert(
            CandidateEntity(groupId = groupId, source = SOURCE_API, name = "Kota Bandung", createdAt = 2L),
        )
        database.candidateDao().updateDistanceDuration(candidateId, 123_600.0, 5_580.0, 1_000L)
        database.vehicleProfileDao().upsert(
            VehicleProfileEntity(consumptionKmpl = 12.0, fuelPricePerLiter = 10_000L),
        )

        val amount = candidateRepository.insertFuelEstimate(candidateId)

        assertEquals(103_000L, amount) // 123.6 km / 12 km/L x Rp10.000, rounded
        val items = database.budgetItemDao().getForCandidateOnce(candidateId)
        assertEquals(1, items.size)
        assertEquals("Bensin (perkiraan)", items[0].label)
        assertEquals(103_000L, items[0].estCost)
        assertEquals(1, items[0].qty)
        assertEquals(103_000L, database.budgetItemDao().costSumOnce(candidateId))
        assertTrue(items[0].id > 0) // a normal editable row, not a computed overlay
    }
}
