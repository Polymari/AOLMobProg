package com.bandingjalan.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bandingjalan.app.AppContainer
import com.bandingjalan.app.data.db.CandidateEntity
import com.bandingjalan.app.domain.formatDistance
import com.bandingjalan.app.domain.formatDuration
import com.bandingjalan.app.domain.hasDuplicateName
import com.bandingjalan.app.domain.formatRupiah
import com.bandingjalan.app.domain.parseTags

/**
 * Setup (FR-02 fields + FR-03/FR-04 candidate creation).
 * groupId == null means "create new group" (route segment "new").
 */
@Composable
fun SetupScreen(
    container: AppContainer,
    groupId: Long?,
    onBack: () -> Unit,
    onGroupCreated: (Long) -> Unit,
    onOpenCandidate: (Long) -> Unit,
    onOpenCompare: (Long) -> Unit,
    onDeleted: () -> Unit,
) {
    val viewModel: SetupViewModel = viewModel(
        factory = SimpleViewModelFactory {
            SetupViewModel(container.tripGroupRepository, container.candidateRepository, groupId)
        },
    )
    val group by viewModel.group.collectAsState()
    val candidates by viewModel.candidates.collectAsState()
    val results by viewModel.searchResults.collectAsState()
    val busy by viewModel.busy.collectAsState()
    val message by viewModel.message.collectAsState()

    var name by remember(groupId) { mutableStateOf("") }
    var people by remember(groupId) { mutableStateOf("4") }
    var budget by remember(groupId) { mutableStateOf("") }
    var tags by remember(groupId) { mutableStateOf<Set<String>>(emptySet()) }
    var nameError by remember { mutableStateOf<String?>(null) }
    var peopleError by remember { mutableStateOf<String?>(null) }
    var budgetError by remember { mutableStateOf<String?>(null) }
    var initialized by remember(groupId) { mutableStateOf(false) }

    // Prefill once when editing an existing group.
    LaunchedEffect(group) {
        val current = group
        if (current != null && !initialized) {
            name = current.name
            people = current.peopleCount.toString()
            budget = current.totalBudget.toString()
            tags = parseTags(current.activityTags)
            initialized = true
        }
    }

    var destinationQuery by remember { mutableStateOf("") }
    var manualName by remember { mutableStateOf("") }
    // Round 4 (Roadtrippers mode-choice borrow): exactly one add-mode's
    // fields are shown at a time, chosen BEFORE the fields (was: all three
    // stacked in one long scroll). 0 = Cari API, 1 = Preset, 2 = Manual.
    var addMode by remember { mutableStateOf(0) }

    // FR-16 duplicate candidate warning: warn, never silently block.
    var duplicateCandidateName by remember { mutableStateOf<String?>(null) }
    var pendingCandidateAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    fun guardDuplicateCandidate(name: String, action: () -> Unit) {
        if (hasDuplicateName(candidates.map { it.name }, name)) {
            duplicateCandidateName = name.trim()
            pendingCandidateAction = action
        } else {
            action()
        }
    }

    Scaffold(
        topBar = {
            ScreenTopBar(
                title = if (groupId == null) "Trip baru" else "Atur trip",
                onBack = onBack,
                eyebrow = "PENGATURAN TRIP",
            )
        },
        // Round 2 (NN/G touch targets + save visibility): the primary save
        // action is sticky in the bottom bar, always visible without scroll.
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                PrimaryButton(
                    text = if (groupId == null) "Simpan trip-group" else "Simpan perubahan",
                    enabled = !busy,
                ) {
                    val peopleValue = people.toIntOrNull()
                    val budgetValue = budget.toLongOrNull()
                    nameError = if (name.isBlank()) "Nama wajib diisi." else null
                    peopleError = if (peopleValue == null || peopleValue < 1) "Jumlah orang minimal 1." else null
                    budgetError = if (budgetValue == null || budgetValue <= 0) "Budget harus di atas Rp0." else null
                    if (nameError == null && peopleValue != null && budgetValue != null) {
                        if (groupId == null) {
                            viewModel.createGroup(name, peopleValue, budgetValue, tags, onCreated = onGroupCreated)
                        } else {
                            viewModel.updateGroup(name, peopleValue, budgetValue, tags)
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 16.dp),
        ) {
            item {
                SectionTitle("Detail trip-group")
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; nameError = null },
                    label = { Text("Nama (mis. Keluarga — Sabtu)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                ErrorMessage(nameError)
                OutlinedTextField(
                    value = people,
                    onValueChange = { people = it; peopleError = null },
                    label = { Text("Jumlah orang") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                ErrorMessage(peopleError)
                OutlinedTextField(
                    value = budget,
                    onValueChange = { budget = it; budgetError = null },
                    label = { Text("Total budget (Rp, mis. 800000)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                ErrorMessage(budgetError)
                Text("Aktivitas yang disukai:", modifier = Modifier.padding(top = 8.dp))
                TagChips(selected = tags, onToggle = { tag ->
                    tags = tags.toMutableSet().apply { if (!add(tag)) remove(tag) }
                })
                if (busy) {
                    Row { CircularProgressIndicator(); Text("  Memproses…", modifier = Modifier.padding(top = 8.dp)) }
                }
                ErrorMessage(message)
                if (groupId != null) {
                    // Round 7 (Stitch prototypes): destructive action stays
                    // quiet — centered text button, no competing outline.
                    TextButton(
                        onClick = { viewModel.deleteGroup(onDeleted) },
                        enabled = !busy,
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error,
                        ),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) { Text("Hapus trip-group (beserta semua destinasinya)") }
                }
            }

            if (groupId == null) {
                item {
                    Spacer(modifier = Modifier.height(16.dp))
                    Text("Simpan trip-group dulu, lalu tambahkan destinasi di layar yang sama.")
                }
            } else {
                item {
                    SectionTitle("Tambah destinasi")
                    Text("Pilih cara menambahkan, lalu isi bagiannya:")
                    Spacer(modifier = Modifier.height(8.dp))
                    Row {
                        FilterChip(
                            selected = addMode == 0,
                            onClick = { addMode = 0 },
                            leadingIcon = { if (addMode == 0) Text("✓") },
                            label = { Text("Cari API") },
                            modifier = Modifier.padding(end = 8.dp).heightIn(min = 48.dp),
                        )
                        FilterChip(
                            selected = addMode == 1,
                            onClick = { addMode = 1 },
                            leadingIcon = { if (addMode == 1) Text("✓") },
                            label = { Text("Preset cepat") },
                            modifier = Modifier.padding(end = 8.dp).heightIn(min = 48.dp),
                        )
                        FilterChip(
                            selected = addMode == 2,
                            onClick = { addMode = 2 },
                            leadingIcon = { if (addMode == 2) Text("✓") },
                            label = { Text("Manual") },
                            modifier = Modifier.heightIn(min = 48.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    if (addMode == 0) {
                    Text("Cari via API (Open-Meteo), pilih hasil yang benar:")
                    OutlinedTextField(
                        value = destinationQuery,
                        onValueChange = { destinationQuery = it },
                        label = { Text("Nama destinasi (mis. Bandung)") },
                        leadingIcon = { Text("⌕", style = MaterialTheme.typography.titleMedium) },
                        trailingIcon = {
                            if (destinationQuery.isNotEmpty()) {
                                TextButton(
                                    onClick = { destinationQuery = "" },
                                    modifier = Modifier.size(48.dp),
                                ) { Text("×", style = MaterialTheme.typography.titleMedium) }
                            }
                        },
                        shape = RoundedCornerShape(50.dp),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedButton(
                        onClick = { viewModel.searchDestinations(destinationQuery) },
                        enabled = !busy && destinationQuery.isNotBlank(),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text("Cari destinasi") }
                    results.forEach { place ->
                        Card(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                                .clickable {
                                    guardDuplicateCandidate(place.name.orEmpty()) { viewModel.addFromSearch(place) }
                                },
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = listOfNotNull(place.name, place.admin1, place.admin2, place.country)
                                        .joinToString(" — "),
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text("Ketuk untuk menambahkan", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    } else if (addMode == 1) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Preset cepat (tap untuk menambahkan):")
                    viewModel.presets.forEach { preset ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${preset.name} — ${preset.admin1}",
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedButton(
                                onClick = { guardDuplicateCandidate(preset.name) { viewModel.addPreset(preset) } },
                                enabled = !busy,
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text("Tambah")
                            }
                        }
                    }
                    } else {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Tidak ketemu? Tambah manual (nama saja):")
                    OutlinedTextField(
                        value = manualName,
                        onValueChange = { manualName = it },
                        label = { Text("Nama destinasi manual") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedButton(
                        onClick = {
                            val toAdd = manualName
                            guardDuplicateCandidate(toAdd) {
                                viewModel.addManual(toAdd)
                                manualName = ""
                            }
                        },
                        enabled = !busy && manualName.isNotBlank(),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text("Tambah manual") }
                    }
                }

                item { SectionTitle("Destinasi (${candidates.size})") }
                if (candidates.isEmpty()) {
                    item { Text("Belum ada destinasi. Tambahkan lewat pencarian, preset, atau manual di atas.") }
                }
                items(candidates, key = { it.id }) { candidate ->
                    CandidateSummaryCard(candidate = candidate, onClick = { onOpenCandidate(candidate.id) })
                }
                item {
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = { onOpenCompare(groupId) },
                        enabled = candidates.isNotEmpty() && !busy,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) { Text("Bandingkan (${candidates.size})") }
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }

    // FR-16 duplicate candidate warning: proceed or cancel, never silent.
    if (pendingCandidateAction != null) {
        AlertDialog(
            onDismissRequest = {
                pendingCandidateAction = null
                duplicateCandidateName = null
            },
            title = { Text("Destinasi sudah ada") },
            text = { Text("\"${duplicateCandidateName.orEmpty()}\" sudah ada di trip-group ini. Tetap tambah salinan lain?") },
            confirmButton = {
                TextButton(
                    modifier = Modifier.heightIn(min = 48.dp),
                    onClick = {
                        val action = pendingCandidateAction
                        pendingCandidateAction = null
                        duplicateCandidateName = null
                        action?.invoke()
                    },
                ) { Text("Tetap tambah") }
            },
            dismissButton = {
                TextButton(
                    modifier = Modifier.heightIn(min = 48.dp),
                    onClick = {
                        pendingCandidateAction = null
                        duplicateCandidateName = null
                    },
                ) { Text("Batal") }
            },
        )
    }
}

@Composable
private fun CandidateSummaryCard(candidate: CandidateEntity, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable(onClick = onClick),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(candidate.name, style = MaterialTheme.typography.titleMedium)
            val subtitle = listOfNotNull(candidate.admin1, "sumber: ${candidate.source}")
                .joinToString(" • ")
            Text(subtitle, style = MaterialTheme.typography.bodySmall)
            Text(
                text = if (candidate.distanceM == null) {
                    "Belum ada jarak & durasi"
                } else {
                    "${formatDistance(candidate.distanceM)} • ${formatDuration(candidate.durationS)}"
                },
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}
