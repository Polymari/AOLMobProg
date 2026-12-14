package com.bandingjalan.app.ui

import android.content.Intent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bandingjalan.app.AppContainer
import com.bandingjalan.app.domain.budgetStatus
import com.bandingjalan.app.domain.crowdLabel
import com.bandingjalan.app.domain.formatDistance
import com.bandingjalan.app.domain.formatDuration
import com.bandingjalan.app.domain.formatRupiah
import com.bandingjalan.app.domain.isIsoDate
import com.bandingjalan.app.domain.perPersonCost
import com.bandingjalan.app.domain.weatherCodeLabel
import com.bandingjalan.app.ui.theme.BrandMotion
import com.bandingjalan.app.ui.theme.E3CardSurface
import com.bandingjalan.app.ui.theme.E3Error
import com.bandingjalan.app.ui.theme.E3Line
import com.bandingjalan.app.ui.theme.E3Olive
import com.bandingjalan.app.ui.theme.E3OliveText
import com.bandingjalan.app.ui.theme.E3Paper
import com.bandingjalan.app.ui.theme.E3PrimaryContainer
import com.bandingjalan.app.ui.theme.E3SurfaceContainer
import com.bandingjalan.app.ui.theme.E3Terracotta
import com.bandingjalan.app.ui.theme.E3TerracottaText
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Compare (FR-10): side-by-side scoreboard + interactive MapLibre Map toggle,
 * per-person budget split, calendar date picker, and explicit winner save.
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
    var focusedMapCandidateId by remember { mutableStateOf<Long?>(null) }
    var viewMode by remember { mutableStateOf(0) } // 0 = Daftar, 1 = Peta
    var plannedDate by remember { mutableStateOf("") }
    var dateError by remember { mutableStateOf<String?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
    val reducedMotion = rememberReducedMotion()

    Scaffold(
        containerColor = E3Paper,
        topBar = {
            ScreenTopBar(title = "Bandingkan", onBack = onBack, eyebrow = "PILIH PEMENANG")
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 32.dp),
        ) {
            item {
                state.group?.let { group ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MetricPill(
                            text = group.name,
                            containerColor = E3PrimaryContainer,
                            contentColor = E3TerracottaText,
                        )
                        MetricPill(
                            text = "${group.peopleCount} orang",
                            icon = Icons.Rounded.Group,
                            containerColor = E3CardSurface,
                        )
                        MetricPill(
                            text = formatRupiah(group.totalBudget),
                            icon = Icons.Rounded.AccountBalanceWallet,
                            containerColor = E3CardSurface,
                        )
                    }
                }

                if (state.rows.isNotEmpty()) {
                    SegmentedTabs(
                        options = listOf("Daftar (${state.rows.size})", "Peta"),
                        selectedIndex = viewMode,
                        onSelect = { viewMode = it },
                        modifier = Modifier.padding(bottom = 10.dp),
                    )
                }

                ErrorMessage(state.message)
                if (state.busy) Row { CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp) }
                if (state.rows.isEmpty()) {
                    JournalCard {
                        Text(
                            "Belum ada destinasi untuk dibandingkan. Tambahkan kandidat dulu di layar Atur trip.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                state.decision?.let { decision ->
                    val winner = state.rows.firstOrNull { it.candidate.id == decision.candidateId }?.candidate
                    JournalCard(oliveTint = true, onClick = onOpenItinerary) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = E3Olive,
                                modifier = Modifier.size(24.dp),
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "PILIHAN TERSIMPAN",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = E3OliveText,
                                )
                                Text(
                                    "${winner?.name ?: "Destinasi #${decision.candidateId}"} · ${formatIndonesianDate(decision.plannedDate)}",
                                    style = MaterialTheme.typography.titleSmall,
                                )
                            }
                            Text("Itinerary", style = MaterialTheme.typography.labelLarge, color = E3OliveText)
                            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = E3OliveText)
                        }
                    }
                }
            }

            if (viewMode == 1 && state.rows.isNotEmpty()) {
                // ---- Interactive Map Comparison Mode ----
                item {
                    val groupBudget = state.group?.totalBudget ?: 0L
                    val pins = buildList {
                        state.homeOrigin?.let { h ->
                            add(
                                MapPin(
                                    id = "home",
                                    title = h.name,
                                    lat = h.lat,
                                    lng = h.lng,
                                    colorHex = "#231F1A",
                                    label = "Rumah",
                                    radius = 8.5f,
                                ),
                            )
                        }
                        state.rows.forEach { row ->
                            val c = row.candidate
                            if (c.lat != null && c.lng != null) {
                                val status = budgetStatus(row.total, groupBudget)
                                val colorHex = when {
                                    selectedCandidateId == c.id -> "#B85630"
                                    row.total == 0L -> "#6B6358"
                                    status.isWithinBudget -> "#5D663E"
                                    else -> "#B3261E"
                                }
                                add(
                                    MapPin(
                                        id = "c_${c.id}",
                                        title = c.name,
                                        lat = c.lat,
                                        lng = c.lng,
                                        colorHex = colorHex,
                                        label = c.name,
                                        radius = if (selectedCandidateId == c.id) 11.5f else 9.5f,
                                    ),
                                )
                            }
                        }
                    }
                    if (pins.isEmpty()) {
                        JournalCard {
                            Text(
                                "Belum ada kandidat dengan koordinat untuk ditampilkan di peta.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        JournalCard(contentPadding = PaddingValues(10.dp)) {
                            EmbeddedMapCard(
                                pins = pins,
                                height = 300.dp,
                                onPinClick = { pin ->
                                    if (pin.id.startsWith("c_")) {
                                        focusedMapCandidateId = pin.id.removePrefix("c_").toLongOrNull()
                                    }
                                },
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                "Hijau = Hemat · Merah = Lewat · Terracotta = Dipilih · Ketuk pin untuk detail.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        val focusedRow = state.rows.firstOrNull { it.candidate.id == focusedMapCandidateId }
                            ?: state.rows.firstOrNull { it.candidate.id == selectedCandidateId }
                            ?: state.rows.firstOrNull()
                        if (focusedRow != null) {
                            CompareCandidateCard(
                                row = focusedRow,
                                groupBudget = groupBudget,
                                peopleCount = state.group?.peopleCount ?: 1,
                                isSelected = selectedCandidateId == focusedRow.candidate.id,
                                reducedMotion = reducedMotion,
                                onSelect = { selectedCandidateId = focusedRow.candidate.id },
                            )
                        }
                    }
                }
            } else {
                // ---- Scoreboard List Mode ----
                items(state.rows, key = { it.candidate.id }) { row ->
                    CompareCandidateCard(
                        row = row,
                        groupBudget = state.group?.totalBudget ?: 0L,
                        peopleCount = state.group?.peopleCount ?: 1,
                        isSelected = selectedCandidateId == row.candidate.id,
                        reducedMotion = reducedMotion,
                        onSelect = { selectedCandidateId = row.candidate.id },
                    )
                }
            }

            // ---- Date Picker & Save Decision Card ----
            item {
                SectionTitle("Tetapkan jadwal")
                JournalCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(E3Paper)
                            .border(1.dp, E3Line, RoundedCornerShape(12.dp))
                            .clickable { showDatePicker = true }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(E3PrimaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Rounded.CalendarMonth,
                                contentDescription = null,
                                tint = E3Terracotta,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Tanggal rencana",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = if (plannedDate.isBlank()) "Belum dipilih"
                                else formatIndonesianDate(plannedDate),
                                style = MaterialTheme.typography.titleSmall,
                            )
                        }
                        Text(
                            "Pilih",
                            style = MaterialTheme.typography.labelLarge,
                            color = E3Terracotta,
                        )
                    }
                    ErrorMessage(dateError)
                    Spacer(modifier = Modifier.height(10.dp))
                    PrimaryButton(
                        text = "Simpan pilihan",
                        enabled = selectedCandidateId != null && !state.busy,
                        modifier = Modifier.padding(vertical = 0.dp),
                    ) {
                        val chosen = selectedCandidateId
                        if (chosen != null) {
                            if (isIsoDate(plannedDate.trim())) {
                                viewModel.decide(chosen, plannedDate) { onOpenItinerary() }
                            } else {
                                dateError = "Pilih tanggal rencana dari kalender dulu."
                            }
                        }
                    }
                }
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
                    ) { Text("Pilih", color = E3Terracotta) }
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

@Composable
private fun CompareCandidateCard(
    row: CompareRow,
    groupBudget: Long,
    peopleCount: Int,
    isSelected: Boolean,
    reducedMotion: Boolean,
    onSelect: () -> Unit,
) {
    val candidate = row.candidate
    val status = budgetStatus(row.total, groupBudget)
    val fitKind = when {
        row.total == 0L -> FitKind.NONE
        status.isWithinBudget && status.diff == 0L -> FitKind.PAS
        status.isWithinBudget -> FitKind.HEMAT
        else -> FitKind.LEWAT
    }
    val fitShort = when (fitKind) {
        FitKind.NONE -> "Belum ada estimasi"
        FitKind.PAS -> "Pas budget"
        FitKind.HEMAT -> "Hemat"
        FitKind.LEWAT -> "Lewat budget"
    }

    JournalCard(highlighted = isSelected) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(candidate.name, style = MaterialTheme.typography.titleLarge)
                candidate.admin1?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            FitPill(fitShort, fitKind)
        }

        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "TOTAL ESTIMASI",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                AnimatedRupiah(
                    amount = row.total,
                    style = MaterialTheme.typography.headlineSmall,
                    color = if (row.total > 0) E3TerracottaText else MaterialTheme.colorScheme.onSurface,
                )
                val perPerson = perPersonCost(row.total, peopleCount)
                if (perPerson != null && peopleCount > 1) {
                    Text(
                        "≈ ${formatRupiah(perPerson)} / orang",
                        style = MaterialTheme.typography.labelSmall,
                        color = E3OliveText,
                    )
                }
            }
            Text(
                text = budgetFitText(row.total, status.isWithinBudget, status.diff),
                style = MaterialTheme.typography.labelMedium,
                color = when {
                    row.total == 0L -> MaterialTheme.colorScheme.onSurfaceVariant
                    status.isWithinBudget -> E3Olive
                    else -> E3Error
                },
            )
        }

        val animatedRatio by animateFloatAsState(
            targetValue = status.ratio,
            animationSpec = if (reducedMotion) snap() else spring(
                dampingRatio = BrandMotion.EFFECT_DAMPING,
                stiffness = 300f,
            ),
            label = "budgetRatio",
        )
        if (row.total > 0) {
            Spacer(modifier = Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { animatedRatio },
                color = if (status.isWithinBudget) E3Olive else E3Error,
                trackColor = E3SurfaceContainer,
                strokeCap = StrokeCap.Round,
                modifier = Modifier.fillMaxWidth().height(7.dp),
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider(color = E3Line)
        Spacer(modifier = Modifier.height(8.dp))

        val distanceText = if (candidate.distanceM != null) {
            "${formatDistance(candidate.distanceM)} · ${formatDuration(candidate.durationS)}"
        } else {
            "Belum ada jarak"
        }
        LabeledRow("Jarak (tanpa macet)", distanceText)
        LabeledRow(
            "Kecocokan aktivitas",
            row.fitPct?.let { "$it%" } ?: "Belum dinilai",
        )
        LabeledRow(
            "Keramaian (perkiraanmu)",
            if (candidate.expectedCrowd == null) crowdLabel(null)
            else "${crowdLabel(candidate.expectedCrowd)} (${candidate.expectedCrowd}/5)",
        )

        Spacer(modifier = Modifier.height(12.dp))
        if (isSelected) {
            Button(
                onClick = onSelect,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = E3Terracotta,
                    contentColor = E3CardSurface,
                ),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Dipilih: ${candidate.name}")
            }
        } else {
            OutlinedButton(
                onClick = onSelect,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, if (row.total > 0 && status.isWithinBudget) E3Terracotta else E3Line),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = if (row.total > 0 && status.isWithinBudget) E3TerracottaText else MaterialTheme.colorScheme.onSurface,
                ),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Text("Pilih ini")
            }
        }
    }
}

/**
 * Itinerary (FR-11): offline Travel Journal boarding-pass summary + cover photo,
 * interactive route/stops map, Google Maps turn-by-turn navigation, and share sheet.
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
        containerColor = E3Paper,
        topBar = {
            ScreenTopBar(title = "Itinerary", onBack = onBack, eyebrow = "RINGKASAN PILIHAN")
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 36.dp),
        ) {
            item {
                if (!state.loaded) {
                    JournalCard { Text("Memuat itinerary…") }
                } else if (state.decision == null || state.candidate == null) {
                    JournalCard {
                        Text(
                            "Belum ada pilihan untuk trip ini. Buka layar Bandingkan lalu pilih destinasi terbaik.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    val decision = state.decision!!
                    val candidate = state.candidate!!
                    val status = state.group?.let { budgetStatus(state.total, it.totalBudget) }
                    val fitKind = when {
                        status == null || state.total == 0L -> FitKind.NONE
                        status.isWithinBudget && status.diff == 0L -> FitKind.PAS
                        status.isWithinBudget -> FitKind.HEMAT
                        else -> FitKind.LEWAT
                    }
                    val shareStatus = status?.let {
                        budgetFitText(state.total, it.isWithinBudget, it.diff)
                    } ?: "—"

                    // ---- Optional Cover Photo ----
                    val photoUrl = state.media?.photoUrl
                    if (!photoUrl.isNullOrBlank()) {
                        DestinationHeroPhoto(
                            photoUrl = photoUrl,
                            title = candidate.name,
                            subtitle = state.media?.description ?: candidate.admin1,
                            height = 160.dp,
                            modifier = Modifier.padding(bottom = 10.dp),
                        )
                    }

                    // ---- Travel Journal Ticket Hero Card ----
                    JournalCard(contentPadding = PaddingValues(0.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(E3PrimaryContainer)
                                .padding(horizontal = 18.dp, vertical = 18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                MetricPill(
                                    text = formatIndonesianDate(decision.plannedDate),
                                    icon = Icons.Rounded.CalendarMonth,
                                    containerColor = E3CardSurface,
                                    contentColor = E3TerracottaText,
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(candidate.name, style = MaterialTheme.typography.headlineMedium)
                                state.group?.let { group ->
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        "${group.name} · ${group.peopleCount} orang · budget ${formatRupiah(group.totalBudget)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            CircularStamp("TERPILIH", size = 76.dp)
                        }

                        TicketDivider(
                            topColor = E3PrimaryContainer,
                            bottomColor = E3CardSurface,
                            cutoutColor = E3Paper,
                        )

                        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text(
                                        "TOTAL ESTIMASI",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        formatRupiah(state.total),
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = E3TerracottaText,
                                    )
                                    val people = state.group?.peopleCount ?: 0
                                    val perPerson = perPersonCost(state.total, people)
                                    if (perPerson != null && people > 1) {
                                        Text(
                                            "≈ ${formatRupiah(perPerson)} / orang",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = E3OliveText,
                                        )
                                    }
                                }
                                FitPill(shareStatus, fitKind)
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            HorizontalDivider(color = E3Line)
                            Spacer(modifier = Modifier.height(8.dp))
                            candidate.admin1?.let { LabeledRow("Wilayah", it) }
                            val distanceText = if (candidate.distanceM != null) {
                                "${formatDistance(candidate.distanceM)} · ${formatDuration(candidate.durationS)} (tanpa macet)"
                            } else {
                                "Belum ada jarak"
                            }
                            LabeledRow("Jarak dari rumah", distanceText)
                            LabeledRow(
                                "Keramaian (perkiraanmu)",
                                if (candidate.expectedCrowd == null) crowdLabel(null)
                                else "${crowdLabel(candidate.expectedCrowd)} (${candidate.expectedCrowd}/5)",
                            )
                        }
                    }

                    // ---- Navigation + Share Action Bar ----
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (candidate.lat != null && candidate.lng != null) {
                            PrimaryButton(
                                text = "Mulai navigasi",
                                icon = Icons.Rounded.Navigation,
                                modifier = Modifier.weight(1.25f).padding(vertical = 0.dp),
                            ) {
                                openGoogleMapsNavigation(context, candidate.lat, candidate.lng, candidate.name)
                            }
                            OutlinedButton(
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
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, E3Line),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = E3CardSurface,
                                    contentColor = E3TerracottaText,
                                ),
                                modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Bagikan")
                            }
                        } else {
                            PrimaryButton(
                                text = "Bagikan itinerary",
                                icon = Icons.Rounded.Share,
                                modifier = Modifier.padding(vertical = 0.dp),
                            ) {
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
                            }
                        }
                    }

                    // ---- Interactive Route & Stops Map ----
                    if (candidate.lat != null && candidate.lng != null) {
                        SectionTitle("Peta rute & titik singgah")
                        JournalCard(contentPadding = PaddingValues(10.dp)) {
                            val pins = buildList {
                                state.homeOrigin?.let { h ->
                                    add(
                                        MapPin(
                                            id = "home",
                                            title = h.name,
                                            lat = h.lat,
                                            lng = h.lng,
                                            colorHex = "#231F1A",
                                            label = "Rumah",
                                            radius = 8f,
                                        ),
                                    )
                                }
                                add(
                                    MapPin(
                                        id = "dest",
                                        title = candidate.name,
                                        lat = candidate.lat,
                                        lng = candidate.lng,
                                        colorHex = "#B85630",
                                        label = candidate.name,
                                        radius = 10f,
                                    ),
                                )
                                state.places.forEachIndexed { idx, p ->
                                    if (p.lat != null && p.lng != null) {
                                        add(
                                            MapPin(
                                                id = "stop_${p.id}",
                                                title = p.name,
                                                lat = p.lat,
                                                lng = p.lng,
                                                colorHex = "#5D663E",
                                                label = "${idx + 1}. ${p.name}",
                                                radius = 8f,
                                            ),
                                        )
                                    }
                                }
                            }
                            EmbeddedMapCard(
                                pins = pins,
                                routePoints = state.routePoints,
                                height = 200.dp,
                                navTarget = candidate.lat to candidate.lng,
                                navLabel = candidate.name,
                            )
                        }
                    }

                    // ---- Numbered Stops (Places) ----
                    SectionTitle("Tempat (${state.places.size})")
                    JournalCard {
                        if (state.places.isEmpty()) {
                            Text(
                                "Belum ada tempat yang ditambahkan untuk destinasi ini.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            state.places.forEachIndexed { index, place ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .background(E3PrimaryContainer),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            "${index + 1}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = E3TerracottaText,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Box(modifier = Modifier.weight(1f)) {
                                        TicketLeaderRow(
                                            label = place.name,
                                            sub = place.category,
                                            amountText = formatRupiah(place.estCost),
                                        )
                                    }
                                    if (place.lat != null && place.lng != null) {
                                        IconButton(
                                            onClick = { openGoogleMapsPlace(context, place.lat, place.lng, place.name) },
                                            modifier = Modifier.size(36.dp),
                                        ) {
                                            Icon(
                                                Icons.Rounded.Navigation,
                                                contentDescription = "Buka di Google Maps",
                                                tint = E3Terracotta,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // ---- Receipt-Style Budget Breakdown ----
                    SectionTitle("Rincian budget (${state.budgetItems.size})")
                    JournalCard {
                        if (state.budgetItems.isEmpty()) {
                            Text(
                                "Belum ada rincian budget.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            state.budgetItems.forEach { item ->
                                TicketLeaderRow(
                                    label = item.label,
                                    sub = "${item.qty} × ${formatRupiah(item.estCost)}",
                                    amountText = formatRupiah(item.estCost * item.qty),
                                )
                            }
                        }
                    }

                    // ---- Saved Weather Strip ----
                    SectionTitle("Cuaca tersimpan")
                    if (state.weather.isEmpty()) {
                        JournalCard {
                            Text(
                                "Belum ada cuaca tersimpan. Buka detail destinasi lalu ketuk Segarkan.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        JournalCard {
                            LazyRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                items(state.weather, key = { it.date }) { snapshot ->
                                    val tempText = listOfNotNull(
                                        snapshot.tempMin?.let { "${it.toInt()}°" },
                                        snapshot.tempMax?.let { "${it.toInt()}°" },
                                    ).joinToString("–").ifEmpty { "—" }
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .width(80.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(E3Paper)
                                            .border(1.dp, E3Line, RoundedCornerShape(12.dp))
                                            .padding(vertical = 10.dp, horizontal = 6.dp),
                                    ) {
                                        Text(
                                            shortWeatherDate(snapshot.date),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        WeatherIcon(snapshot.weatherCode, modifier = Modifier.size(22.dp))
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(tempText, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                                        Text(
                                            weatherCodeLabel(snapshot.weatherCode),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                            val fetchedAt = state.weather.maxOfOrNull { it.fetchedAt }
                            if (fetchedAt != null) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    "Diperbarui ${formatFetchedAt(fetchedAt)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            Icons.Rounded.OfflinePin,
                            contentDescription = null,
                            tint = E3Olive,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            "Tersimpan lokal — tetap bisa dibuka tanpa internet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

private fun budgetFitText(total: Long, within: Boolean, diff: Long): String = when {
    total == 0L -> "Belum ada estimasi"
    within && diff == 0L -> "Pas di budget"
    within -> "Hemat ${formatRupiah(diff)}"
    else -> "Lewat ${formatRupiah(diff)}"
}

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
