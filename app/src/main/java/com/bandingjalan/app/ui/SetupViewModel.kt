package com.bandingjalan.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bandingjalan.app.data.PresetDestination
import com.bandingjalan.app.data.STARTER_PRESETS
import com.bandingjalan.app.data.db.CandidateEntity
import com.bandingjalan.app.data.db.TripGroupEntity
import com.bandingjalan.app.data.repository.CandidateRepository
import com.bandingjalan.app.data.repository.PlaceSearchItem
import com.bandingjalan.app.data.repository.TripGroupRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Setup screen (FR-02 group fields + universal place/POI/city/map-pin candidate creation). */
class SetupViewModel(
    private val tripGroupRepository: TripGroupRepository,
    private val candidateRepository: CandidateRepository,
    private val groupId: Long?,
) : ViewModel() {

    val presets: List<PresetDestination> = STARTER_PRESETS

    val group: StateFlow<TripGroupEntity?> = if (groupId != null) {
        tripGroupRepository.observeGroup(groupId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    } else {
        MutableStateFlow(null)
    }

    val candidates: StateFlow<List<CandidateEntity>> = if (groupId != null) {
        candidateRepository.observeCandidates(groupId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    } else {
        MutableStateFlow(emptyList())
    }

    private val _searchResults = MutableStateFlow<List<PlaceSearchItem>>(emptyList())
    val searchResults: StateFlow<List<PlaceSearchItem>> = _searchResults.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun searchDestinations(query: String) {
        if (query.isBlank()) {
            _searchResults.value = emptyList()
            return
        }
        viewModelScope.launch {
            _busy.value = true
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
                _busy.value = false
            }
        }
    }

    suspend fun reverseGeocode(lat: Double, lng: Double): PlaceSearchItem =
        candidateRepository.reverseGeocode(lat, lng)

    fun createGroup(name: String, people: Int, budget: Long, tags: Set<String>, onCreated: (Long) -> Unit) {
        viewModelScope.launch {
            _busy.value = true
            _message.value = null
            try {
                val id = tripGroupRepository.create(name, people, budget, tags)
                onCreated(id)
            } catch (e: Exception) {
                _message.value = e.toUserMessage()
            } finally {
                _busy.value = false
            }
        }
    }

    fun updateGroup(name: String, people: Int, budget: Long, tags: Set<String>) {
        val id = groupId ?: return
        viewModelScope.launch {
            _busy.value = true
            _message.value = null
            try {
                tripGroupRepository.update(id, name, people, budget, tags)
                _message.value = "Perubahan disimpan."
            } catch (e: Exception) {
                _message.value = e.toUserMessage()
            } finally {
                _busy.value = false
            }
        }
    }

    fun deleteGroup(onDeleted: () -> Unit) {
        val id = groupId ?: return
        viewModelScope.launch {
            _busy.value = true
            try {
                tripGroupRepository.delete(id)
                onDeleted()
            } catch (e: Exception) {
                _message.value = e.toUserMessage()
            } finally {
                _busy.value = false
            }
        }
    }

    fun addFromPlaceItem(item: PlaceSearchItem) {
        val id = groupId ?: return
        viewModelScope.launch {
            _busy.value = true
            _message.value = null
            try {
                candidateRepository.addFromPlaceSearch(id, item)
                _searchResults.value = emptyList()
                _message.value = "${item.name} ditambahkan."
            } catch (e: Exception) {
                _message.value = e.toUserMessage()
            } finally {
                _busy.value = false
            }
        }
    }

    fun addPreset(preset: PresetDestination) {
        val id = groupId ?: return
        viewModelScope.launch {
            _busy.value = true
            _message.value = null
            try {
                candidateRepository.addFromPreset(id, preset)
                _message.value = "${preset.name} ditambahkan dari preset."
            } catch (e: Exception) {
                _message.value = e.toUserMessage()
            } finally {
                _busy.value = false
            }
        }
    }

    fun addManual(name: String) {
        val id = groupId ?: return
        viewModelScope.launch {
            _busy.value = true
            _message.value = null
            try {
                candidateRepository.addManual(id, name)
                _message.value = "${name.trim()} ditambahkan (manual)."
            } catch (e: Exception) {
                _message.value = e.toUserMessage()
            } finally {
                _busy.value = false
            }
        }
    }

    fun clearMessage() {
        _message.value = null
    }
}
