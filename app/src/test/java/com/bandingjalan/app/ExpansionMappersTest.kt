package com.bandingjalan.app

import com.bandingjalan.app.data.api.dto.CurrentWeather
import com.bandingjalan.app.data.api.dto.ForecastResponse
import com.bandingjalan.app.data.api.dto.HourlyForecast
import com.bandingjalan.app.data.api.dto.OsrmGeometry
import com.bandingjalan.app.data.api.dto.OsrmResponse
import com.bandingjalan.app.data.api.dto.OsrmRoute
import com.bandingjalan.app.data.api.dto.PhotonFeature
import com.bandingjalan.app.data.api.dto.PhotonGeometry
import com.bandingjalan.app.data.api.dto.PhotonProperties
import com.bandingjalan.app.data.api.dto.WikiCoord
import com.bandingjalan.app.data.api.dto.WikiGeoQuery
import com.bandingjalan.app.data.api.dto.WikiGeoResponse
import com.bandingjalan.app.data.api.dto.WikiPage
import com.bandingjalan.app.data.api.dto.WikiThumbnail
import com.bandingjalan.app.data.repository.firstRouteGeometry
import com.bandingjalan.app.data.repository.toLiveWeatherBundle
import com.bandingjalan.app.data.repository.toNearbyLandmarks
import com.bandingjalan.app.data.repository.toPlaceSearchItem
import com.bandingjalan.app.domain.formatHourLabel
import com.bandingjalan.app.domain.osmTypeLabel
import com.bandingjalan.app.domain.perPersonCost
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExpansionMappersTest {

    @Test
    fun photonFeature_mapsPoiWithTypeLabelAndSuggestedTag() {
        val feature = PhotonFeature(
            geometry = PhotonGeometry(coordinates = listOf(107.6055, -6.8328)),
            properties = PhotonProperties(
                name = "Farmhouse Lembang",
                city = "Bandung",
                state = "Jawa Barat",
                country = "Indonesia",
                osmKey = "tourism",
                osmValue = "theme_park",
            ),
        )
        val item = feature.toPlaceSearchItem()!!
        assertEquals("Farmhouse Lembang", item.name)
        assertEquals(-6.8328, item.lat, 0.0001)
        assertEquals(107.6055, item.lng, 0.0001)
        assertEquals("Taman Hiburan", item.typeLabel)
        assertEquals(setOf("wahana"), item.suggestedTags)
        assertEquals("Bandung, Jawa Barat", item.admin1)
    }

    @Test
    fun photonFeature_returnsNullWhenCoordinatesMissing() {
        val feature = PhotonFeature(
            geometry = PhotonGeometry(coordinates = emptyList()),
            properties = PhotonProperties(name = "Broken"),
        )
        assertNull(feature.toPlaceSearchItem())
    }

    @Test
    fun forecastResponse_mapsCurrentAndNext24HoursStartingAtCurrentHour() {
        val resp = ForecastResponse(
            current = CurrentWeather(
                time = "2026-12-13T14:15",
                temperature_2m = 23.4,
                apparent_temperature = 25.8,
                relative_humidity_2m = 82,
                wind_speed_10m = 5.5,
                weather_code = 2,
                is_day = 1,
            ),
            hourly = HourlyForecast(
                time = listOf("2026-12-13T13:00", "2026-12-13T14:00", "2026-12-13T15:00"),
                temperature_2m = listOf(22.0, 23.4, 24.1),
                precipitation_probability = listOf(10, 45, 70),
                weather_code = listOf(1, 2, 61),
            ),
        )
        val bundle = resp.toLiveWeatherBundle(fetchedAt = 12345L)
        assertEquals(23.4, bundle.current!!.tempC, 0.01)
        assertTrue(bundle.current!!.isDay)
        assertEquals(2, bundle.hourlyNext24h.size)
        assertEquals("2026-12-13T14:00", bundle.hourlyNext24h.first().isoTime)
        assertEquals(45, bundle.hourlyNext24h.first().precipProb)
    }

    @Test
    fun osrmGeometry_swapsLngLatToLatLng() {
        val resp = OsrmResponse(
            routes = listOf(
                OsrmRoute(
                    distance = 12000.0,
                    duration = 900.0,
                    geometry = OsrmGeometry(
                        type = "LineString",
                        coordinates = listOf(
                            listOf(106.8456, -6.2088),
                            listOf(107.6069, -6.9222),
                        ),
                    ),
                ),
            ),
        )
        val pts = resp.firstRouteGeometry()
        assertEquals(2, pts.size)
        assertEquals(-6.2088 to 106.8456, pts[0])
        assertEquals(-6.9222 to 107.6069, pts[1])
    }

    @Test
    fun wikiGeoResponse_prioritizesLandmarksWithThumbnails() {
        val resp = WikiGeoResponse(
            query = WikiGeoQuery(
                pages = mapOf(
                    "1" to WikiPage(1, "No Photo", "desc", null, listOf(WikiCoord(-6.9, 107.6))),
                    "2" to WikiPage(2, "Jalan Braga", "jalan bersejarah", WikiThumbnail("https://img/braga.jpg"), listOf(WikiCoord(-6.91, 107.61))),
                ),
            ),
        )
        val list = resp.toNearbyLandmarks()
        assertEquals(2, list.size)
        assertEquals("Jalan Braga", list.first().title)
        assertEquals("https://img/braga.jpg", list.first().thumbnailUrl)
    }

    @Test
    fun domainHelpers_perPersonCost_formatHour_andOsmTypeLabel() {
        assertEquals(200_000L, perPersonCost(800_000L, 4))
        assertNull(perPersonCost(0L, 4))
        assertNull(perPersonCost(800_000L, 0))
        assertEquals("14.00", formatHourLabel("2026-12-13T14:00"))
        assertEquals("Pantai", osmTypeLabel("natural", "beach"))
        assertEquals("Kafe", osmTypeLabel("amenity", "cafe"))
    }
}
