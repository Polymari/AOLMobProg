package com.bandingjalan.app.data.repository

import android.util.Log
import com.bandingjalan.app.data.api.ApiClients
import com.bandingjalan.app.data.api.OpenMeteoApi
import com.bandingjalan.app.data.api.PhotonApi
import com.bandingjalan.app.data.api.dto.GeocodingPlace
import com.bandingjalan.app.data.db.HomeOriginDao
import com.bandingjalan.app.data.db.HomeOriginEntity
import com.bandingjalan.app.data.db.VehicleProfileDao
import com.bandingjalan.app.data.db.VehicleProfileEntity
import kotlinx.coroutines.flow.Flow

/**
 * Home origin (FR-01) + single-row vehicle profile (FR-07 inputs).
 * Supports universal Photon search, Open-Meteo fallback, GPS reverse geocoding, and map picking.
 */
class HomeRepository(
    private val homeOriginDao: HomeOriginDao,
    private val vehicleProfileDao: VehicleProfileDao,
    private val geocodingApi: OpenMeteoApi,
    private val currentUserId: () -> String = { "" },
    private val photonApi: PhotonApi = ApiClients.photon,
) {
    fun observeOrigin(): Flow<HomeOriginEntity?> =
        homeOriginDao.observeForUser(currentUserId())

    suspend fun searchPlaces(query: String): List<GeocodingPlace> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return emptyList()
        val response = geocodingApi.search(name = trimmed, count = 5, language = "id")
        return response.results.orEmpty().filter {
            !it.name.isNullOrBlank() && it.latitude != null && it.longitude != null
        }
    }

    /** Universal search for cities, districts, or specific landmarks via Photon (fallback Open-Meteo). */
    suspend fun searchUniversal(query: String): List<PlaceSearchItem> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return emptyList()
        val photonResults = runCatching {
            photonApi.search(query = trimmed, limit = 6, lat = -6.2, lon = 106.8)
                .features.orEmpty()
                .mapNotNull { it.toPlaceSearchItem() }
        }.onFailure {
            Log.w("BandingJalan", "Photon home search failed, falling back to Open-Meteo", it)
        }.getOrDefault(emptyList())
        if (photonResults.isNotEmpty()) return photonResults
        return searchPlaces(trimmed).mapNotNull { it.toPlaceSearchItem() }
    }

    /** Reverse-geocode GPS or map-picked coordinates into a PlaceSearchItem. */
    suspend fun reverseGeocode(lat: Double, lng: Double): PlaceSearchItem {
        val resolved = runCatching {
            photonApi.reverse(lat = lat, lon = lng, limit = 1)
                .features.orEmpty()
                .firstOrNull()
                ?.toPlaceSearchItem()
        }.getOrNull()
        return resolved?.copy(lat = lat, lng = lng) ?: PlaceSearchItem(
            name = "Lokasi (${"%.4f, %.4f".format(lat, lng)})",
            lat = lat,
            lng = lng,
            typeLabel = "Titik Peta",
        )
    }

    suspend fun saveOrigin(place: GeocodingPlace) {
        val userId = currentUserId()
        val now = System.currentTimeMillis()
        val entity = (place.toHomeOrigin()
            ?: throw IllegalArgumentException("Hasil pencarian tidak lengkap (koordinat kosong)."))
            .copy(userId = userId, updatedAt = now, dirty = 1)
        homeOriginDao.clearForUser(userId)
        homeOriginDao.upsert(entity)
    }

    suspend fun saveOrigin(item: PlaceSearchItem) {
        val userId = currentUserId()
        val now = System.currentTimeMillis()
        homeOriginDao.clearForUser(userId)
        homeOriginDao.upsert(
            HomeOriginEntity(
                name = item.name,
                admin1 = item.admin1,
                lat = item.lat,
                lng = item.lng,
                userId = userId,
                updatedAt = now,
                dirty = 1,
            ),
        )
    }

    // ---------- vehicle profile (FR-07 inputs, single row per user) ----------

    fun observeVehicle(): Flow<VehicleProfileEntity?> =
        vehicleProfileDao.observeForUser(currentUserId())

    suspend fun saveVehicle(consumptionKmpl: Double, fuelPricePerLiter: Long) {
        require(consumptionKmpl > 0) { "Konsumsi harus di atas 0 km/L." }
        require(fuelPricePerLiter >= 0) { "Harga bensin tidak boleh negatif." }
        val userId = currentUserId()
        vehicleProfileDao.clearForUser(userId)
        vehicleProfileDao.upsert(
            VehicleProfileEntity(
                consumptionKmpl = consumptionKmpl,
                fuelPricePerLiter = fuelPricePerLiter,
                userId = userId,
                updatedAt = System.currentTimeMillis(),
                dirty = 1,
            ),
        )
    }
}
