package com.bandingjalan.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bandingjalan.app.data.PresetDestination
import com.bandingjalan.app.data.STARTER_PRESETS
import com.bandingjalan.app.data.db.TripGroupEntity
import com.bandingjalan.app.data.repository.CandidateRepository
import com.bandingjalan.app.data.repository.PlaceSearchItem
import com.bandingjalan.app.data.repository.TripGroupRepository
import com.bandingjalan.app.domain.ACTIVITY_TAGS
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Explore state (FA-FR-04): universal Photon place/POI/city search + map pin
 * picker + preset catalog grouped by activity tag.
 */
class ExploreViewModel(
    private val tripGroupRepository: TripGroupRepository,
    private val candidateRepository: CandidateRepository,
) : ViewModel() {

    val groups: StateFlow<List<TripGroupEntity>> = tripGroupRepository.observeGroups()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val presetGroups: List<Pair<String, List<PresetDestination>>> =
        ACTIVITY_TAGS.mapNotNull { tag ->
            val inTag = STARTER_PRESETS.filter { tag in it.tags }
            if (inTag.isEmpty()) null else tag to inTag
        }

    private val _searchResults = MutableStateFlow<List<PlaceSearchItem>>(emptyList())
    val searchResults: StateFlow<List<PlaceSearchItem>> = _searchResults.asStateFlow()

    private val _searching = MutableStateFlow(false)
    val searching: StateFlow<Boolean> = _searching.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun search(query: String) {
        if (query.isBlank()) {
            _searchResults.value = emptyList()
            return
        }
        viewModelScope.launch {
            _searching.value = true
            _message.value = null
            try {
                _searchResults.value = candidateRepository.searchUniversalPlaces(query)
                if (_searchResults.value.isEmpty()) {
                    _message.value = "Tidak ditemukan, coba nama tempat atau kota lain."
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
        candidateRepository.reverseGeocode(lat, lng)

    suspend fun candidateNames(groupId: Long): List<String> =
        candidateRepository.candidatesOnce(groupId).map { it.name }

    fun addPreset(groupId: Long, preset: PresetDestination) {
        viewModelScope.launch {
            _busy.value = true
            _message.value = null
            try {
                candidateRepository.addFromPreset(groupId, preset)
                _message.value = "${preset.name} ditambahkan ke ${groupName(groupId)}."
            } catch (e: Exception) {
                _message.value = e.toUserMessage()
            } finally {
                _busy.value = false
            }
        }
    }

    fun addPlaceItem(groupId: Long, item: PlaceSearchItem) {
        viewModelScope.launch {
            _busy.value = true
            _message.value = null
            try {
                candidateRepository.addFromPlaceSearch(groupId, item)
                _message.value = "${item.name} ditambahkan ke ${groupName(groupId)}."
            } catch (e: Exception) {
                _message.value = e.toUserMessage()
            } finally {
                _busy.value = false
            }
        }
    }

    private fun groupName(groupId: Long): String =
        groups.value.firstOrNull { it.id == groupId }?.name ?: "trip"
}
