package com.bandingjalan.app.data.repository

import com.bandingjalan.app.data.api.OpenMeteoApi
import com.bandingjalan.app.data.api.dto.GeocodingPlace
import com.bandingjalan.app.data.db.HomeOriginDao
import com.bandingjalan.app.data.db.VehicleProfileDao
import com.bandingjalan.app.data.db.VehicleProfileEntity
import kotlinx.coroutines.flow.Flow

/**
 * Home origin (FR-01) + single-row vehicle profile (FR-07 inputs).
 *
 * FA-3 (§5.2/§5.5): preferences are per-user rows. [currentUserId] supplies
 * the signed-in user's id ("" while signed out / in tests); reads and writes
 * are scoped to it, and every write stamps updatedAt + dirty=1.
 */
class HomeRepository(
    private val homeOriginDao: HomeOriginDao,
    private val vehicleProfileDao: VehicleProfileDao,
    private val geocodingApi: OpenMeteoApi,
    private val currentUserId: () -> String = { "" },
) {
    fun observeOrigin(): Flow<com.bandingjalan.app.data.db.HomeOriginEntity?> =
        homeOriginDao.observeForUser(currentUserId())

    suspend fun searchPlaces(query: String): List<GeocodingPlace> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return emptyList() // FR-03: empty query = no call
        val response = geocodingApi.search(name = trimmed, count = 5, language = "id")
        return response.results.orEmpty().filter {
            !it.name.isNullOrBlank() && it.latitude != null && it.longitude != null
        }
    }

    suspend fun saveOrigin(place: GeocodingPlace) {
        val userId = currentUserId()
        val now = System.currentTimeMillis()
        val entity = (place.toHomeOrigin()
            ?: throw IllegalArgumentException("Hasil pencarian tidak lengkap (koordinat kosong)."))
            .copy(userId = userId, updatedAt = now, dirty = 1)
        // Keep the single-row-per-user invariant: clear this user's row first.
        homeOriginDao.clearForUser(userId)
        homeOriginDao.upsert(entity)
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
