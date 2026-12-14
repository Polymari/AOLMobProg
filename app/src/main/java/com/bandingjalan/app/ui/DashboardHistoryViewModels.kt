package com.bandingjalan.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bandingjalan.app.data.db.DecisionEntity
import com.bandingjalan.app.data.db.HomeOriginEntity
import com.bandingjalan.app.data.db.TripGroupEntity
import com.bandingjalan.app.data.db.VehicleProfileEntity
import com.bandingjalan.app.data.repository.CandidateRepository
import com.bandingjalan.app.data.repository.HomeRepository
import com.bandingjalan.app.data.repository.LiveWeatherBundle
import com.bandingjalan.app.data.repository.TripGroupRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** One row of History / Dashboard recent decisions (FA-FR-01/05). */
data class HistoryEntry(
    val groupId: Long,
    val candidateId: Long,
    val plannedDate: String,
    val groupName: String,
    val candidateName: String,
    val total: Long,
    val createdAt: Long,
)

data class DashboardLiveWeather(
    val locationLabel: String,
    val isHomeOrigin: Boolean,
    val bundle: LiveWeatherBundle,
)

suspend fun buildHistoryEntries(
    groups: List<TripGroupEntity>,
    decisions: List<DecisionEntity>,
    candidateRepository: CandidateRepository,
): List<HistoryEntry> =
    decisions.sortedByDescending { it.createdAt }.mapNotNull { decision ->
        val candidate = candidateRepository.candidateOnce(decision.candidateId) ?: return@mapNotNull null
        val total = candidateRepository.budgetSumOnce(decision.candidateId) +
            candidateRepository.placeSumOnce(decision.candidateId)
        HistoryEntry(
            groupId = decision.groupId,
            candidateId = decision.candidateId,
            plannedDate = decision.plannedDate,
            groupName = groups.firstOrNull { it.id == decision.groupId }?.name ?: "Trip #${decision.groupId}",
            candidateName = candidate.name,
            total = total,
            createdAt = decision.createdAt,
        )
    }

/** Dashboard state (FA-FR-01): origin/vehicle summaries, live weather, groups, recent decisions. */
class DashboardViewModel(
    homeRepository: HomeRepository,
    tripGroupRepository: TripGroupRepository,
    private val candidateRepository: CandidateRepository,
) : ViewModel() {

    val origin: StateFlow<HomeOriginEntity?> = homeRepository.observeOrigin()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val vehicle: StateFlow<VehicleProfileEntity?> = homeRepository.observeVehicle()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val groups: StateFlow<List<TripGroupEntity>> = tripGroupRepository.observeGroups()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val history: StateFlow<List<HistoryEntry>> =
        combine(tripGroupRepository.observeGroups(), candidateRepository.observeAllDecisions()) { groups, decisions ->
            buildHistoryEntries(groups, decisions, candidateRepository)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _liveWeather = MutableStateFlow<DashboardLiveWeather?>(null)
    val liveWeather: StateFlow<DashboardLiveWeather?> = _liveWeather.asStateFlow()

    init {
        viewModelScope.launch {
            combine(homeRepository.observeOrigin(), candidateRepository.observeAllDecisions()) { home, decisions ->
                home to decisions.maxByOrNull { it.createdAt }
            }.collect { (home, latestDecision) ->
                if (home != null) {
                    val bundle = candidateRepository.fetchLiveWeather(home.lat, home.lng)
                    if (bundle?.current != null) {
                        _liveWeather.value = DashboardLiveWeather(home.name, true, bundle)
                        return@collect
                    }
                }
                val candidate = latestDecision?.let { candidateRepository.candidateOnce(it.candidateId) }
                if (candidate?.lat != null && candidate.lng != null) {
                    val bundle = candidateRepository.fetchLiveWeather(candidate.lat, candidate.lng, candidate.id)
                    if (bundle?.current != null) {
                        _liveWeather.value = DashboardLiveWeather(candidate.name, false, bundle)
                    }
                }
            }
        }
    }
}

/** History state (FA-FR-05): every decision across groups, newest first. */
class HistoryViewModel(
    tripGroupRepository: TripGroupRepository,
    candidateRepository: CandidateRepository,
) : ViewModel() {

    val history: StateFlow<List<HistoryEntry>> =
        combine(tripGroupRepository.observeGroups(), candidateRepository.observeAllDecisions()) { groups, decisions ->
            buildHistoryEntries(groups, decisions, candidateRepository)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}
