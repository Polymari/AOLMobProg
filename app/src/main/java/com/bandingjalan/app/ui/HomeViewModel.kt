package com.bandingjalan.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bandingjalan.app.data.api.dto.GeocodingPlace
import com.bandingjalan.app.data.db.HomeOriginEntity
import com.bandingjalan.app.data.db.TripGroupEntity
import com.bandingjalan.app.data.db.VehicleProfileEntity
import com.bandingjalan.app.data.repository.HomeRepository
import com.bandingjalan.app.data.repository.TripGroupRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Home screen state (FR-01 origin + group list). All reads come from Room flows. */
class HomeViewModel(
    private val homeRepository: HomeRepository,
    private val tripGroupRepository: TripGroupRepository,
) : ViewModel() {

    val origin: StateFlow<HomeOriginEntity?> = homeRepository.observeOrigin()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val groups: StateFlow<List<TripGroupEntity>> = tripGroupRepository.observeGroups()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Vehicle profile for the FR-07 fuel estimate (single row, may be null). */
    val vehicle: StateFlow<VehicleProfileEntity?> = homeRepository.observeVehicle()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _searchResults = MutableStateFlow<List<GeocodingPlace>>(emptyList())
    val searchResults: StateFlow<List<GeocodingPlace>> = _searchResults.asStateFlow()

    private val _searching = MutableStateFlow(false)
    val searching: StateFlow<Boolean> = _searching.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    /** Distinct states (FR-03): empty query = no call; no-result and offline differ. */
    fun searchHome(query: String) {
        if (query.isBlank()) {
            _searchResults.value = emptyList()
            return
        }
        viewModelScope.launch {
            _searching.value = true
            _message.value = null
            try {
                _searchResults.value = homeRepository.searchPlaces(query)
                if (_searchResults.value.isEmpty()) {
                    _message.value = "Tidak ditemukan, coba nama lain."
                }
            } catch (e: Exception) {
                _searchResults.value = emptyList()
                _message.value = e.toUserMessage()
            } finally {
                _searching.value = false
            }
        }
    }

    fun pickHome(place: GeocodingPlace) {
        viewModelScope.launch {
            _searching.value = true
            _message.value = null
            try {
                homeRepository.saveOrigin(place)
                _searchResults.value = emptyList()
                _message.value = "Kota asal disimpan: ${place.name.orEmpty()}"
            } catch (e: Exception) {
                _message.value = e.toUserMessage()
            } finally {
                _searching.value = false
            }
        }
    }

    /** FR-07 inputs: consumption km/L + fuel price Rp/L, organizer-entered only. */
    fun saveVehicle(consumptionText: String, priceText: String) {
        val consumption = consumptionText.toDoubleOrNull()
        val price = priceText.toLongOrNull()
        if (consumption == null || price == null) {
            _message.value = "Konsumsi (km/L) dan harga bensin (Rp/L) harus berupa angka."
            return
        }
        viewModelScope.launch {
            try {
                homeRepository.saveVehicle(consumption, price)
                _message.value = "Profil kendaraan disimpan."
            } catch (e: Exception) {
                _message.value = e.toUserMessage()
            }
        }
    }

    fun clearMessage() {
        _message.value = null
    }
}
