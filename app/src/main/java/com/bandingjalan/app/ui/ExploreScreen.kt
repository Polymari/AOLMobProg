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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bandingjalan.app.AppContainer
import com.bandingjalan.app.data.PresetDestination
import com.bandingjalan.app.data.db.TripGroupEntity
import com.bandingjalan.app.data.repository.PlaceSearchItem
import com.bandingjalan.app.domain.formatRupiah
import com.bandingjalan.app.domain.hasDuplicateName
import com.bandingjalan.app.ui.theme.E3CardSurface
import com.bandingjalan.app.ui.theme.E3Line
import com.bandingjalan.app.ui.theme.E3LineStrong
import com.bandingjalan.app.ui.theme.E3Paper
import com.bandingjalan.app.ui.theme.E3PrimaryContainer
import com.bandingjalan.app.ui.theme.E3SurfaceContainer
import com.bandingjalan.app.ui.theme.E3Terracotta
import com.bandingjalan.app.ui.theme.E3TerracottaText
import kotlinx.coroutines.launch

private sealed interface PendingAdd {
    val displayName: String

    data class Preset(val preset: PresetDestination) : PendingAdd {
        override val displayName: String get() = preset.name
    }

    data class Place(val item: PlaceSearchItem) : PendingAdd {
        override val displayName: String get() = item.name
    }
}

/**
 * Explore (FA-FR-04): universal Photon place/POI/city search + drop-pin map
 * picker + filterable preset catalog grouped by activity tag.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExploreScreen(
    container: AppContainer,
    onSelectTab: (MainTab) -> Unit,
    onCreateGroup: () -> Unit,
) {
    val viewModel: ExploreViewModel = viewModel(
        factory = SimpleViewModelFactory {
            ExploreViewModel(container.tripGroupRepository, container.candidateRepository)
        },
    )
    val groups by viewModel.groups.collectAsState()
    val results by viewModel.searchResults.collectAsState()
    val searching by viewModel.searching.collectAsState()
    val busy by viewModel.busy.collectAsState()
    val message by viewModel.message.collectAsState()
    val scope = rememberCoroutineScope()

    var query by remember { mutableStateOf("") }
    var searched by remember { mutableStateOf(false) }
    var selectedTag by remember { mutableStateOf<String?>(null) }
    var pending by remember { mutableStateOf<PendingAdd?>(null) }
    var sheetOpen by remember { mutableStateOf(false) }
    var mapPickerOpen by remember { mutableStateOf(false) }
    var duplicateName by remember { mutableStateOf<String?>(null) }
    var duplicateGroup by remember { mutableStateOf<TripGroupEntity?>(null) }

    fun executeSearch() {
        if (query.isNotBlank() && !searching) {
            viewModel.search(query)
            searched = true
        }
    }

    fun executeAdd(group: TripGroupEntity) {
        when (val item = pending) {
            is PendingAdd.Preset -> viewModel.addPreset(group.id, item.preset)
            is PendingAdd.Place -> viewModel.addPlaceItem(group.id, item.item)
            null -> Unit
        }
        pending = null
        sheetOpen = false
    }

    fun pickGroup(group: TripGroupEntity) {
        val item = pending ?: return
        scope.launch {
            val names = viewModel.candidateNames(group.id)
            if (hasDuplicateName(names, item.displayName)) {
                duplicateName = item.displayName
                duplicateGroup = group
                sheetOpen = false
            } else {
                executeAdd(group)
            }
        }
    }

    val allTags = remember(viewModel.presetGroups) { viewModel.presetGroups.map { it.first } }
    val filteredPresetGroups = remember(viewModel.presetGroups, selectedTag) {
        if (selectedTag == null) viewModel.presetGroups
        else viewModel.presetGroups.filter { it.first == selectedTag }
    }

    Scaffold(
        containerColor = E3Paper,
        topBar = {
            ScreenTopBar(
                title = "Jelajahi",
                eyebrow = "TEMUKAN TEMPAT & KOTA",
                trailing = {
                    OutlinedButton(
                        onClick = { mapPickerOpen = true },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, E3Line),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = E3CardSurface,
                            contentColor = E3TerracottaText,
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.heightIn(min = 38.dp),
                    ) {
                        Icon(Icons.Rounded.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Peta", style = MaterialTheme.typography.labelMedium)
                    }
                },
            )
        },
        bottomBar = {
            AppBottomBar(current = MainTab.Explore, onSelect = onSelectTab)
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 14.dp, bottom = 28.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it; if (it.isBlank()) searched = false },
                        placeholder = {
                            Text(
                                "Cari tempat, pantai, kafe, kota…",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = { query = ""; searched = false }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Hapus pencarian")
                                }
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = E3CardSurface,
                            unfocusedContainerColor = E3CardSurface,
                            unfocusedBorderColor = E3Line,
                            focusedBorderColor = E3Terracotta,
                        ),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { executeSearch() }),
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = { executeSearch() },
                        enabled = !searching && query.isNotBlank(),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = E3Terracotta,
                            contentColor = E3CardSurface,
                        ),
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        modifier = Modifier.height(56.dp),
                    ) {
                        if (searching) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = E3CardSurface,
                            )
                        } else {
                            Text("Cari", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }

                // Universal Place & City Search Results
                if (results.isNotEmpty()) {
                    SectionTitle("Hasil pencarian (${results.size})")
                    results.forEach { place ->
                        DestinationPickCard(
                            name = place.name,
                            subtitle = place.subtitle(),
                            typeBadge = place.typeLabel,
                            enabled = !busy,
                            onAdd = {
                                pending = PendingAdd.Place(place)
                                sheetOpen = true
                            },
                        )
                    }
                }

                if (searched && !searching && results.isEmpty() && query.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    JournalCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            BjMotif(size = 48.dp, filled = true)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Tidak ada hasil", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Tidak ditemukan untuk \"$query\". Coba nama tempat/kota lain atau pilih di peta.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
                if (!(searched && !searching && results.isEmpty() && query.isNotBlank())) {
                    ErrorMessage(message)
                }

                Spacer(modifier = Modifier.height(14.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    item {
                        CategoryFilterPill(
                            label = "Semua",
                            selected = selectedTag == null,
                            onClick = { selectedTag = null },
                        )
                    }
                    items(allTags) { tag ->
                        CategoryFilterPill(
                            label = tag.replaceFirstChar { it.uppercase() },
                            selected = selectedTag == tag,
                            onClick = { selectedTag = if (selectedTag == tag) null else tag },
                        )
                    }
                }
            }

            filteredPresetGroups.forEach { (tag, presets) ->
                item(key = "header_$tag") {
                    SectionTitle(tag.replaceFirstChar { it.uppercase() })
                }
                items(presets.size, key = { idx -> "${tag}_${presets[idx].name}_$idx" }) { index ->
                    val preset = presets[index]
                    DestinationPickCard(
                        name = preset.name,
                        subtitle = preset.admin1,
                        typeBadge = null,
                        enabled = !busy,
                        onAdd = {
                            pending = PendingAdd.Preset(preset)
                            sheetOpen = true
                        },
                    )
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
                pending = PendingAdd.Place(picked)
                sheetOpen = true
            },
        )
    }

    if (sheetOpen) {
        val sheetState = rememberModalBottomSheetState()
        ModalBottomSheet(
            onDismissRequest = { sheetOpen = false },
            sheetState = sheetState,
            containerColor = E3Paper,
            dragHandle = { BottomSheetDefaults.DragHandle(color = E3LineStrong) },
        ) {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                Text(
                    "Tambahkan \"${pending?.displayName.orEmpty()}\"",
                    style = MaterialTheme.typography.titleLarge,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Pilih trip-group tujuan:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(12.dp))
                if (groups.isEmpty()) {
                    JournalCard {
                        Text("Belum ada trip", style = MaterialTheme.typography.titleSmall)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            "Buat trip dulu untuk menambahkan destinasi pilihanmu.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        PrimaryButton("Buat trip baru", icon = Icons.Rounded.Add) {
                            sheetOpen = false
                            onCreateGroup()
                        }
                    }
                } else {
                    groups.forEach { group ->
                        JournalCard(
                            onClick = { pickGroup(group) },
                            contentPadding = PaddingValues(14.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(group.name, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${group.peopleCount} orang · budget ${formatRupiah(group.totalBudget)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Icon(
                                    Icons.Rounded.ChevronRight,
                                    contentDescription = null,
                                    tint = E3Terracotta,
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    val dupName = duplicateName
    val dupGroup = duplicateGroup
    if (dupName != null && dupGroup != null) {
        AlertDialog(
            containerColor = E3CardSurface,
            onDismissRequest = {
                duplicateName = null
                duplicateGroup = null
                pending = null
            },
            title = { Text("Destinasi sudah ada", style = MaterialTheme.typography.titleLarge) },
            text = { Text("\"$dupName\" sudah ada di \"${dupGroup.name}\". Tetap tambah salinan lain?") },
            confirmButton = {
                TextButton(
                    modifier = Modifier.heightIn(min = 48.dp),
                    onClick = {
                        duplicateName = null
                        duplicateGroup = null
                        executeAdd(dupGroup)
                    },
                ) { Text("Tetap tambah", color = E3Terracotta) }
            },
            dismissButton = {
                TextButton(
                    modifier = Modifier.heightIn(min = 48.dp),
                    onClick = {
                        duplicateName = null
                        duplicateGroup = null
                        pending = null
                    },
                ) { Text("Batal") }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategoryFilterPill(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, style = MaterialTheme.typography.labelMedium) },
        shape = RoundedCornerShape(50),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = E3CardSurface,
            labelColor = MaterialTheme.colorScheme.onSurface,
            selectedContainerColor = E3Terracotta,
            selectedLabelColor = E3CardSurface,
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = E3Line,
            selectedBorderColor = E3Terracotta,
        ),
        modifier = Modifier.heightIn(min = 38.dp),
    )
}

@Composable
private fun DestinationPickCard(
    name: String,
    subtitle: String,
    typeBadge: String?,
    enabled: Boolean,
    onAdd: () -> Unit,
) {
    JournalCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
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
                    imageVector = Icons.Rounded.Place,
                    contentDescription = null,
                    tint = E3Terracotta,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val metaLine = listOfNotNull(
                    typeBadge?.takeIf { it.isNotBlank() },
                    subtitle.takeIf { it.isNotBlank() },
                ).joinToString(" · ")
                if (metaLine.isNotBlank()) {
                    Text(
                        metaLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            FilledTonalButton(
                onClick = onAdd,
                enabled = enabled,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = E3PrimaryContainer,
                    contentColor = E3TerracottaText,
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier.heightIn(min = 40.dp),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Tambah", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}
