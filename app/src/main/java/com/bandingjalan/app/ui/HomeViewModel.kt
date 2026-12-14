package com.bandingjalan.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bandingjalan.app.data.db.HomeOriginEntity
import com.bandingjalan.app.data.db.TripGroupEntity
import com.bandingjalan.app.data.db.VehicleProfileEntity
import com.bandingjalan.app.data.repository.HomeRepository
import com.bandingjalan.app.data.repository.PlaceSearchItem
import com.bandingjalan.app.data.repository.TripGroupRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Profile/Home settings state: Kota asal (search, GPS, map picker) + vehicle profile. */
class HomeViewModel(
    private val homeRepository: HomeRepository,
    private val tripGroupRepository: TripGroupRepository,
) : ViewModel() {

    val origin: StateFlow<HomeOriginEntity?> = homeRepository.observeOrigin()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val groups: StateFlow<List<TripGroupEntity>> = tripGroupRepository.observeGroups()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val vehicle: StateFlow<VehicleProfileEntity?> = homeRepository.observeVehicle()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _searchResults = MutableStateFlow<List<PlaceSearchItem>>(emptyList())
    val searchResults: StateFlow<List<PlaceSearchItem>> = _searchResults.asStateFlow()

    private val _searching = MutableStateFlow(false)
    val searching: StateFlow<Boolean> = _searching.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun searchHome(query: String) {
        if (query.isBlank()) {
            _searchResults.value = emptyList()
            return
        }
        viewModelScope.launch {
            _searching.value = true
            _message.value = null
            try {
                _searchResults.value = homeRepository.searchUniversal(query)
                if (_searchResults.value.isEmpty()) {
                    _message.value = "Tidak ditemukan, coba nama kota atau kawasan lain."
                }
            } catch (e: Exception) {
                _searchResults.value = emptyList()
                _message.value = e.toUserMessage()
            } finally {
                _searching.value = false
            }
        }
    }

    suspend fun reverseGeocode(lat: Double, lng: Double): PlaceSearchItem =
        homeRepository.reverseGeocode(lat, lng)

    fun pickHome(item: PlaceSearchItem) {
        viewModelScope.launch {
            _searching.value = true
            _message.value = null
            try {
                homeRepository.saveOrigin(item)
                _searchResults.value = emptyList()
                _message.value = "Kota asal disimpan: ${item.name}"
            } catch (e: Exception) {
                _message.value = e.toUserMessage()
            } finally {
                _searching.value = false
            }
        }
    }

    fun pickHomeFromGps(lat: Double, lng: Double) {
        viewModelScope.launch {
            _searching.value = true
            _message.value = null
            try {
                val resolved = homeRepository.reverseGeocode(lat, lng)
                homeRepository.saveOrigin(resolved)
                _searchResults.value = emptyList()
                _message.value = "Lokasi GPS disimpan: ${resolved.name}"
            } catch (e: Exception) {
                _message.value = e.toUserMessage()
            } finally {
                _searching.value = false
            }
        }
    }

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

    fun setInfoMessage(text: String) {
        _message.value = text
    }

    fun clearMessage() {
        _message.value = null
    }
}
