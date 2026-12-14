package com.bandingjalan.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bandingjalan.app.data.api.dto.GeocodingPlace
import com.bandingjalan.app.data.db.BudgetItemEntity
import com.bandingjalan.app.data.db.CandidateEntity
import com.bandingjalan.app.data.db.HomeOriginEntity
import com.bandingjalan.app.data.db.PlaceEntity
import com.bandingjalan.app.data.db.TripGroupEntity
import com.bandingjalan.app.data.db.VehicleProfileEntity
import com.bandingjalan.app.data.db.WeatherSnapshotEntity
import com.bandingjalan.app.data.repository.CandidateRepository
import com.bandingjalan.app.data.repository.DestinationMedia
import com.bandingjalan.app.data.repository.LiveWeatherBundle
import com.bandingjalan.app.data.repository.NearbyLandmark
import com.bandingjalan.app.data.repository.PlaceSearchItem
import com.bandingjalan.app.data.repository.TripGroupRepository
import com.bandingjalan.app.domain.candidateTotal
import com.bandingjalan.app.domain.formatRupiah
import com.bandingjalan.app.domain.parseTags
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CandidateDetailUiState(
    val candidate: CandidateEntity? = null,
    val group: TripGroupEntity? = null,
    val homeOrigin: HomeOriginEntity? = null,
    val places: List<PlaceEntity> = emptyList(),
    val budgetItems: List<BudgetItemEntity> = emptyList(),
    val weather: List<WeatherSnapshotEntity> = emptyList(),
    val liveWeather: LiveWeatherBundle? = null,
    val routePoints: List<Pair<Double, Double>> = emptyList(),
    val media: DestinationMedia? = null,
    val nearbyLandmarks: List<NearbyLandmark> = emptyList(),
    val budgetSum: Long = 0,
    val placeSum: Long = 0,
    val vehicle: VehicleProfileEntity? = null,
    val placeResults: List<PlaceSearchItem> = emptyList(),
    val upgradeResults: List<PlaceSearchItem> = emptyList(),
    val busy: Boolean = false,
    val message: String? = null,
) {
    val total: Long get() = candidateTotal(budgetSum, placeSum)
}

/**
 * Candidate detail: route map, destination cover photo, live + hourly + 7-day
 * weather, nearby Wikipedia landmarks, universal place search, budget & crowd.
 */
class CandidateDetailViewModel(
    private val candidateRepository: CandidateRepository,
    private val tripGroupRepository: TripGroupRepository,
    private val candidateId: Long,
) : ViewModel() {

    private val _state = MutableStateFlow(CandidateDetailUiState())
    val state: StateFlow<CandidateDetailUiState> = _state.asStateFlow()

    private var loadedExtrasForKey: String? = null

    init {
        viewModelScope.launch {
            candidateRepository.observeCandidate(candidateId).collect { candidate ->
                _state.update { it.copy(candidate = candidate) }
                if (candidate != null) {
                    val grp = tripGroupRepository.groupOnce(candidate.groupId)
                    _state.update { it.copy(group = grp) }
                    loadRichExtras(candidate, _state.value.homeOrigin)
                }
            }
        }
        viewModelScope.launch {
            candidateRepository.observeHomeOrigin().collect { home ->
                _state.update { it.copy(homeOrigin = home) }
                val cand = _state.value.candidate
                if (cand != null) {
                    loadRouteIfReady(cand, home)
                }
            }
        }
        viewModelScope.launch {
            candidateRepository.observePlaces(candidateId).collect { places ->
                _state.update { it.copy(places = places, placeSum = places.sumOf { p -> p.estCost }) }
            }
        }
        viewModelScope.launch {
            candidateRepository.observeBudgetItems(candidateId).collect { items ->
                _state.update {
                    it.copy(
                        budgetItems = items,
                        budgetSum = items.sumOf { item -> item.estCost * item.qty },
                    )
                }
            }
        }
        viewModelScope.launch {
            candidateRepository.observeWeather(candidateId).collect { weather ->
                _state.update { it.copy(weather = weather) }
            }
        }
        viewModelScope.launch {
            candidateRepository.observeVehicleProfile().collect { vehicle ->
                _state.update { it.copy(vehicle = vehicle) }
            }
        }
    }

    private fun loadRichExtras(candidate: CandidateEntity, home: HomeOriginEntity?) {
        val lat = candidate.lat ?: return
        val lng = candidate.lng ?: return
        val key = "${candidate.id}|$lat|$lng"
        if (loadedExtrasForKey == key) return
        loadedExtrasForKey = key

        viewModelScope.launch {
            val live = candidateRepository.fetchLiveWeather(lat, lng, candidate.id)
            if (live != null) _state.update { it.copy(liveWeather = live) }
        }
        viewModelScope.launch {
            val media = candidateRepository.fetchDestinationMedia(candidate.name, lat, lng)
            _state.update { it.copy(media = media) }
        }
        viewModelScope.launch {
            val nearby = candidateRepository.fetchNearbyLandmarks(lat, lng)
            _state.update { it.copy(nearbyLandmarks = nearby) }
        }
        loadRouteIfReady(candidate, home)
    }

    private fun loadRouteIfReady(candidate: CandidateEntity, home: HomeOriginEntity?) {
        val lat = candidate.lat ?: return
        val lng = candidate.lng ?: return
        if (home == null) return
        viewModelScope.launch {
            val geom = candidateRepository.fetchRouteGeometry(home.lat, home.lng, lat, lng)
            if (geom.isNotEmpty()) _state.update { it.copy(routePoints = geom) }
        }
    }

    private fun runBusy(block: suspend () -> Unit, successMessage: String? = null) {
        viewModelScope.launch {
            _state.update { it.copy(busy = true, message = null) }
            try {
                block()
                if (successMessage != null) {
                    _state.update { it.copy(message = successMessage) }
                }
            } catch (e: Exception) {
                _state.update { it.copy(message = e.toUserMessage()) }
            } finally {
                _state.update { it.copy(busy = false) }
            }
        }
    }

    fun toggleTag(tag: String) {
        val current = parseTags(_state.value.candidate?.activityTags).toMutableSet()
        if (!current.add(tag)) current.remove(tag)
        runBusy({ candidateRepository.setTags(candidateId, current) })
    }

    fun setCrowd(level: Int?) {
        runBusy({ candidateRepository.setCrowd(candidateId, level) })
    }

    fun retryEnrichment() {
        runBusy(
            block = {
                val result = candidateRepository.enrich(candidateId)
                val cand = _state.value.candidate
                if (cand?.lat != null && cand.lng != null) {
                    val live = candidateRepository.fetchLiveWeather(cand.lat, cand.lng, cand.id, forceRefresh = true)
                    if (live != null) _state.update { it.copy(liveWeather = live) }
                    loadRouteIfReady(cand, _state.value.homeOrigin)
                }
                val message = when {
                    !result.hasCoordinates -> "Destinasi manual belum punya koordinat — jarak & cuaca belum tersedia."
                    !result.homeOriginSet && !result.weatherOk -> "Kota asal belum diatur dan cuaca gagal dimuat. Coba lagi."
                    !result.distanceOk && !result.weatherOk -> "Jarak dan cuaca gagal dimuat. Nilai lama tetap tersimpan — coba lagi."
                    !result.distanceOk -> "Jarak gagal dimuat (kota asal belum diatur?). Cuaca diperbarui."
                    else -> "Jarak, rute & cuaca diperbarui."
                }
                _state.update { it.copy(message = message) }
            },
        )
    }

    fun refreshWeather() {
        runBusy(
            block = {
                val ok = candidateRepository.refreshWeather(candidateId)
                val cand = _state.value.candidate
                if (cand?.lat != null && cand.lng != null) {
                    val live = candidateRepository.fetchLiveWeather(cand.lat, cand.lng, cand.id, forceRefresh = true)
                    if (live != null) _state.update { it.copy(liveWeather = live) }
                }
                _state.update {
                    it.copy(
                        message = if (ok) "Cuaca langsung & prakiraan diperbarui." else "Cuaca gagal dimuat — snapshot lama tetap dipakai.",
                    )
                }
            },
        )
    }

    fun addBudgetItem(label: String, estCost: Long, qty: Int) {
        runBusy({ candidateRepository.addBudgetItem(candidateId, label, estCost, qty) }, "Item budget ditambahkan.")
    }

    fun updateBudgetItem(itemId: Long, label: String, estCost: Long, qty: Int) {
        runBusy(
            { candidateRepository.updateBudgetItem(itemId, label, estCost, qty) },
            "Item budget diperbarui.",
        )
    }

    fun deleteBudgetItem(itemId: Long) {
        runBusy({ candidateRepository.deleteBudgetItem(itemId) }, "Item budget dihapus.")
    }

    fun addPlace(name: String, category: String, estCost: Long) {
        runBusy({ candidateRepository.addPlaceManual(candidateId, name, category, estCost) }, "Tempat ditambahkan.")
    }

    fun addPlaceFromSearch(item: PlaceSearchItem, category: String, estCost: Long) {
        runBusy(
            block = {
                candidateRepository.addPlaceFromSearch(candidateId, item, category, estCost)
                _state.update { it.copy(placeResults = emptyList(), message = "${item.name} ditambahkan.") }
            },
        )
    }

    fun addPlaceFromLandmark(landmark: NearbyLandmark) {
        runBusy(
            { candidateRepository.addPlaceFromLandmark(candidateId, landmark) },
            "${landmark.title} ditambahkan ke daftar tempat.",
        )
    }

    fun deletePlace(placeId: Long) {
        runBusy({ candidateRepository.deletePlace(placeId) }, "Tempat dihapus.")
    }

    fun insertFuelEstimate() {
        runBusy(
            block = {
                val amount = candidateRepository.insertFuelEstimate(candidateId)
                _state.update {
                    it.copy(
                        message = "Bensin (perkiraan) ditambahkan: ${formatRupiah(amount)} — bisa diedit atau dihapus.",
                    )
                }
            },
        )
    }

    /** Universal place/POI search biased around this candidate's coordinates. */
    fun searchPlaces(query: String) {
        if (query.isBlank()) {
            _state.update { it.copy(placeResults = emptyList()) }
            return
        }
        runBusy(
            block = {
                val cand = _state.value.candidate
                val results = candidateRepository.searchUniversalPlaces(query, cand?.lat, cand?.lng)
                _state.update {
                    it.copy(
                        placeResults = results,
                        message = if (results.isEmpty()) {
                            "Tidak ditemukan — coba nama spesifik (mis. Farmhouse Lembang) atau pilih di peta."
                        } else {
                            null
                        },
                    )
                }
            },
        )
    }

    suspend fun reverseGeocode(lat: Double, lng: Double): PlaceSearchItem =
        candidateRepository.reverseGeocode(lat, lng)

    fun searchForUpgrade(query: String) {
        if (query.isBlank()) {
            _state.update { it.copy(upgradeResults = emptyList()) }
            return
        }
        runBusy(
            block = {
                val results = candidateRepository.searchUniversalPlaces(query)
                _state.update {
                    it.copy(
                        upgradeResults = results,
                        message = if (results.isEmpty()) "Tidak ada hasil untuk \"$query\"." else null,
                    )
                }
            },
        )
    }

    fun upgradeCandidate(item: PlaceSearchItem) {
        upgradeCandidate(item.toGeocodingPlace())
    }

    fun upgradeCandidate(place: GeocodingPlace) {
        runBusy(
            block = {
                val result = candidateRepository.upgradeCandidate(candidateId, place)
                val message = when {
                    !result.distanceOk && !result.weatherOk -> "Koordinat terpasang. Jarak & cuaca belum termuat — coba Muat ulang."
                    !result.distanceOk -> "Koordinat terpasang. Jarak belum termuat (kota asal?), cuaca diperbarui."
                    else -> "Destinasi ditingkatkan: koordinat, jarak & cuaca terpasang."
                }
                _state.update { it.copy(upgradeResults = emptyList(), message = message) }
            },
        )
    }

    fun clearMessage() {
        _state.update { it.copy(message = null) }
    }
}
