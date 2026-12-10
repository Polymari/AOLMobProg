package com.bandingjalan.app.ui

import android.content.Intent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bandingjalan.app.AppContainer
import com.bandingjalan.app.domain.budgetStatus
import com.bandingjalan.app.domain.crowdLabel
import com.bandingjalan.app.domain.formatDistance
import com.bandingjalan.app.domain.formatDuration
import com.bandingjalan.app.domain.formatRupiah
import com.bandingjalan.app.domain.isIsoDate
import com.bandingjalan.app.ui.theme.BrandMotion

/**
 * Compare (FR-10): side-by-side scoreboard. The app never auto-picks a
 * winner — the organizer taps "Pilih ini" and saves a planned date.
 */
@Composable
fun CompareScreen(
    container: AppContainer,
    groupId: Long,
    onBack: () -> Unit,
    onOpenItinerary: () -> Unit,
) {
    val viewModel: CompareViewModel = viewModel(
        factory = SimpleViewModelFactory {
            CompareViewModel(container.tripGroupRepository, container.candidateRepository, groupId)
        },
    )
    val state by viewModel.state.collectAsState()
    var selectedCandidateId by remember { mutableStateOf<Long?>(null) }
    var plannedDate by remember { mutableStateOf("") }
    var dateError by remember { mutableStateOf<String?>(null) }
    val reducedMotion = rememberReducedMotion()

    Scaffold(topBar = { ScreenTopBar("Bandingkan", onBack) }) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 16.dp),
        ) {
            item {
                state.group?.let { group ->
                    Text(
                        "${group.name} • ${group.peopleCount} orang • budget ${formatRupiah(group.totalBudget)}",
                        style = MaterialTheme.typography.titleSmall,
                    )
                }
                ErrorMessage(state.message)
                if (state.busy) Row { CircularProgressIndicator() }
                if (state.rows.isEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Belum ada destinasi untuk dibandingkan. Tambahkan dulu di layar Atur trip.")
                }
                state.decision?.let { decision ->
                    val winner = state.rows.firstOrNull { it.candidate.id == decision.candidateId }?.candidate
                    InfoCard {
                        Text("Pilihan tersimpan", style = MaterialTheme.typography.titleSmall)
                        Text("${winner?.name ?: "Destinasi #${decision.candidateId}"} • ${decision.plannedDate}")
                        OutlinedButton(onClick = onOpenItinerary) { Text("Lihat itinerary") }
                    }
                }
            }
            items(state.rows, key = { it.candidate.id }) { row ->
                val candidate = row.candidate
                val groupBudget = state.group?.totalBudget ?: 0L
                val status = budgetStatus(row.total, groupBudget)
                val isSelected = selectedCandidateId == candidate.id
                InfoCard {
                    Text(candidate.name, style = MaterialTheme.typography.titleMedium)
                    candidate.admin1?.let { Text(it, style = MaterialTheme.typography.bodySmall) }

                    val budgetText = if (status.isWithinBudget) {
                        "Sesuai (sisa ${formatRupiah(status.diff)})"
                    } else {
                        "Melebihi ${formatRupiah(status.diff)}"
                    }
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                        Text(
                            "Total estimasi",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        AnimatedRupiah(row.total)
                    }
                    LabeledRow(
                        "Status budget",
                        budgetText,
                        valueColor = if (status.isWithinBudget) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.error
                        },
                    )
                    val animatedRatio by animateFloatAsState(
                        targetValue = status.ratio,
                        animationSpec = if (reducedMotion) {
                            snap()
                        } else {
                            tween(BrandMotion.COUNT_DURATION_MS, easing = FastOutSlowInEasing)
                        },
                        label = "budgetRatio",
                    )
                    if (row.total > 0) {
                        LinearProgressIndicator(
                            progress = { animatedRatio },
                            color = if (status.isWithinBudget) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.error
                            },
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        )
                    }
                    val distanceText = if (candidate.distanceM != null) {
                        "${formatDistance(candidate.distanceM)} • ${formatDuration(candidate.durationS)} (tanpa macet)"
                    } else {
                        "Belum ada jarak"
                    }
                    LabeledRow("Jarak dari kota asal", distanceText)
                    LabeledRow(
                        "Kecocokan aktivitas",
                        row.fitPct?.let { "$it%" } ?: "belum dinilai",
                    )
                    LabeledRow(
                        "Keramaian (perkiraanmu)",
                        if (candidate.expectedCrowd == null) crowdLabel(null)
                        else "${crowdLabel(candidate.expectedCrowd)} (${candidate.expectedCrowd}/5)",
                    )
                    Button(
                        onClick = { selectedCandidateId = candidate.id },
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 48.dp),
                    ) {
                        Text(if (isSelected) "Dipilih: ${candidate.name}" else "Pilih ini")
                    }
                }
            }
            item {
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = plannedDate,
                    onValueChange = { plannedDate = it; dateError = null },
                    label = { Text("Tanggal rencana (yyyy-MM-dd)") },
                    supportingText = { Text("Format yyyy-MM-dd, mis. 2026-12-13") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                ErrorMessage(dateError)
                PrimaryButton(
                    text = "Simpan pilihan",
                    enabled = selectedCandidateId != null && !state.busy,
                ) {
                    val chosen = selectedCandidateId
                    if (chosen != null) {
                        if (isIsoDate(plannedDate.trim())) {
                            viewModel.decide(chosen, plannedDate) { onOpenItinerary() }
                        } else {
                            dateError = "Tanggal harus format yyyy-MM-dd, mis. 2026-12-13."
                        }
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

/**
 * Itinerary (FR-11): winner summary read entirely from Room — works in
 * airplane mode and after force-stop (KPI-2 checklist).
 */
@Composable
fun ItineraryScreen(
    container: AppContainer,
    groupId: Long,
    onBack: () -> Unit,
) {
    val viewModel: ItineraryViewModel = viewModel(
        factory = SimpleViewModelFactory {
            ItineraryViewModel(container.tripGroupRepository, container.candidateRepository, groupId)
        },
    )
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current

    Scaffold(topBar = { ScreenTopBar("Itinerary", onBack) }) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 16.dp),
        ) {
            item {
                if (!state.loaded) {
                    Text("Memuat…")
                } else if (state.decision == null || state.candidate == null) {
                    Text("Belum ada pilihan untuk trip ini. Buka Bandingkan lalu pilih pemenang.")
                } else {
                    val decision = state.decision!!
                    val candidate = state.candidate!!
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                    ) {
                        Text(
                            candidate.name,
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.weight(1f),
                        )
                        Stamp("Pilihan tersimpan")
                    }
                    state.group?.let { group ->
                        Text("${group.name} • ${group.peopleCount} orang • budget ${formatRupiah(group.totalBudget)}")
                    }
                    LabeledRow("Tanggal rencana", decision.plannedDate)
                    candidate.admin1?.let { LabeledRow("Wilayah", it) }
                    val distanceText = if (candidate.distanceM != null) {
                        "${formatDistance(candidate.distanceM)} • ${formatDuration(candidate.durationS)} (tanpa macet)"
                    } else {
                        "Belum ada jarak"
                    }
                    LabeledRow("Jarak dari kota asal", distanceText)
                    LabeledRow("Total estimasi", formatRupiah(state.total))
                    state.group?.let { group ->
                        val status = budgetStatus(state.total, group.totalBudget)
                        LabeledRow(
                            "Status budget",
                            if (status.isWithinBudget) "Sesuai (sisa ${formatRupiah(status.diff)})"
                            else "Melebihi ${formatRupiah(status.diff)}",
                            valueColor = if (status.isWithinBudget) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.error
                            },
                        )
                    }
                    LabeledRow(
                        "Keramaian (perkiraanmu)",
                        if (candidate.expectedCrowd == null) crowdLabel(null)
                        else "${crowdLabel(candidate.expectedCrowd)} (${candidate.expectedCrowd}/5)",
                    )

                    // Share itinerary (FA-FR-07): plain-text summary via Android share sheet.
                    val shareStatus = state.group?.let { group ->
                        val status = budgetStatus(state.total, group.totalBudget)
                        if (status.isWithinBudget) "Sesuai (sisa ${formatRupiah(status.diff)})"
                        else "Melebihi ${formatRupiah(status.diff)}"
                    } ?: "—"
                    Button(
                        onClick = {
                            val text = buildShareText(
                                candidate = candidate,
                                plannedDate = decision.plannedDate,
                                statusText = shareStatus,
                                total = state.total,
                                places = state.places,
                                budgetItems = state.budgetItems,
                                weather = state.weather,
                            )
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, text)
                            }
                            context.startActivity(Intent.createChooser(send, "Bagikan itinerary"))
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text("Bagikan") }
                    Spacer(modifier = Modifier.height(8.dp))

                    SectionTitle("Tempat (${state.places.size})")
                    if (state.places.isEmpty()) {
                        Text("Belum ada tempat yang ditambahkan.")
                    }
                    state.places.forEach { place ->
                        TicketLeaderRow(
                            label = place.name,
                            sub = place.category,
                            amountText = formatRupiah(place.estCost),
                        )
                    }

                    SectionTitle("Rincian budget (${state.budgetItems.size})")
                    if (state.budgetItems.isEmpty()) {
                        Text("Belum ada rincian budget.")
                    }
                    state.budgetItems.forEach { item ->
                        TicketLeaderRow(
                            label = item.label,
                            sub = "${item.qty} × ${formatRupiah(item.estCost)}",
                            amountText = formatRupiah(item.estCost * item.qty),
                        )
                    }

                    SectionTitle("Cuaca tersimpan")
                    if (state.weather.isEmpty()) {
                        Text("—")
                    } else {
                        InfoCard {
                            state.weather.forEach { snapshot ->
                                Text("${snapshot.date}: ${snapshot.tempMin?.toInt() ?: "—"}–${snapshot.tempMax?.toInt() ?: "—"}°C")
                            }
                            val fetchedAt = state.weather.maxOfOrNull { it.fetchedAt }
                            if (fetchedAt != null) {
                                Text("Diperbarui ${formatFetchedAt(fetchedAt)}", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        "Semua data di atas dibaca dari penyimpanan lokal dan tetap bisa dibuka offline.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}
