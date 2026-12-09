package com.bandingjalan.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bandingjalan.app.data.db.DecisionEntity
import com.bandingjalan.app.data.db.HomeOriginEntity
import com.bandingjalan.app.data.db.TripGroupEntity
import com.bandingjalan.app.data.db.VehicleProfileEntity
import com.bandingjalan.app.data.repository.CandidateRepository
import com.bandingjalan.app.data.repository.HomeRepository
import com.bandingjalan.app.data.repository.TripGroupRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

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

/**
 * Maps decisions to display rows using the same sums as Compare/Itinerary.
 * Decisions whose candidate no longer exists (should not happen under FK
 * cascade) are skipped rather than rendered half-empty.
 */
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

/** Dashboard state (FA-FR-01): origin/vehicle summaries, groups, recent decisions. */
class DashboardViewModel(
    homeRepository: HomeRepository,
    tripGroupRepository: TripGroupRepository,
    candidateRepository: CandidateRepository,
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
