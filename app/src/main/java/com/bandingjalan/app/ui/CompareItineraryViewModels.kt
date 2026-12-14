package com.bandingjalan.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bandingjalan.app.data.db.BudgetItemEntity
import com.bandingjalan.app.data.db.CandidateEntity
import com.bandingjalan.app.data.db.DecisionEntity
import com.bandingjalan.app.data.db.HomeOriginEntity
import com.bandingjalan.app.data.db.PlaceEntity
import com.bandingjalan.app.data.db.TripGroupEntity
import com.bandingjalan.app.data.db.WeatherSnapshotEntity
import com.bandingjalan.app.data.repository.CandidateRepository
import com.bandingjalan.app.data.repository.DestinationMedia
import com.bandingjalan.app.data.repository.TripGroupRepository
import com.bandingjalan.app.domain.activityFitPct
import com.bandingjalan.app.domain.candidateTotal
import com.bandingjalan.app.domain.parseTags
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** One candidate fully priced/fitted for the Compare scoreboard (FR-10). */
data class CompareRow(
    val candidate: CandidateEntity,
    val total: Long,
    val budgetSum: Long,
    val placeSum: Long,
    val fitPct: Int?,
)

data class CompareUiState(
    val group: TripGroupEntity? = null,
    val homeOrigin: HomeOriginEntity? = null,
    val rows: List<CompareRow> = emptyList(),
    val decision: DecisionEntity? = null,
    val busy: Boolean = false,
    val message: String? = null,
)

/** Compare (FR-10): loads each candidate's sums from Room + home origin for Map view. */
class CompareViewModel(
    private val tripGroupRepository: TripGroupRepository,
    private val candidateRepository: CandidateRepository,
    private val groupId: Long,
) : ViewModel() {

    private val _state = MutableStateFlow(CompareUiState())
    val state: StateFlow<CompareUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            tripGroupRepository.observeGroup(groupId).collect { group ->
                _state.update { it.copy(group = group) }
            }
        }
        viewModelScope.launch {
            candidateRepository.observeHomeOrigin().collect { home ->
                _state.update { it.copy(homeOrigin = home) }
            }
        }
        viewModelScope.launch {
            candidateRepository.observeDecision(groupId).collect { decision ->
                _state.update { it.copy(decision = decision) }
            }
        }
        viewModelScope.launch {
            candidateRepository.observeCandidates(groupId).collect { candidates ->
                val groupTags = parseTags(_state.value.group?.activityTags)
                val rows = candidates.map { candidate ->
                    val budgetSum = candidateRepository.budgetSumOnce(candidate.id)
                    val placeSum = candidateRepository.placeSumOnce(candidate.id)
                    val places = candidateRepository.placesOnce(candidate.id)
                    CompareRow(
                        candidate = candidate,
                        total = candidateTotal(budgetSum, placeSum),
                        budgetSum = budgetSum,
                        placeSum = placeSum,
                        fitPct = activityFitPct(
                            groupTags = groupTags,
                            candidateTags = parseTags(candidate.activityTags),
                            placeCategories = places.map { it.category },
                        ),
                    )
                }
                _state.update { it.copy(rows = rows) }
            }
        }
    }

    fun decide(candidateId: Long, plannedDate: String, onSaved: () -> Unit) {
        viewModelScope.launch {
            _state.update { it.copy(busy = true, message = null) }
            try {
                candidateRepository.decide(groupId, candidateId, plannedDate)
                onSaved()
            } catch (e: Exception) {
                _state.update { it.copy(message = e.toUserMessage()) }
            } finally {
                _state.update { it.copy(busy = false) }
            }
        }
    }

    fun clearMessage() {
        _state.update { it.copy(message = null) }
    }
}

data class ItineraryUiState(
    val group: TripGroupEntity? = null,
    val homeOrigin: HomeOriginEntity? = null,
    val decision: DecisionEntity? = null,
    val candidate: CandidateEntity? = null,
    val places: List<PlaceEntity> = emptyList(),
    val budgetItems: List<BudgetItemEntity> = emptyList(),
    val weather: List<WeatherSnapshotEntity> = emptyList(),
    val routePoints: List<Pair<Double, Double>> = emptyList(),
    val media: DestinationMedia? = null,
    val total: Long = 0,
    val loaded: Boolean = false,
)

/**
 * Itinerary (FR-11): core summary comes 100% from Room (offline-first);
 * route polyline and cover photo enrich progressively when online.
 */
class ItineraryViewModel(
    private val tripGroupRepository: TripGroupRepository,
    private val candidateRepository: CandidateRepository,
    private val groupId: Long,
) : ViewModel() {

    private val _state = MutableStateFlow(ItineraryUiState())
    val state: StateFlow<ItineraryUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            candidateRepository.observeHomeOrigin().collect { home ->
                _state.update { it.copy(homeOrigin = home) }
                val cand = _state.value.candidate
                if (home != null && cand?.lat != null && cand.lng != null) {
                    val geom = candidateRepository.fetchRouteGeometry(home.lat, home.lng, cand.lat, cand.lng)
                    if (geom.isNotEmpty()) _state.update { it.copy(routePoints = geom) }
                }
            }
        }
        viewModelScope.launch {
            candidateRepository.observeDecision(groupId).collect { decision ->
                if (decision == null) {
                    _state.update { it.copy(decision = null, loaded = true) }
                    return@collect
                }
                val tripGroup = tripGroupRepository.groupOnce(groupId)
                val candidate = candidateRepository.candidateOnce(decision.candidateId)
                val places = candidateRepository.placesOnce(decision.candidateId)
                val budgetItems = candidateRepository.budgetItemsOnce(decision.candidateId)
                val weather = candidateRepository.weatherOnce(decision.candidateId)
                val budgetSum = candidateRepository.budgetSumOnce(decision.candidateId)
                val placeSum = candidateRepository.placeSumOnce(decision.candidateId)
                _state.update {
                    it.copy(
                        group = tripGroup,
                        decision = decision,
                        candidate = candidate,
                        places = places,
                        budgetItems = budgetItems,
                        weather = weather,
                        total = candidateTotal(budgetSum, placeSum),
                        loaded = true,
                    )
                }
                if (candidate?.lat != null && candidate.lng != null) {
                    launch {
                        val media = candidateRepository.fetchDestinationMedia(candidate.name, candidate.lat, candidate.lng)
                        _state.update { it.copy(media = media) }
                    }
                    val home = _state.value.homeOrigin
                    if (home != null) {
                        launch {
                            val geom = candidateRepository.fetchRouteGeometry(home.lat, home.lng, candidate.lat, candidate.lng)
                            if (geom.isNotEmpty()) _state.update { it.copy(routePoints = geom) }
                        }
                    }
                }
            }
        }
    }
}
