package com.bandingjalan.app.ui

import android.content.Intent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Compare (FR-10): side-by-side scoreboard. The app never auto-picks a
 * winner — the organizer taps "Pilih ini" and saves a planned date.
 */
@OptIn(ExperimentalMaterial3Api::class)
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
    var showDatePicker by remember { mutableStateOf(false) }
    val reducedMotion = rememberReducedMotion()

    Scaffold(
        topBar = {
            ScreenTopBar(title = "Bandingkan", onBack = onBack, eyebrow = "PILIH PEMENANG")
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 16.dp),
        ) {
            item {
                state.group?.let { group ->
                    Text(
                        "${group.name} • ${group.peopleCount} orang • budget ${formatRupiah(group.totalBudget)}",
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(top = 6.dp),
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
                        OutlinedButton(onClick = onOpenItinerary, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Lihat itinerary") }
                    }
                }
            }
            items(state.rows, key = { it.candidate.id }) { row ->
                val candidate = row.candidate
                val groupBudget = state.group?.totalBudget ?: 0L
                val status = budgetStatus(row.total, groupBudget)
                val isSelected = selectedCandidateId == candidate.id
                InfoCard {
                    // Round 7: fit pill in the card header (label + glyph).
                    val fitKind = when {
                        row.total == 0L -> FitKind.NONE
                        status.isWithinBudget && status.diff == 0L -> FitKind.PAS
                        status.isWithinBudget -> FitKind.HEMAT
                        else -> FitKind.LEWAT
                    }
                    val fitShort = when (fitKind) {
                        FitKind.NONE -> "Belum ada estimasi"
                        FitKind.PAS -> "Pas di budget"
                        FitKind.HEMAT -> "Hemat"
                        FitKind.LEWAT -> "Lewat"
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(candidate.name, style = MaterialTheme.typography.titleMedium)
                            candidate.admin1?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                        }
                        FitPill(fitShort, fitKind)
                    }

                    val budgetText = budgetFitText(row.total, status.isWithinBudget, status.diff)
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
                        // Round 5: color is a redundant cue only — the label
                        // above always spells the fit out in words.
                        valueColor = when {
                            row.total == 0L -> null
                            status.isWithinBudget -> MaterialTheme.colorScheme.secondary
                            else -> MaterialTheme.colorScheme.error
                        },
                    )
                    val animatedRatio by animateFloatAsState(
                        targetValue = status.ratio,
                        animationSpec = if (reducedMotion) {
                            snap()
                        } else {
                            spring(
                                dampingRatio = BrandMotion.EFFECT_DAMPING,
                                stiffness = 300f,
                            )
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
                    // Round 7: only a within-budget pick gets the filled
                    // primary emphasis; the words always carry the meaning.
                    if (row.total > 0 && status.isWithinBudget) {
                        Button(
                            onClick = { selectedCandidateId = candidate.id },
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 48.dp),
                        ) {
                            Text(if (isSelected) "Dipilih: ${candidate.name}" else "Pilih ini")
                        }
                    } else {
                        OutlinedButton(
                            onClick = { selectedCandidateId = candidate.id },
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 48.dp),
                        ) {
                            Text(if (isSelected) "Dipilih: ${candidate.name}" else "Pilih ini")
                        }
                    }
                }
            }
            item {
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            if (plannedDate.isBlank()) "Tanggal rencana"
                            else "Tanggal rencana: $plannedDate",
                        )
                        Text("Pilih tanggal", color = MaterialTheme.colorScheme.primary)
                    }
                }
                Text(
                    "Ketuk untuk memilih dari kalender.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                            dateError = "Pilih tanggal rencana dulu."
                        }
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
        if (showDatePicker) {
            val pickerState = rememberDatePickerState(
                initialSelectedDateMillis = isoDateToUtcMillis(plannedDate)
                    ?: System.currentTimeMillis(),
            )
            DatePickerDialog(
                onDismissRequest = { showDatePicker = false },
                confirmButton = {
                    TextButton(
                        onClick = {
                            pickerState.selectedDateMillis?.let { millis ->
                                plannedDate = utcMillisToIsoDate(millis)
                                dateError = null
                            }
                            showDatePicker = false
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text("Pilih") }
                },
                dismissButton = {
                    TextButton(
                        onClick = { showDatePicker = false },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text("Batal") }
                },
            ) {
                DatePicker(state = pickerState)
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

    Scaffold(
        topBar = {
            ScreenTopBar(title = "Itinerary", onBack = onBack, eyebrow = "RINGKASAN PILIHAN")
        },
    ) { innerPadding ->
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
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                    ) {
                        Text(
                            candidate.name,
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.weight(1f),
                        )
                        CircularStamp("TERPILIH", size = 80.dp)
                    }
                    state.group?.let { group ->
                        Text("${group.name} • ${group.peopleCount} orang • budget ${formatRupiah(group.totalBudget)}")
                    }
                    // Round 5 (FR-11 Wanderlog-style sections): the decision
                    // summary reads as one card before places/budget/weather.
                    SectionTitle("Ringkasan")
                    InfoCard {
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
                                budgetFitText(state.total, status.isWithinBudget, status.diff),
                                valueColor = when {
                                    state.total == 0L -> null
                                    status.isWithinBudget -> MaterialTheme.colorScheme.secondary
                                    else -> MaterialTheme.colorScheme.error
                                },
                            )
                        }
                        LabeledRow(
                            "Keramaian (perkiraanmu)",
                            if (candidate.expectedCrowd == null) crowdLabel(null)
                            else "${crowdLabel(candidate.expectedCrowd)} (${candidate.expectedCrowd}/5)",
                        )
                    }

                    // Share itinerary (FA-FR-07): plain-text summary via Android share sheet.
                    val shareStatus = state.group?.let { group ->
                        val status = budgetStatus(state.total, group.totalBudget)
                        budgetFitText(state.total, status.isWithinBudget, status.diff)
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
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) { Text("Bagikan") }
                    Spacer(modifier = Modifier.height(8.dp))

                    SectionTitle("Tempat (${state.places.size})")
                    if (state.places.isEmpty()) {
                        Text("Belum ada tempat yang ditambahkan.")
                    }
                    // Round 5 (FR-11 Polarsteps-style numbered stops).
                    state.places.forEachIndexed { index, place ->
                        TicketLeaderRow(
                            label = "${index + 1}. ${place.name}",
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
                        Text("Belum ada cuaca tersimpan. Buka detail destinasi lalu ketuk Perbarui cuaca.")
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

/** FR-10 fit coding (Round 5): the words always carry the meaning;
 * color is only a redundant second cue (NNGroup: never color alone). */
private fun budgetFitText(total: Long, within: Boolean, diff: Long): String = when {
    total == 0L -> "Belum ada estimasi"
    within && diff == 0L -> "Pas di budget"
    within -> "Hemat ${formatRupiah(diff)}"
    else -> "Lewat ${formatRupiah(diff)}"
}

// Round 4 (M3 date pickers borrow): the picker speaks UTC epoch millis;
// plannedDate stays the engine's strict yyyy-MM-dd string. No java.time
// (minSdk 24), so both conversions are manual UTC SimpleDateFormat.
private fun isoDateToUtcMillis(iso: String): Long? {
    if (!isIsoDate(iso)) return null
    return try {
        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            isLenient = false
            timeZone = TimeZone.getTimeZone("UTC")
        }.parse(iso)?.time
    } catch (e: Exception) {
        null
    }
}

private fun utcMillisToIsoDate(millis: Long): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }.format(Date(millis))
