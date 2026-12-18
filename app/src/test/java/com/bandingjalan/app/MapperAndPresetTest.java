package com.bandingjalan.app;

import static org.junit.Assert.*;

import com.bandingjalan.app.data.PresetDestination;
import com.bandingjalan.app.data.Presets;
import com.bandingjalan.app.data.api.dto.ForecastDtos;
import com.bandingjalan.app.data.api.dto.GeocodingDtos;
import com.bandingjalan.app.data.api.dto.NominatimResult;
import com.bandingjalan.app.data.api.dto.OsrmDtos;
import com.bandingjalan.app.data.api.dto.PhotonDtos;
import com.bandingjalan.app.data.api.dto.WikiDtos;
import com.bandingjalan.app.data.db.CandidateEntity;
import com.bandingjalan.app.data.db.PlaceEntity;
import com.bandingjalan.app.data.db.WeatherSnapshotEntity;
import com.bandingjalan.app.data.repository.CandidateRepository;
import com.bandingjalan.app.data.repository.LatLngPoint;
import com.bandingjalan.app.data.repository.LiveWeatherBundle;
import com.bandingjalan.app.data.repository.Mappers;
import com.bandingjalan.app.data.repository.NearbyLandmark;
import com.bandingjalan.app.data.repository.PlaceSearchItem;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class MapperAndPresetTest {

    @Test
    public void starterPresetsHaveValidCoordinatesAndTags() {
        assertTrue(Presets.STARTER_PRESETS.size() >= 10);
        for (PresetDestination p : Presets.STARTER_PRESETS) {
            assertFalse(p.name.trim().isEmpty());
            assertFalse(p.admin1.trim().isEmpty());
            assertFalse(p.tags.isEmpty());
            assertTrue(p.lat < 0 && p.lng > 90);
        }
    }

    @Test
    public void geocodingPlaceMapsToCandidateAndSearchItem() {
        GeocodingDtos.GeocodingPlace place = new GeocodingDtos.GeocodingPlace(
                "Bandung", -6.92, 107.61, "Jawa Barat", null, "Indonesia"
        );
        CandidateEntity cand = Mappers.toCandidateShell(place, 7L, 1234L);
        assertNotNull(cand);
        assertEquals("Bandung", cand.name);
        assertEquals("Jawa Barat", cand.admin1);
        assertEquals(7L, cand.groupId);

        PlaceSearchItem item = Mappers.toPlaceSearchItem(place);
        assertNotNull(item);
        assertEquals("Kota", item.typeLabel);
        assertEquals("Jawa Barat · Indonesia", item.subtitle());
    }

    @Test
    public void photonFeatureMapsPoiWithSuggestedTag() {
        PhotonDtos.PhotonFeature f = new PhotonDtos.PhotonFeature();
        f.geometry = new PhotonDtos.PhotonGeometry();
        f.geometry.coordinates = Arrays.asList(107.6186, -6.8164);
        f.properties = new PhotonDtos.PhotonProperties();
        f.properties.name = "Kopi Toko Djawa";
        f.properties.city = "Bandung";
        f.properties.state = "Jawa Barat";
        f.properties.country = "Indonesia";
        f.properties.osmKey = "amenity";
        f.properties.osmValue = "cafe";

        PlaceSearchItem item = Mappers.toPlaceSearchItem(f);
        assertNotNull(item);
        assertEquals("Kopi Toko Djawa", item.name);
        assertEquals("Kafe", item.typeLabel);
        assertEquals(-6.8164, item.lat, 0.0001);
        assertEquals(107.6186, item.lng, 0.0001);
        assertTrue(item.suggestedTags.contains("kuliner"));
    }

    @Test
    public void forecastMapsDailySnapshotsAndLiveHourlyBundle() {
        ForecastDtos.ForecastResponse resp = new ForecastDtos.ForecastResponse();
        resp.current = new ForecastDtos.CurrentWeather();
        resp.current.time = "2026-12-14T10:00";
        resp.current.temperature_2m = 27.5;
        resp.current.relative_humidity_2m = 72;
        resp.current.weather_code = 1;
        resp.current.is_day = 1;

        resp.hourly = new ForecastDtos.HourlyForecast();
        resp.hourly.time = Arrays.asList("2026-12-14T09:00", "2026-12-14T10:00", "2026-12-14T11:00");
        resp.hourly.temperature_2m = Arrays.asList(26.0, 27.5, 29.0);
        resp.hourly.precipitation_probability = Arrays.asList(10, 20, 30);
        resp.hourly.weather_code = Arrays.asList(0, 1, 2);

        resp.daily = new ForecastDtos.DailyForecast();
        resp.daily.time = Arrays.asList("2026-12-14", "2026-12-15");
        resp.daily.temperature_2m_min = Arrays.asList(20.0, 21.0);
        resp.daily.temperature_2m_max = Arrays.asList(30.0, 31.0);
        resp.daily.precipitation_probability_max = Arrays.asList(40, 60);
        resp.daily.weather_code = Arrays.asList(1, 61);

        List<WeatherSnapshotEntity> snaps = Mappers.toSnapshots(resp, 5L, 9999L);
        assertEquals(2, snaps.size());
        assertEquals("2026-12-14", snaps.get(0).date);
        assertEquals(Integer.valueOf(61), snaps.get(1).weatherCode);

        LiveWeatherBundle live = Mappers.toLiveWeatherBundle(resp, 9999L);
        assertNotNull(live.current);
        assertEquals(27.5, live.current.tempC, 0.01);
        assertEquals(2, live.hourlyNext24h.size());
        assertEquals("2026-12-14T10:00", live.hourlyNext24h.get(0).isoTime);
    }

    @Test
    public void osrmRouteMapsDistanceDurationAndGeometry() {
        OsrmDtos.OsrmResponse resp = new OsrmDtos.OsrmResponse();
        OsrmDtos.OsrmRoute route = new OsrmDtos.OsrmRoute();
        route.distance = 152_000.0;
        route.duration = 9_600.0;
        route.geometry = new OsrmDtos.OsrmGeometry();
        route.geometry.coordinates = Arrays.asList(
                Arrays.asList(106.84, -6.20),
                Arrays.asList(107.61, -6.92)
        );
        resp.routes = Collections.singletonList(route);

        double[] dd = Mappers.firstRouteDistanceDuration(resp);
        assertNotNull(dd);
        assertEquals(152_000.0, dd[0], 0.1);
        assertEquals(9_600.0, dd[1], 0.1);

        List<LatLngPoint> pts = Mappers.firstRouteGeometry(resp);
        assertEquals(2, pts.size());
        assertEquals(-6.20, pts.get(0).lat, 0.001);
        assertEquals(106.84, pts.get(0).lng, 0.001);
    }

    @Test
    public void wikipediaGeosearchSortsThumbnailsFirst() {
        WikiDtos.WikiGeoResponse resp = new WikiDtos.WikiGeoResponse();
        resp.query = new WikiDtos.WikiGeoQuery();
        Map<String, WikiDtos.WikiPage> pages = new LinkedHashMap<>();

        WikiDtos.WikiPage p1 = new WikiDtos.WikiPage();
        p1.title = "Tanpa Foto";
        WikiDtos.WikiCoord c1 = new WikiDtos.WikiCoord();
        c1.lat = -6.9; c1.lon = 107.6;
        p1.coordinates = Collections.singletonList(c1);
        pages.put("1", p1);

        WikiDtos.WikiPage p2 = new WikiDtos.WikiPage();
        p2.title = "Gedung Sate";
        p2.description = "Bangunan bersejarah di Bandung";
        p2.thumbnail = new WikiDtos.WikiThumbnail();
        p2.thumbnail.source = "https://upload.wikimedia.org/sate.jpg";
        WikiDtos.WikiCoord c2 = new WikiDtos.WikiCoord();
        c2.lat = -6.9025; c2.lon = 107.6188;
        p2.coordinates = Collections.singletonList(c2);
        pages.put("2", p2);

        resp.query.pages = pages;
        List<NearbyLandmark> list = Mappers.toNearbyLandmarks(resp);
        assertEquals(2, list.size());
        assertEquals("Gedung Sate", list.get(0).title);
    }

    @Test
    public void nominatimMapsToPlaceEntity() {
        NominatimResult r = new NominatimResult("Farmhouse Lembang, Bandung Barat", "-6.832", "107.605", "tourism", "attraction");
        PlaceEntity entity = Mappers.toPlaceEntity(r, 3L, "family-friendly", 35_000L);
        assertNotNull(entity);
        assertEquals("Farmhouse Lembang", entity.name);
        assertEquals(35_000L, entity.estCost);
    }

    @Test
    public void indonesiaFirstSearchSortingRanksDomesticAboveForeign() {
        PlaceSearchItem portugal = new PlaceSearchItem("Braga", "Braga", "Portugal", 41.55, -8.42, null, null, "Kota", Collections.emptySet(), null);
        PlaceSearchItem brazil = new PlaceSearchItem("Braga", "Rio Grande do Sul", "Brasil", -27.61, -53.73, null, null, "Kota", Collections.emptySet(), null);
        PlaceSearchItem bandung = new PlaceSearchItem("Braga", "Bandung, Jawa Barat", "Indonesia", -6.917, 107.609, null, null, "Kawasan", Collections.emptySet(), null);

        java.util.List<PlaceSearchItem> list = new java.util.ArrayList<>(Arrays.asList(portugal, brazil, bandung));
        CandidateRepository.sortIndonesiaFirst(list, -6.2088, 106.8456);
        assertEquals("Indonesia", list.get(0).country);
        assertEquals("Bandung, Jawa Barat", list.get(0).admin1);
    }
}
