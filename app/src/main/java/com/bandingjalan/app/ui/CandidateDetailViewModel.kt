package com.bandingjalan.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bandingjalan.app.data.api.dto.GeocodingPlace
import com.bandingjalan.app.data.api.dto.NominatimResult
import com.bandingjalan.app.data.db.BudgetItemEntity
import com.bandingjalan.app.data.db.CandidateEntity
import com.bandingjalan.app.data.db.PlaceEntity
import com.bandingjalan.app.data.db.VehicleProfileEntity
import com.bandingjalan.app.data.db.WeatherSnapshotEntity
import com.bandingjalan.app.data.repository.CandidateRepository
import com.bandingjalan.app.domain.candidateTotal
import com.bandingjalan.app.domain.parseTags
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CandidateDetailUiState(
    val candidate: CandidateEntity? = null,
    val places: List<PlaceEntity> = emptyList(),
    val budgetItems: List<BudgetItemEntity> = emptyList(),
    val weather: List<WeatherSnapshotEntity> = emptyList(),
    val budgetSum: Long = 0,
    val placeSum: Long = 0,
    /** Null until the organizer sets it on Home (FR-07 prerequisite). */
    val vehicle: VehicleProfileEntity? = null,
    /** Nominatim picks awaiting category/cost confirmation (FR-08b). */
    val placeResults: List<NominatimResult> = emptyList(),
    /** Geocoding picks for the FR-15 manual upgrade search. */
    val upgradeResults: List<GeocodingPlace> = emptyList(),
    val busy: Boolean = false,
    val message: String? = null,
) {
    val total: Long get() = candidateTotal(budgetSum, placeSum)
}

/**
 * Candidate detail (FR-05 refresh, FR-06 budgets, FR-08a places, FR-09
 * tags+crowd). Each Room flow updates the same state so totals recompute
 * immediately after every edit (FR-13).
 */
class CandidateDetailViewModel(
    private val candidateRepository: CandidateRepository,
    private val candidateId: Long,
) : ViewModel() {

    private val _state = MutableStateFlow(CandidateDetailUiState())
    val state: StateFlow<CandidateDetailUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            candidateRepository.observeCandidate(candidateId).collect { candidate ->
                _state.update { it.copy(candidate = candidate) }
            }
        }
        viewModelScope.launch {
            candidateRepository.observePlaces(candidateId).collect { places ->
                _state.update { it.copy(places = places) }
            }
        }
        viewModelScope.launch {
            candidateRepository.observeBudgetItems(candidateId).collect { items ->
                _state.update { it.copy(budgetItems = items) }
            }
        }
        viewModelScope.launch {
            candidateRepository.observeWeather(candidateId).collect { weather ->
                _state.update { it.copy(weather = weather) }
            }
        }
        // Cost sums: re-derive from the item/place flows to keep one source of truth.
        viewModelScope.launch {
            candidateRepository.observeBudgetItems(candidateId).collect { items ->
                _state.update { it.copy(budgetSum = items.sumOf { item -> item.estCost * item.qty }) }
            }
        }
        viewModelScope.launch {
            candidateRepository.observePlaces(candidateId).collect { places ->
                _state.update { it.copy(placeSum = places.sumOf { it.estCost }) }
            }
        }
        viewModelScope.launch {
            candidateRepository.observeVehicleProfile().collect { vehicle ->
                _state.update { it.copy(vehicle = vehicle) }
            }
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
                val message = when {
                    !result.hasCoordinates -> "Destinasi manual belum punya koordinat — jarak & cuaca belum tersedia."
                    !result.homeOriginSet && !result.weatherOk -> "Kota asal belum diatur dan cuaca gagal dimuat. Coba lagi."
                    !result.distanceOk && !result.weatherOk -> "Jarak dan cuaca gagal dimuat. Nilai lama tetap tersimpan — coba lagi."
                    !result.distanceOk -> "Jarak gagal dimuat (kota asal belum diatur?). Cuaca diperbarui."
                    else -> "Jarak & cuaca diperbarui."
                }
                _state.update { it.copy(message = message) }
            },
        )
    }

    fun refreshWeather() {
        runBusy(
            block = {
                val ok = candidateRepository.refreshWeather(candidateId)
                _state.update {
                    it.copy(
                        message = if (ok) "Cuaca diperbarui." else "Cuaca gagal dimuat — snapshot lama tetap dipakai.",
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

    fun deletePlace(placeId: Long) {
        runBusy({ candidateRepository.deletePlace(placeId) }, "Tempat dihapus.")
    }

    /** FR-07: explicit tap inserts the editable fuel line; prerequisites checked in repo. */
    fun insertFuelEstimate() {
        runBusy(
            block = {
                val amount = candidateRepository.insertFuelEstimate(candidateId)
                _state.update {
                    it.copy(
                        message = "Bensin (perkiraan) ditambahkan: ${com.bandingjalan.app.domain.formatRupiah(amount)} — bisa diedit atau dihapus.",
                    )
                }
            },
        )
    }

    /** FR-08b named-place search; empty vs offline states stay distinct. */
    fun searchNamedPlaces(query: String) {
        if (query.isBlank()) {
            _state.update { it.copy(placeResults = emptyList()) }
            return
        }
        runBusy(
            block = {
                val results = candidateRepository.searchNamedPlaces(query)
                _state.update {
                    it.copy(
                        placeResults = results,
                        message = if (results.isEmpty()) {
                            "Tidak ditemukan — coba nama spesifik tempatnya (mis. Farmhouse Lembang)."
                        } else {
                            null
                        },
                    )
                }
            },
        )
    }

    fun addPlaceFromNominatim(result: NominatimResult, category: String, estCost: Long) {
        runBusy(
            block = {
                candidateRepository.addPlaceFromNominatim(candidateId, result, category, estCost)
                _state.update { it.copy(placeResults = emptyList(), message = "Tempat ditambahkan dari Nominatim.") }
            },
        )
    }

    /** FR-15: search geocoding to attach coordinates to this manual candidate. */
    fun searchForUpgrade(query: String) {
        if (query.isBlank()) {
            _state.update { it.copy(upgradeResults = emptyList()) }
            return
        }
        runBusy(
            block = {
                val results = candidateRepository.searchDestinations(query)
                _state.update {
                    it.copy(
                        upgradeResults = results,
                        message = if (results.isEmpty()) "Tidak ada hasil untuk \"$query\". Coba nama kota lain." else null,
                    )
                }
            },
        )
    }

    fun upgradeCandidate(place: GeocodingPlace) {
        runBusy(
            block = {
                val result = candidateRepository.upgradeCandidate(candidateId, place)
                val message = when {
                    !result.distanceOk && !result.weatherOk -> "Koordinat terpasang. Jarak & cuaca belum termuat — coba Muat ulang."
                    !result.distanceOk -> "Koordinat terpasang. Jarak belum termuat (kota asal?), cuaca diperbarui."
                    else -> "Destinasi ditingkatkan: koordinat, jarak & cuaca terpasang. Data lama utuh."
                }
                _state.update { it.copy(upgradeResults = emptyList(), message = message) }
            },
        )
    }

    fun clearMessage() {
        _state.update { it.copy(message = null) }
    }
}
