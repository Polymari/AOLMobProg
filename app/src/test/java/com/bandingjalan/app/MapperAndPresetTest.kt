package com.bandingjalan.app

import com.bandingjalan.app.data.STARTER_PRESETS
import com.bandingjalan.app.data.api.dto.DailyForecast
import com.bandingjalan.app.data.api.dto.ForecastResponse
import com.bandingjalan.app.data.api.dto.GeocodingPlace
import com.bandingjalan.app.data.api.dto.NominatimResult
import com.bandingjalan.app.data.api.dto.OsrmResponse
import com.bandingjalan.app.data.api.dto.OsrmRoute
import com.bandingjalan.app.data.db.PLACE_SOURCE_NOMINATIM
import com.bandingjalan.app.data.db.SOURCE_API
import com.bandingjalan.app.data.repository.coords
import com.bandingjalan.app.data.repository.firstRouteDistanceDuration
import com.bandingjalan.app.data.repository.shortName
import com.bandingjalan.app.data.repository.toCandidateShell
import com.bandingjalan.app.data.repository.toHomeOrigin
import com.bandingjalan.app.data.repository.toPlaceEntity
import com.bandingjalan.app.data.repository.toSnapshots
import com.bandingjalan.app.domain.ACTIVITY_TAGS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MapperAndPresetTest {

    private val bandung = GeocodingPlace(
        id = 1,
        name = "Kota Bandung",
        latitude = -6.92222,
        longitude = 107.60694,
        country = "Indonesia",
        admin1 = "Jawa Barat",
        admin2 = "Kota Bandung",
    )

    @Test
    fun geocoding_mapsToCandidateShellWithSourceApi() {
        val shell = bandung.toCandidateShell(groupId = 7L, createdAt = 123L)
        assertNotNull(shell)
        assertEquals(SOURCE_API, shell!!.source)
        assertEquals(7L, shell.groupId)
        assertEquals("Jawa Barat", shell.admin1)
        assertEquals(-6.92222, shell.lat!!, 0.00001)
        assertNull(shell.distanceM)
        assertNull(shell.expectedCrowd)
    }

    @Test
    fun geocoding_incompleteResultMapsToNull() {
        val incomplete = GeocodingPlace(name = "Tanpa Koordinat")
        assertNull(incomplete.toCandidateShell(1L, 0L))
        assertNull(incomplete.toHomeOrigin())
        assertNotNull(bandung.toHomeOrigin())
    }

    @Test
    fun forecast_zipsDailyArraysAndToleratesShortTail() {
        val response = ForecastResponse(
            daily = DailyForecast(
                time = listOf("2026-12-13", "2026-12-14"),
                temperature_2m_max = listOf(28.0),
                temperature_2m_min = listOf(21.0, 20.5),
                precipitation_probability_max = listOf(40),
                weather_code = listOf(61, 3),
            ),
        )
        val snapshots = response.toSnapshots(candidateId = 9L, fetchedAt = 555L)
        assertEquals(2, snapshots.size)
        assertEquals(28.0, snapshots[0].tempMax!!, 0.001)
        assertNull(snapshots[1].tempMax) // missing tail stays null, never crashes
        assertEquals(555L, snapshots[1].fetchedAt)
    }

    @Test
    fun osrm_firstRouteExtractedAndMissingRouteIsNull() {
        val ok = OsrmResponse(routes = listOf(OsrmRoute(distance = 28_351.0, duration = 1_521.0)))
        assertEquals(28_351.0 to 1_521.0, ok.firstRouteDistanceDuration())
        assertNull(OsrmResponse(routes = emptyList()).firstRouteDistanceDuration())
        assertNull(OsrmResponse(code = "NoRoute").firstRouteDistanceDuration())
    }

    @Test
    fun presets_areReplaceableDataWithNoPrefilledEstimates() {
        assertTrue(STARTER_PRESETS.size >= 12)
        STARTER_PRESETS.forEach { preset ->
            assertTrue(preset.name.isNotBlank())
            assertTrue(preset.lat in -90.0..90.0)
            assertTrue(preset.lng in -180.0..180.0)
            assertTrue(ACTIVITY_TAGS.containsAll(preset.tags))
        }
        // Spot-check the KPI-3 destinations ship as presets.
        val names = STARTER_PRESETS.map { it.name }
        assertTrue(names.any { it.contains("Bandung") })
        assertTrue(names.any { it.contains("Bogor") })
    }

    // ---- Phase 2: FR-08b Nominatim mapping ----

    private val farmhouse = NominatimResult(
        displayName = "Farmhouse Lembang, 14, Pasirwangi, Gudangkahuripan, Bandung Barat, Jawa Barat, Indonesia",
        lat = "-6.8320000",
        lon = "107.6050000",
        osmClass = "tourism",
        type = "theme_park",
    )

    @Test
    fun nominatim_mapsToPlaceWithParsedCoordsAndShortName() {
        val place = farmhouse.toPlaceEntity(candidateId = 5L, category = "wahana", estCost = 25_000L)
        assertNotNull(place)
        assertEquals(5L, place!!.candidateId)
        assertEquals("Farmhouse Lembang", place.name)
        assertEquals("wahana", place.category)
        assertEquals(PLACE_SOURCE_NOMINATIM, place.source)
        assertEquals(-6.832, place.lat!!, 0.00001)
        assertEquals(107.605, place.lng!!, 0.00001)
        assertEquals(25_000L, place.estCost)
        assertEquals("Farmhouse Lembang", farmhouse.shortName())
        assertEquals(-6.832 to 107.605, farmhouse.coords())
    }

    @Test
    fun nominatim_incompleteResultMapsToNull() {
        val noCoords = NominatimResult(displayName = "Entah Di Mana", osmClass = "tourism", type = "museum")
        assertNull(noCoords.toPlaceEntity(1L, "museum/budaya", 0L))
        val badLat = farmhouse.copy(lat = "bukan-angka")
        assertNull(badLat.coords())
        assertNull(badLat.toPlaceEntity(1L, "wahana", 0L))
        val noName = farmhouse.copy(displayName = null)
        assertNull(noName.shortName())
        assertNull(noName.toPlaceEntity(1L, "wahana", 0L))
    }
}
