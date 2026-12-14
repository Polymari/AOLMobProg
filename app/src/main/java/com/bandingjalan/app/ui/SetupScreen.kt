package com.bandingjalan.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bandingjalan.app.AppContainer
import com.bandingjalan.app.data.db.CandidateEntity
import com.bandingjalan.app.domain.formatDistance
import com.bandingjalan.app.domain.formatDuration
import com.bandingjalan.app.domain.hasDuplicateName
import com.bandingjalan.app.domain.parseTags
import com.bandingjalan.app.ui.theme.E3CardSurface
import com.bandingjalan.app.ui.theme.E3Error
import com.bandingjalan.app.ui.theme.E3Line
import com.bandingjalan.app.ui.theme.E3OliveText
import com.bandingjalan.app.ui.theme.E3Paper
import com.bandingjalan.app.ui.theme.E3PrimaryContainer
import com.bandingjalan.app.ui.theme.E3SecondaryContainer
import com.bandingjalan.app.ui.theme.E3SurfaceContainer
import com.bandingjalan.app.ui.theme.E3Terracotta
import com.bandingjalan.app.ui.theme.E3TerracottaText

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
    var addMode by remember { mutableStateOf(0) }
    var mapPickerOpen by remember { mutableStateOf(false) }

    var duplicateCandidateName by remember { mutableStateOf<String?>(null) }
    var pendingCandidateAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    fun guardDuplicateCandidate(targetName: String, action: () -> Unit) {
        if (hasDuplicateName(candidates.map { it.name }, targetName)) {
            duplicateCandidateName = targetName.trim()
            pendingCandidateAction = action
        } else {
            action()
        }
    }

    fun submitGroup() {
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

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = E3Paper,
        unfocusedContainerColor = E3Paper,
        unfocusedBorderColor = E3Line,
        focusedBorderColor = E3Terracotta,
    )

    Scaffold(
        containerColor = E3Paper,
        topBar = {
            ScreenTopBar(
                title = if (groupId == null) "Trip baru" else "Atur trip",
                onBack = onBack,
                eyebrow = "PENGATURAN TRIP",
            )
        },
        bottomBar = {
            Surface(color = E3CardSurface) {
                Column {
                    HorizontalDivider(color = E3Line)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (groupId != null && candidates.isNotEmpty()) {
                            OutlinedButton(
                                onClick = { submitGroup() },
                                enabled = !busy,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, E3Line),
                                modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                            ) { Text("Simpan", style = MaterialTheme.typography.labelLarge) }
                            Button(
                                onClick = { onOpenCompare(groupId) },
                                enabled = !busy,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = E3Terracotta,
                                    contentColor = E3CardSurface,
                                ),
                                modifier = Modifier.weight(1.3f).heightIn(min = 52.dp),
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.CompareArrows, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Bandingkan (${candidates.size})", style = MaterialTheme.typography.labelLarge)
                            }
                        } else {
                            PrimaryButton(
                                text = if (groupId == null) "Simpan trip-group" else "Simpan perubahan",
                                enabled = !busy,
                                modifier = Modifier.padding(vertical = 0.dp),
                            ) { submitGroup() }
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 28.dp),
        ) {
            // ---- Trip Group Form Card ----
            item {
                SectionTitle("Detail trip-group")
                JournalCard {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it; nameError = null },
                        label = { Text("Nama trip (mis. Keluarga — Sabtu)") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    ErrorMessage(nameError)
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedTextField(
                            value = people,
                            onValueChange = { people = it; peopleError = null },
                            label = { Text("Orang") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = fieldColors,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(0.75f),
                        )
                        OutlinedTextField(
                            value = budget,
                            onValueChange = { budget = it; budgetError = null },
                            label = { Text("Total budget (Rp)") },
                            placeholder = { Text("800000") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = fieldColors,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1.25f),
                        )
                    }
                    ErrorMessage(peopleError ?: budgetError)
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        "Aktivitas yang disukai",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    TagChips(selected = tags, onToggle = { tag ->
                        tags = tags.toMutableSet().apply { if (!add(tag)) remove(tag) }
                    })
                    if (busy) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Memproses…", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    ErrorMessage(message)
                }
            }

            if (groupId == null) {
                item {
                    JournalCard {
                        Text(
                            "Simpan trip-group dulu, lalu kamu bisa langsung menambahkan destinasi kandidat di layar ini.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                // ---- Candidates Section ----
                item { SectionTitle("Destinasi kandidat (${candidates.size})") }
                if (candidates.isEmpty()) {
                    item {
                        JournalCard {
                            Text(
                                "Belum ada destinasi. Tambahkan kandidat lewat pencarian API, preset cepat, atau manual di bawah.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                items(candidates, key = { it.id }) { candidate ->
                    CandidateSummaryCard(candidate = candidate, onClick = { onOpenCandidate(candidate.id) })
                }

                // ---- Add Destination Section ----
                item {
                    SectionTitle("Tambah destinasi")
                    JournalCard {
                        SegmentedTabs(
                            options = listOf("Cari tempat", "Preset cepat", "Manual"),
                            selectedIndex = addMode,
                            onSelect = { addMode = it },
                        )
                        Spacer(modifier = Modifier.height(14.dp))

                        if (addMode == 0) {
                            Text(
                                "Cari kota, pantai, kafe, taman hiburan, atau landmark — atau pilih titik langsung di peta.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedTextField(
                                    value = destinationQuery,
                                    onValueChange = { destinationQuery = it },
                                    placeholder = {
                                        Text(
                                            "Mis. Farmhouse Lembang, Bandung",
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                    trailingIcon = {
                                        if (destinationQuery.isNotEmpty()) {
                                            IconButton(onClick = { destinationQuery = "" }) {
                                                Icon(Icons.Rounded.Close, contentDescription = "Hapus")
                                            }
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = fieldColors,
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                    keyboardActions = KeyboardActions(
                                        onSearch = {
                                            if (!busy && destinationQuery.isNotBlank()) {
                                                viewModel.searchDestinations(destinationQuery)
                                            }
                                        },
                                    ),
                                    modifier = Modifier.weight(1f),
                                )
                                Button(
                                    onClick = { viewModel.searchDestinations(destinationQuery) },
                                    enabled = !busy && destinationQuery.isNotBlank(),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = E3Terracotta,
                                        contentColor = E3CardSurface,
                                    ),
                                    modifier = Modifier.height(56.dp),
                                ) { Text("Cari") }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            FilledTonalButton(
                                onClick = { mapPickerOpen = true },
                                enabled = !busy,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = E3PrimaryContainer,
                                    contentColor = E3TerracottaText,
                                ),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp),
                            ) {
                                Icon(Icons.Rounded.Map, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Pilih titik langsung di peta", style = MaterialTheme.typography.labelLarge)
                            }
                            if (results.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(10.dp))
                                results.forEach { place ->
                                    JournalCard(
                                        onClick = {
                                            guardDuplicateCandidate(place.name) {
                                                viewModel.addFromPlaceItem(place)
                                            }
                                        },
                                        contentPadding = PaddingValues(12.dp),
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                ) {
                                                    Text(
                                                        place.name,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f, fill = false),
                                                    )
                                                    MetricPill(
                                                        text = place.typeLabel,
                                                        containerColor = E3SurfaceContainer,
                                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                                val sub = place.subtitle()
                                                if (sub.isNotBlank()) {
                                                    Text(
                                                        sub,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Icon(Icons.Rounded.Add, contentDescription = null, tint = E3Terracotta)
                                        }
                                    }
                                }
                            }
                        } else if (addMode == 1) {
                            Text(
                                "Pilih destinasi populer Indonesia (koordinat sudah siap):",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            viewModel.presets.forEachIndexed { idx, preset ->
                                if (idx > 0) HorizontalDivider(color = E3Line)
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(preset.name, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            preset.admin1,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    FilledTonalButton(
                                        onClick = { guardDuplicateCandidate(preset.name) { viewModel.addPreset(preset) } },
                                        enabled = !busy,
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.filledTonalButtonColors(
                                            containerColor = E3PrimaryContainer,
                                            contentColor = E3TerracottaText,
                                        ),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        modifier = Modifier.heightIn(min = 38.dp),
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Tambah", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        } else {
                            Text(
                                "Tidak ketemu di pencarian? Tambahkan nama destinasi secara manual (tetap bisa ditingkatkan nanti).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedTextField(
                                    value = manualName,
                                    onValueChange = { manualName = it },
                                    placeholder = { Text("Nama destinasi manual") },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = fieldColors,
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                                Button(
                                    onClick = {
                                        val toAdd = manualName
                                        guardDuplicateCandidate(toAdd) {
                                            viewModel.addManual(toAdd)
                                            manualName = ""
                                        }
                                    },
                                    enabled = !busy && manualName.isNotBlank(),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = E3Terracotta,
                                        contentColor = E3CardSurface,
                                    ),
                                    modifier = Modifier.height(56.dp),
                                ) { Text("Tambah") }
                            }
                        }
                    }
                }

                // ---- Quiet Destructive Action at Bottom ----
                item {
                    Spacer(modifier = Modifier.height(16.dp))
                    TextButton(
                        onClick = { viewModel.deleteGroup(onDeleted) },
                        enabled = !busy,
                        colors = ButtonDefaults.textButtonColors(contentColor = E3Error),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Hapus trip-group ini")
                    }
                }
            }
        }
    }

    if (mapPickerOpen) {
        MapPickerDialog(
            title = "Pilih destinasi di peta",
            reverseGeocode = { lat, lng -> viewModel.reverseGeocode(lat, lng) },
            onDismiss = { mapPickerOpen = false },
            onConfirm = { picked ->
                mapPickerOpen = false
                guardDuplicateCandidate(picked.name) {
                    viewModel.addFromPlaceItem(picked)
                }
            },
        )
    }

    if (pendingCandidateAction != null) {
        AlertDialog(
            containerColor = E3CardSurface,
            onDismissRequest = {
                pendingCandidateAction = null
                duplicateCandidateName = null
            },
            title = { Text("Destinasi sudah ada", style = MaterialTheme.typography.titleLarge) },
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
                ) { Text("Tetap tambah", color = E3Terracotta) }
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
    JournalCard(onClick = onClick, contentPadding = PaddingValues(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(E3PrimaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.Place,
                    contentDescription = null,
                    tint = E3Terracotta,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        candidate.name,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    MetricPill(
                        text = candidate.source,
                        containerColor = E3SurfaceContainer,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.height(3.dp))
                val distanceLabel = if (candidate.distanceM == null) {
                    "Belum ada jarak & durasi"
                } else {
                    "${formatDistance(candidate.distanceM)} · ${formatDuration(candidate.durationS)}"
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        Icons.Rounded.Route,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = listOfNotNull(candidate.admin1, distanceLabel).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                Icons.Rounded.ChevronRight,
                contentDescription = "Buka detail",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
