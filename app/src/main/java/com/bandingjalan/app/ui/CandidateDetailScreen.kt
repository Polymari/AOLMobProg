package com.bandingjalan.app.ui

import java.text.SimpleDateFormat
import java.util.Locale

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bandingjalan.app.AppContainer
import com.bandingjalan.app.data.api.dto.NominatimResult
import com.bandingjalan.app.domain.ACTIVITY_TAGS
import com.bandingjalan.app.domain.crowdLabel
import com.bandingjalan.app.domain.formatDistance
import com.bandingjalan.app.domain.formatDuration
import com.bandingjalan.app.domain.formatRupiah
import com.bandingjalan.app.domain.hasDuplicateName
import com.bandingjalan.app.domain.nominatimTag
import com.bandingjalan.app.domain.parseTags
import com.bandingjalan.app.domain.weatherCodeLabel
import com.bandingjalan.app.data.repository.shortName

/**
 * Candidate detail (FR-05/06/08a/09):
 * weather card + OSRM (stored, labelled "tanpa macet"), budget lines CRUD,
 * manual places, tags, and the organizer's own crowd rating.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CandidateDetailScreen(
    container: AppContainer,
    candidateId: Long,
    onBack: () -> Unit,
) {
    val viewModel: CandidateDetailViewModel = viewModel(
        factory = SimpleViewModelFactory { CandidateDetailViewModel(container.candidateRepository, candidateId) },
    )
    val state by viewModel.state.collectAsState()
    val candidate = state.candidate

    // Budget form (add/edit share the fields)
    var budgetLabel by remember { mutableStateOf("") }
    var budgetCost by remember { mutableStateOf("") }
    var budgetQty by remember { mutableStateOf("1") }
    var editingBudgetId by remember { mutableStateOf<Long?>(null) }

    // Place form (manual entry, FR-08a)
    var placeName by remember { mutableStateOf("") }
    var placeCategory by remember { mutableStateOf("") }
    var placeCost by remember { mutableStateOf("") }

    // Nominatim named-place lookup (FR-08b): pick fills the form fields above.
    var placeQuery by remember { mutableStateOf("") }
    var selectedNominatim by remember { mutableStateOf<NominatimResult?>(null) }

    // Manual-candidate upgrade search (FR-15)
    var upgradeQuery by remember { mutableStateOf("") }

    // Duplicate place warning (FR-16): warn, never silently block.
    var duplicatePlaceName by remember { mutableStateOf<String?>(null) }
    var pendingPlaceAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    Scaffold(
        topBar = {
            ScreenTopBar(
                title = candidate?.name ?: "Detail destinasi",
                onBack = onBack,
                eyebrow = candidate?.admin1?.uppercase(),
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 16.dp),
        ) {
            item {
                if (candidate == null) {
                    Text("Memuat…")
                } else {
                    InfoCard {
                        Text(
                            text = listOfNotNull(candidate.admin1, "sumber: ${candidate.source}").joinToString(" • "),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        val coords = if (candidate.lat != null && candidate.lng != null) {
                            "%,.5f, %.5f".format(candidate.lat, candidate.lng)
                        } else {
                            "—"
                        }
                        LabeledRow("Koordinat", coords)
                        val distanceText = if (candidate.distanceM != null) {
                            "${formatDistance(candidate.distanceM)} • ${formatDuration(candidate.durationS)} (tanpa macet)"
                        } else {
                            "Belum ada jarak"
                        }
                        LabeledRow("Jarak dari kota asal", distanceText)
                    }
                    if (state.busy) Row { CircularProgressIndicator() }
                    ErrorMessage(state.message)
                    Row {
                        OutlinedButton(onClick = { viewModel.retryEnrichment() }, enabled = !state.busy, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                            Text("Muat ulang jarak & cuaca")
                        }
                    }

                    // FR-15: manual candidates can attach geocoded coordinates
                    // without losing budget lines, places, tags, or crowd.
                    if (candidate.lat == null || candidate.lng == null) {
                        SectionTitle("Tingkatkan destinasi manual")
                        Text("Cari kota ini via API untuk memasang koordinat, jarak & cuaca. Rincian budget, tempat, dan tag yang sudah diisi tetap utuh.")
                        OutlinedTextField(
                            value = upgradeQuery,
                            onValueChange = { upgradeQuery = it },
                            label = { Text("Cari kota (mis. Cibodas)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedButton(
                            onClick = { viewModel.searchForUpgrade(upgradeQuery) },
                            enabled = !state.busy && upgradeQuery.isNotBlank(),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        ) { Text("Cari koordinat") }
                        state.upgradeResults.forEach { place ->
                            Card(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                                    .clickable { viewModel.upgradeCandidate(place) },
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = listOfNotNull(place.name, place.admin1, place.admin2, place.country)
                                            .joinToString(" — "),
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                    Text("Ketuk untuk memasang koordinat ke destinasi ini", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }

                    SectionTitle("Cuaca 4 hari (konteks, bukan skor)")
                    if (state.weather.isEmpty()) {
                        Text("— (cuaca belum tersedia)")
                    } else {
                        InfoCard {
                            // Round 7: 4-day weather grid from the same real
                            // snapshots (context only, never scored).
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                            ) {
                                state.weather.forEach { snapshot ->
                                    val tempText = listOfNotNull(
                                        snapshot.tempMin?.let { "${it.toInt()}°" },
                                        snapshot.tempMax?.let { "${it.toInt()}°" },
                                    ).joinToString(" – ").ifEmpty { "—" }
                                    val precipText = snapshot.precipProb?.let { "hujan $it%" } ?: "hujan —"
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.padding(horizontal = 4.dp),
                                    ) {
                                        Text(
                                            shortWeatherDate(snapshot.date),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center,
                                        )
                                        Text(tempText, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            precipText,
                                            style = MaterialTheme.typography.bodySmall,
                                            textAlign = TextAlign.Center,
                                        )
                                        Text(
                                            weatherCodeLabel(snapshot.weatherCode),
                                            style = MaterialTheme.typography.labelSmall,
                                            textAlign = TextAlign.Center,
                                        )
                                    }
                                }
                            }
                            val fetchedAt = state.weather.maxOfOrNull { it.fetchedAt }
                            if (fetchedAt != null) {
                                Text(
                                    "Diperbarui ${formatFetchedAt(fetchedAt)}", modifier = Modifier.padding(top = 8.dp),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                        OutlinedButton(onClick = { viewModel.refreshWeather() }, enabled = !state.busy, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                            Text("Segarkan cuaca")
                        }
                    }

                    SectionTitle("Aktivitas destinasi ini")
                    TagChips(
                        selected = parseTags(candidate.activityTags),
                        onToggle = { viewModel.toggleTag(it) },
                    )

                    SectionTitle("Keramaian akhir pekan (perkiraanmu)")
                    Text("Saat ini: ${crowdLabel(candidate.expectedCrowd)}", style = MaterialTheme.typography.bodyMedium)
                    Row(modifier = Modifier.fillMaxWidth()) {
                        (1..5).forEach { level ->
                            FilterChip(
                                selected = candidate.expectedCrowd == level,
                                onClick = {
                                    viewModel.setCrowd(if (candidate.expectedCrowd == level) null else level)
                                },
                                leadingIcon = { if (candidate.expectedCrowd == level) Text("✓") },
                                label = { Text(level.toString()) },
                                modifier = Modifier.padding(end = 8.dp).heightIn(min = 48.dp),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("1 Rendah … 5 Sangat ramai. Ini penilaianmu sendiri, bukan data langsung.", style = MaterialTheme.typography.bodySmall)
                }
            }

            // ---- Budget lines (FR-06) ----
            item {
                SectionTitle("Rincian budget")
                Text(
                    "Total estimasi: ${formatRupiah(state.total)} " +
                        "(rincian ${formatRupiah(state.budgetSum)} + tempat ${formatRupiah(state.placeSum)})",
                    style = MaterialTheme.typography.titleSmall,
                )
                if (state.budgetItems.isEmpty()) {
                    Text("Belum ada rincian. Tambahkan bensin, tiket, makan, parkir…")
                }

                // FR-07 fuel estimate: explicit tap only, never auto-inserted.
                // Disabled with an explanation when a prerequisite is missing.
                val fuelReady = candidate != null && candidate?.distanceM != null && state.vehicle != null
                OutlinedButton(
                    onClick = { viewModel.insertFuelEstimate() },
                    enabled = !state.busy && fuelReady,
                ) { Text("Hitung perkiraan bensin") }
                when {
                    candidate == null -> Text("Memuat destinasi…", style = MaterialTheme.typography.bodySmall)
                    candidate?.distanceM == null -> Text(
                        "Jarak belum tersedia — perkiraan bensin belum bisa dihitung.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    state.vehicle == null -> Text(
                        "Profil kendaraan belum diatur — isi konsumsi & harga bensin di Beranda.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    else -> Text(
                        "Dari jarak tersimpan ÷ konsumsi × harga bensin, dibulatkan ke Rp1.000 terdekat. Hasilnya jadi satu baris yang bisa diedit.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = budgetLabel,
                    onValueChange = { budgetLabel = it },
                    label = { Text("Label (mis. Bensin, Tiket masuk)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = budgetCost,
                    onValueChange = { budgetCost = it },
                    label = { Text("Estimasi biaya per item (Rp)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = budgetQty,
                    onValueChange = { budgetQty = it },
                    label = { Text("Jumlah (qty)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row {
                    OutlinedButton(
                        onClick = {
                            val cost = budgetCost.toLongOrNull()
                            val qty = budgetQty.toIntOrNull()
                            if (budgetLabel.isNotBlank() && cost != null && qty != null && cost > 0 && qty > 0) {
                                val editingId = editingBudgetId
                                if (editingId != null) {
                                    viewModel.updateBudgetItem(editingId, budgetLabel, cost, qty)
                                    budgetLabel = ""; budgetCost = ""; budgetQty = "1"; editingBudgetId = null
                                } else {
                                    viewModel.addBudgetItem(budgetLabel, cost, qty)
                                    budgetLabel = ""; budgetCost = ""; budgetQty = "1"
                                }
                            }
                        },
                        enabled = !state.busy && budgetLabel.isNotBlank() &&
                            (budgetCost.toLongOrNull()?.let { it > 0 } == true) &&
                            (budgetQty.toIntOrNull()?.let { it > 0 } == true),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) { Text(if (editingBudgetId != null) "Simpan perubahan" else "Tambah item") }
                    if (editingBudgetId != null) {
                        OutlinedButton(onClick = {
                            editingBudgetId = null; budgetLabel = ""; budgetCost = ""; budgetQty = "1"
                        }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Batal edit") }
                    }
                }
                // Round 5 (NNGroup errors): explain an unusable form beside
                // the fields — but only once the user has typed something.
                val parsedCost = budgetCost.toLongOrNull()
                val parsedQty = budgetQty.toIntOrNull()
                ErrorMessage(
                    when {
                        budgetCost.isNotBlank() && parsedCost == null -> "Biaya harus angka rupiah (mis. 15000)."
                        budgetCost.isNotBlank() && parsedCost != null && parsedCost <= 0 -> "Biaya harus lebih dari Rp0."
                        budgetQty.isNotBlank() && parsedQty == null -> "Jumlah harus angka bulat, minimal 1."
                        budgetQty.isNotBlank() && parsedQty != null && parsedQty <= 0 -> "Jumlah minimal 1."
                        else -> null
                    }
                )
            }
            if (state.budgetItems.isNotEmpty()) {
                items(state.budgetItems, key = { it.id }) { item ->
                    InfoCard {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.label, style = MaterialTheme.typography.titleSmall)
                                Text("${item.qty} × ${formatRupiah(item.estCost)} = ${formatRupiah(item.estCost * item.qty)}")
                            }
                            OutlinedButton(onClick = {
                                editingBudgetId = item.id
                                budgetLabel = item.label
                                budgetCost = item.estCost.toString()
                                budgetQty = item.qty.toString()
                            }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Edit") }
                            OutlinedButton(onClick = { viewModel.deleteBudgetItem(item.id) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Hapus") }
                        }
                    }
                }
            }

            // ---- Places (FR-08a manual + FR-08b Nominatim named lookup) ----
            item {
                SectionTitle("Tempat di destinasi ini")
                Text("Cari tempat bernama spesifik via Nominatim (online), atau tambah manual — manual selalu tersedia, juga offline. Kategori memakai set yang sama agar ikut dihitung ke kecocokan.")

                // FR-08b: specific-name lookup. Picking a result fills the
                // form below; biaya tetap diisi organizer, tidak pernah dibuat-buat.
                OutlinedTextField(
                    value = placeQuery,
                    onValueChange = { placeQuery = it },
                    label = { Text("Cari nama tempat (mis. Farmhouse Lembang)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedButton(
                    onClick = { viewModel.searchNamedPlaces(placeQuery) },
                    enabled = !state.busy && placeQuery.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) { Text("Cari tempat bernama") }
                state.placeResults.forEach { result ->
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                            .clickable {
                                selectedNominatim = result
                                placeName = result.shortName().orEmpty()
                                placeCategory = nominatimTag(result.osmClass, result.type)
                                    .ifEmpty { result.type.orEmpty() }
                            },
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(result.shortName().orEmpty(), style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = listOfNotNull(result.type, result.displayName).joinToString(" • "),
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Text("Ketuk untuk mengisi formulir tempat di bawah", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                val nominatimPick = selectedNominatim
                if (nominatimPick != null) {
                    Text(
                        "Dipilih dari Nominatim: ${nominatimPick.shortName().orEmpty()} — periksa kategori & isi estimasi biaya, lalu Tambah tempat.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    OutlinedButton(onClick = { selectedNominatim = null }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Urungkan pilihan Nominatim") }
                }

                if (state.places.isEmpty()) {
                    Text("Belum ada tempat.")
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = placeName,
                    onValueChange = { placeName = it },
                    label = { Text("Nama tempat (mis. Farmhouse Lembang)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = placeCategory,
                    onValueChange = { placeCategory = it },
                    label = { Text("Kategori (mis. kuliner)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                TagChips(
                    selected = if (placeCategory.isBlank()) emptySet() else setOf(placeCategory),
                    onToggle = { placeCategory = it },
                )
                OutlinedTextField(
                    value = placeCost,
                    onValueChange = { placeCost = it },
                    label = { Text("Estimasi biaya (Rp, 0 = gratis)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedButton(
                    onClick = {
                        val cost = placeCost.toLongOrNull() ?: 0L
                        val pick = selectedNominatim
                        val action: () -> Unit = {
                            if (pick != null) {
                                viewModel.addPlaceFromNominatim(pick, placeCategory, cost)
                            } else {
                                viewModel.addPlace(placeName, placeCategory, cost)
                            }
                            placeName = ""; placeCategory = ""; placeCost = ""; selectedNominatim = null
                        }
                        if (hasDuplicateName(state.places.map { it.name }, placeName)) {
                            duplicatePlaceName = placeName.trim()
                            pendingPlaceAction = action
                        } else {
                            action()
                        }
                    },
                    enabled = !state.busy && placeName.isNotBlank() && placeCost.toLongOrNull() != null,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) { Text("Tambah tempat") }
                Spacer(modifier = Modifier.height(24.dp))
            }
            if (state.places.isNotEmpty()) {
                items(state.places, key = { it.id }) { place ->
                    InfoCard {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(place.name, style = MaterialTheme.typography.titleSmall)
                                Text("${place.category} • ${formatRupiah(place.estCost)} • ${place.source}")
                                place.address?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                            }
                            OutlinedButton(onClick = { viewModel.deletePlace(place.id) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Hapus") }
                        }
                    }
                }
                item { Spacer(modifier = Modifier.height(24.dp)) }
            }
        }
    }

    // FR-16 duplicate place warning: proceed or cancel, never silent.
    if (pendingPlaceAction != null) {
        AlertDialog(
            onDismissRequest = {
                pendingPlaceAction = null
                duplicatePlaceName = null
            },
            title = { Text("Tempat sudah ada") },
            text = { Text("\"${duplicatePlaceName.orEmpty()}\" sudah ada di destinasi ini. Tetap tambah salinan lain?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        val action = pendingPlaceAction
                        pendingPlaceAction = null
                        duplicatePlaceName = null
                        action?.invoke()
                    },
                ) { Text("Tetap tambah") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        pendingPlaceAction = null
                        duplicatePlaceName = null
                    },
                ) { Text("Batal") }
            },
        )
    }
}

/** Round 9: short id-ID day label for the weather grid ("9 Des"), parsed
 *  from the stored ISO date; falls back to the raw value. */
private fun shortWeatherDate(iso: String): String = runCatching {
    val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(iso)!!
    SimpleDateFormat("d MMM", Locale("in", "ID")).format(parsed)
}.getOrDefault(iso)
