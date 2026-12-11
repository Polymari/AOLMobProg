package com.bandingjalan.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bandingjalan.app.AppContainer
import com.bandingjalan.app.data.PresetDestination
import com.bandingjalan.app.data.api.dto.GeocodingPlace
import com.bandingjalan.app.data.db.TripGroupEntity
import com.bandingjalan.app.domain.hasDuplicateName
import kotlinx.coroutines.launch

/** What the user tapped "Tambah ke trip" on, pending a trip pick. */
private sealed interface PendingAdd {
    val displayName: String

    data class Preset(val preset: PresetDestination) : PendingAdd {
        override val displayName: String get() = preset.name
    }

    data class Place(val place: GeocodingPlace) : PendingAdd {
        override val displayName: String get() = place.name.orEmpty()
    }
}

/**
 * Explore (FA-FR-04): geocoding search + presets grouped by tag. Every item
 * adds via "Tambah ke trip" → trip picker sheet (groups list; empty state
 * prompts group creation). Duplicate names warn first (FR-16).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExploreScreen(
    container: AppContainer,
    onBack: () -> Unit,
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
    var pending by remember { mutableStateOf<PendingAdd?>(null) }
    var sheetOpen by remember { mutableStateOf(false) }
    var duplicateName by remember { mutableStateOf<String?>(null) }
    var duplicateGroup by remember { mutableStateOf<TripGroupEntity?>(null) }

    fun executeAdd(group: TripGroupEntity) {
        when (val item = pending) {
            is PendingAdd.Preset -> viewModel.addPreset(group.id, item.preset)
            is PendingAdd.Place -> viewModel.addPlace(group.id, item.place)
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

    Scaffold(
        topBar = {
            ScreenTopBar(title = "Jelajahi", onBack = onBack, eyebrow = "TEMUKAN DESTINASI")
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 16.dp),
        ) {
            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it; if (it.isBlank()) searched = false },
                    label = { Text("Cari destinasi (mis. Bandung)") },
                    leadingIcon = { Text("⌕", style = MaterialTheme.typography.titleMedium) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            TextButton(
                                onClick = { query = ""; searched = false },
                                modifier = Modifier.size(48.dp),
                            ) { Text("×", style = MaterialTheme.typography.titleMedium) }
                        }
                    },
                    shape = RoundedCornerShape(50.dp),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row {
                    OutlinedButton(
                        onClick = { viewModel.search(query); searched = true },
                        enabled = !searching && query.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) { Text("Cari") }
                    if (searching) {
                        CircularProgressIndicator(modifier = Modifier.padding(start = 12.dp))
                    }
                }
                results.forEach { place ->
                    Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = listOfNotNull(place.name, place.admin1, place.country)
                                        .joinToString(" — "),
                                    style = MaterialTheme.typography.titleSmall,
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    pending = PendingAdd.Place(place)
                                    sheetOpen = true
                                },
                                enabled = !busy,
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) { Text("Tambah ke trip") }
                        }
                    }
                }
                if (searched && !searching && results.isEmpty() && query.isNotBlank()) {
                    InfoCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            BjMotif(size = 56.dp, filled = true)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Tidak ada hasil", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Tidak ada hasil untuk \"$query\". Coba nama kota lain.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
                // Round 4 audit: suppress the generic error when the friendly
                // no-results line above already explains the empty result.
                if (!(searched && !searching && results.isEmpty() && query.isNotBlank())) {
                    ErrorMessage(message)
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            // ---- Preset catalog grouped by primary tag ----
            viewModel.presetGroups.forEach { (tag, presets) ->
                item { SectionTitle(tag) }
                items(presets.size) { index ->
                    val preset = presets[index]
                    Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(preset.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    preset.admin1,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    pending = PendingAdd.Preset(preset)
                                    sheetOpen = true
                                },
                                enabled = !busy,
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) { Text("Tambah ke trip") }
                        }
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }

    // ---- Trip picker sheet ----
    if (sheetOpen) {
        val sheetState = rememberModalBottomSheetState()
        ModalBottomSheet(
            onDismissRequest = { sheetOpen = false },
            sheetState = sheetState,
            // Round 5 (M3 bottom sheets): explicit drag handle affordance.
            dragHandle = { BottomSheetDefaults.DragHandle() },
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text("Tambah ke trip", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                if (groups.isEmpty()) {
                    Text("Belum ada trip. Buat trip dulu untuk menambahkan destinasi.")
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = {
                            sheetOpen = false
                            onCreateGroup()
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text("Buat trip baru") }
                } else {
                    groups.forEach { group ->
                        Card(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(group.name, style = MaterialTheme.typography.titleSmall)
                                TextButton(
                                    onClick = { pickGroup(group) },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) { Text("Tambahkan ke sini") }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    // ---- FR-16 duplicate warning (warn, never block) ----
    val dupName = duplicateName
    val dupGroup = duplicateGroup
    if (dupName != null && dupGroup != null) {
        AlertDialog(
            onDismissRequest = {
                duplicateName = null
                duplicateGroup = null
                pending = null
            },
            title = { Text("Destinasi sudah ada") },
            text = { Text("\"$dupName\" sudah ada di \"${dupGroup.name}\". Tetap tambah salinan lain?") },
            confirmButton = {
                TextButton(
                    modifier = Modifier.heightIn(min = 48.dp),
                    onClick = {
                        duplicateName = null
                        duplicateGroup = null
                        executeAdd(dupGroup)
                    },
                ) { Text("Tetap tambah") }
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
