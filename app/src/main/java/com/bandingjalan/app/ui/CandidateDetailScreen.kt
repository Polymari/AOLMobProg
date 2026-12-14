package com.bandingjalan.app.ui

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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.bandingjalan.app.AppContainer
import com.bandingjalan.app.data.repository.PlaceSearchItem
import com.bandingjalan.app.domain.crowdLabel
import com.bandingjalan.app.domain.formatDistance
import com.bandingjalan.app.domain.formatDuration
import com.bandingjalan.app.domain.formatHourLabel
import com.bandingjalan.app.domain.formatRupiah
import com.bandingjalan.app.domain.hasDuplicateName
import com.bandingjalan.app.domain.parseTags
import com.bandingjalan.app.domain.perPersonCost
import com.bandingjalan.app.domain.weatherCodeLabel
import com.bandingjalan.app.ui.theme.E3CardSurface
import com.bandingjalan.app.ui.theme.E3Error
import com.bandingjalan.app.ui.theme.E3Line
import com.bandingjalan.app.ui.theme.E3OliveText
import com.bandingjalan.app.ui.theme.E3Paper
import com.bandingjalan.app.ui.theme.E3PrimaryContainer
import com.bandingjalan.app.ui.theme.E3SecondaryContainer
import com.bandingjalan.app.ui.theme.E3SurfaceContainer
import com.bandingjalan.app.ui.theme.E3Terracotta
import com.bandingjalan.app.ui.theme.E3TerracottaAccent
import com.bandingjalan.app.ui.theme.E3TerracottaText

/**
 * Candidate detail: Wikipedia cover photo, interactive MapLibre route & stops
 * map, live + 24h hourly + 7-day weather, nearby landmark recommendations,
 * universal Photon place search + map pin picker, budget CRUD + per-person split.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CandidateDetailScreen(
    container: AppContainer,
    candidateId: Long,
    onBack: () -> Unit,
) {
    val viewModel: CandidateDetailViewModel = viewModel(
        factory = SimpleViewModelFactory {
            CandidateDetailViewModel(
                container.candidateRepository,
                container.tripGroupRepository,
                candidateId,
            )
        },
    )
    val state by viewModel.state.collectAsState()
    val candidate = state.candidate
    val context = LocalContext.current

    var budgetLabel by remember { mutableStateOf("") }
    var budgetCost by remember { mutableStateOf("") }
    var budgetQty by remember { mutableStateOf("1") }
    var editingBudgetId by remember { mutableStateOf<Long?>(null) }

    var placeName by remember { mutableStateOf("") }
    var placeCategory by remember { mutableStateOf("") }
    var placeCost by remember { mutableStateOf("") }

    var placeQuery by remember { mutableStateOf("") }
    var selectedPlaceItem by remember { mutableStateOf<PlaceSearchItem?>(null) }
    var placeMapPickerOpen by remember { mutableStateOf(false) }

    var upgradeQuery by remember { mutableStateOf("") }

    var duplicatePlaceName by remember { mutableStateOf<String?>(null) }
    var pendingPlaceAction by remember { mutableStateOf<(() -> Unit)?>(null) }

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
                title = candidate?.name ?: "Detail destinasi",
                onBack = onBack,
                eyebrow = candidate?.admin1 ?: "DESTINASI",
            )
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
                if (candidate == null) {
                    JournalCard { Text("Memuat detail destinasi…") }
                } else {
                    // ---- Real Destination Cover Photo (Wikipedia ID) ----
                    val photoUrl = state.media?.photoUrl
                    if (!photoUrl.isNullOrBlank()) {
                        DestinationHeroPhoto(
                            photoUrl = photoUrl,
                            title = candidate.name,
                            subtitle = state.media?.description ?: candidate.admin1,
                            height = 176.dp,
                            modifier = Modifier.padding(bottom = 10.dp),
                        )
                    }

                    // ---- Location, Interactive Map & Route Hero Card ----
                    JournalCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                candidate.admin1 ?: "Destinasi kandidat",
                                style = MaterialTheme.typography.titleSmall,
                            )
                            MetricPill(
                                text = "Sumber: ${candidate.source}",
                                containerColor = E3SurfaceContainer,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        if (candidate.lat != null && candidate.lng != null) {
                            Spacer(modifier = Modifier.height(12.dp))
                            val mapPins = buildList {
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
                                                id = "p_${p.id}",
                                                title = p.name,
                                                lat = p.lat,
                                                lng = p.lng,
                                                colorHex = "#5D663E",
                                                label = "${idx + 1}. ${p.name}",
                                                radius = 7.5f,
                                            ),
                                        )
                                    }
                                }
                            }
                            EmbeddedMapCard(
                                pins = mapPins,
                                routePoints = state.routePoints,
                                height = 196.dp,
                                navTarget = candidate.lat to candidate.lng,
                                navLabel = candidate.name,
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            val distPrimary = if (candidate.distanceM != null) {
                                formatDistance(candidate.distanceM)
                            } else {
                                "Belum ada"
                            }
                            val distSub = if (candidate.durationS != null) {
                                "${formatDuration(candidate.durationS)} (tanpa macet)"
                            } else {
                                "Atur kota asal di Profil"
                            }
                            DetailMetricBox(
                                modifier = Modifier.weight(1f),
                                icon = Icons.Rounded.Route,
                                label = "Jarak dari rumah",
                                value = distPrimary,
                                sub = distSub,
                            )
                            val coordsValue = if (candidate.lat != null && candidate.lng != null) {
                                "%.3f, %.3f".format(candidate.lat, candidate.lng)
                            } else {
                                "Belum ada"
                            }
                            DetailMetricBox(
                                modifier = Modifier.weight(1f),
                                icon = Icons.Rounded.MyLocation,
                                label = "Koordinat",
                                value = coordsValue,
                                sub = if (candidate.lat != null) "Tersimpan" else "Mode manual",
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedButton(
                            onClick = { viewModel.retryEnrichment() },
                            enabled = !state.busy,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, E3Line),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = E3TerracottaText),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp),
                        ) {
                            if (state.busy) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Muat ulang jarak, rute & cuaca")
                        }
                        ErrorMessage(state.message)
                    }

                    // ---- FR-15 Manual Candidate Coordinate Upgrade ----
                    if (candidate.lat == null || candidate.lng == null) {
                        SectionTitle("Tingkatkan destinasi manual")
                        JournalCard {
                            Text(
                                "Pasang koordinat lewat pencarian tempat agar peta, rute & cuaca langsung muncul.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                OutlinedTextField(
                                    value = upgradeQuery,
                                    onValueChange = { upgradeQuery = it },
                                    placeholder = {
                                        Text("Cari tempat/kota (mis. Cibodas)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = fieldColors,
                                    modifier = Modifier.weight(1f),
                                )
                                Button(
                                    onClick = { viewModel.searchForUpgrade(upgradeQuery) },
                                    enabled = !state.busy && upgradeQuery.isNotBlank(),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = E3Terracotta,
                                        contentColor = E3CardSurface,
                                    ),
                                    modifier = Modifier.height(56.dp),
                                ) { Text("Cari") }
                            }
                            state.upgradeResults.forEach { place ->
                                JournalCard(
                                    onClick = { viewModel.upgradeCandidate(place) },
                                    contentPadding = PaddingValues(12.dp),
                                ) {
                                    Text(place.name, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        place.subtitle().ifBlank { place.typeLabel },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = E3TerracottaText,
                                    )
                                }
                            }
                        }
                    }

                    // ---- Live Current + 24h Hourly + 7-Day Weather Card ----
                    SectionHeader(
                        title = "Cuaca langsung & prakiraan",
                        actionLabel = if ((state.weather.isNotEmpty() || state.liveWeather != null) && !state.busy) "Segarkan" else null,
                        onAction = { viewModel.refreshWeather() },
                    )
                    val liveCond = state.liveWeather?.current
                    val hourly = state.liveWeather?.hourlyNext24h.orEmpty()
                    if (state.weather.isEmpty() && liveCond == null) {
                        JournalCard {
                            Text(
                                "Cuaca belum tersedia. Ketuk \"Muat ulang jarak, rute & cuaca\" di atas.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        JournalCard {
                            if (liveCond != null) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(50.dp)
                                            .clip(CircleShape)
                                            .background(E3PrimaryContainer),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        WeatherIcon(
                                            code = liveCond.weatherCode,
                                            isDay = liveCond.isDay,
                                            modifier = Modifier.size(28.dp),
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "SAAT INI",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = E3TerracottaAccent,
                                        )
                                        Text(
                                            weatherCodeLabel(liveCond.weatherCode),
                                            style = MaterialTheme.typography.titleMedium,
                                        )
                                        val detailLine = listOfNotNull(
                                            liveCond.feelsLikeC?.let { "Terasa ${it.toInt()}°" },
                                            liveCond.humidityPct?.let { "Lembap $it%" },
                                            liveCond.windKmh?.let { "Angin ${it.toInt()} km/j" },
                                        ).joinToString(" · ")
                                        if (detailLine.isNotBlank()) {
                                            Text(
                                                detailLine,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    Text(
                                        "${liveCond.tempC.toInt()}°",
                                        style = MaterialTheme.typography.displayMedium,
                                        color = E3TerracottaText,
                                    )
                                }
                                Spacer(modifier = Modifier.height(14.dp))
                            }

                            if (hourly.isNotEmpty()) {
                                Text(
                                    "24 jam ke depan",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    items(hourly.take(18)) { pt ->
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier
                                                .width(62.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(E3Paper)
                                                .border(1.dp, E3Line, RoundedCornerShape(12.dp))
                                                .padding(vertical = 8.dp, horizontal = 4.dp),
                                        ) {
                                            Text(
                                                formatHourLabel(pt.isoTime),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            WeatherIcon(pt.weatherCode, modifier = Modifier.size(20.dp))
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                pt.tempC?.let { "${it.toInt()}°" } ?: "—",
                                                style = MaterialTheme.typography.labelLarge,
                                            )
                                            Text(
                                                pt.precipProb?.let { "$it%" } ?: "—",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color(0xFF3A6C8E),
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(14.dp))
                            }

                            if (state.weather.isNotEmpty()) {
                                Text(
                                    "Prakiraan ${state.weather.size} hari",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth(),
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
                                                snapshot.precipProb?.let { "$it%" } ?: "—",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color(0xFF3A6C8E),
                                                maxLines = 1,
                                            )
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
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        "Konteks · bukan skor",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    if (fetchedAt != null) {
                                        Text(
                                            "Diperbarui ${formatFetchedAt(fetchedAt)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // ---- Nearby Landmark Recommendations (Wikipedia ID Geosearch) ----
                    if (state.nearbyLandmarks.isNotEmpty()) {
                        SectionTitle("Rekomendasi sekitar")
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            items(state.nearbyLandmarks, key = { it.title }) { landmark ->
                                JournalCard(
                                    modifier = Modifier.width(210.dp),
                                    contentPadding = PaddingValues(0.dp),
                                ) {
                                    if (!landmark.thumbnailUrl.isNullOrBlank()) {
                                        AsyncImage(
                                            model = ImageRequest.Builder(context)
                                                .data(landmark.thumbnailUrl)
                                                .crossfade(true)
                                                .build(),
                                            contentDescription = landmark.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(104.dp),
                                        )
                                    }
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text(
                                            landmark.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (!landmark.description.isNullOrBlank()) {
                                            Text(
                                                landmark.description,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(top = 2.dp),
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(8.dp))
                                        FilledTonalButton(
                                            onClick = { viewModel.addPlaceFromLandmark(landmark) },
                                            enabled = !state.busy,
                                            shape = RoundedCornerShape(10.dp),
                                            colors = ButtonDefaults.filledTonalButtonColors(
                                                containerColor = E3PrimaryContainer,
                                                contentColor = E3TerracottaText,
                                            ),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                            modifier = Modifier.fillMaxWidth().heightIn(min = 38.dp),
                                        ) {
                                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Tambah tempat", style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // ---- Activities & Crowd Rating Card ----
                    SectionTitle("Aktivitas & keramaian")
                    JournalCard {
                        Text("Aktivitas di destinasi ini", style = MaterialTheme.typography.titleSmall)
                        Spacer(modifier = Modifier.height(8.dp))
                        TagChips(
                            selected = parseTags(candidate.activityTags),
                            onToggle = { viewModel.toggleTag(it) },
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        HorizontalDivider(color = E3Line)
                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Keramaian akhir pekan", style = MaterialTheme.typography.titleSmall)
                            MetricPill(
                                text = crowdLabel(candidate.expectedCrowd),
                                containerColor = if (candidate.expectedCrowd != null) E3PrimaryContainer else E3SurfaceContainer,
                                contentColor = if (candidate.expectedCrowd != null) E3TerracottaText else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(E3SurfaceContainer)
                                .border(1.dp, E3Line, RoundedCornerShape(14.dp))
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            (1..5).forEach { level ->
                                val selected = candidate.expectedCrowd == level
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (selected) E3Terracotta else Color.Transparent)
                                        .clickable {
                                            viewModel.setCrowd(if (selected) null else level)
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        level.toString(),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (selected) E3CardSurface else MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            "1 Rendah · 5 Sangat ramai (perkiraanmu sendiri, ketuk ulang untuk hapus).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // ---- Budget Lines Section + Per-Person Cost Split ----
            item {
                SectionTitle("Rincian budget")
                JournalCard(highlighted = state.total > 0) {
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
                            Spacer(modifier = Modifier.height(2.dp))
                            AnimatedRupiah(
                                amount = state.total,
                                style = MaterialTheme.typography.headlineMedium,
                                color = E3TerracottaText,
                            )
                            val people = state.group?.peopleCount ?: 0
                            val perPerson = perPersonCost(state.total, people)
                            if (perPerson != null && people > 1) {
                                Text(
                                    "≈ ${formatRupiah(perPerson)} / orang ($people orang)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = E3OliveText,
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                "Rincian: ${formatRupiah(state.budgetSum)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                "Tempat: ${formatRupiah(state.placeSum)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    val fuelReady = candidate != null && candidate.distanceM != null && state.vehicle != null
                    FilledTonalButton(
                        onClick = { viewModel.insertFuelEstimate() },
                        enabled = !state.busy && fuelReady,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = E3SecondaryContainer,
                            contentColor = E3OliveText,
                        ),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp),
                    ) {
                        Icon(Icons.Rounded.LocalGasStation, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Hitung perkiraan bensin otomatis")
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = when {
                            candidate == null -> "Memuat destinasi…"
                            candidate.distanceM == null -> "Butuh jarak dari kota asal agar bensin bisa dihitung."
                            state.vehicle == null -> "Atur profil kendaraan di tab Profil untuk mengaktifkan."
                            else -> "Jarak ÷ konsumsi × harga bensin (dibulatkan ke Rp1.000 terdekat)."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                JournalCard {
                    Text(
                        if (editingBudgetId != null) "Edit rincian biaya" else "Tambah rincian biaya",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = budgetLabel,
                        onValueChange = { budgetLabel = it },
                        label = { Text("Label (mis. Bensin, Tiket, Makan)") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedTextField(
                            value = budgetCost,
                            onValueChange = { budgetCost = it },
                            label = { Text("Biaya (Rp)") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = fieldColors,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1.3f),
                        )
                        OutlinedTextField(
                            value = budgetQty,
                            onValueChange = { budgetQty = it },
                            label = { Text("Qty") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = fieldColors,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(0.7f),
                        )
                    }
                    val parsedCost = budgetCost.toLongOrNull()
                    val parsedQty = budgetQty.toIntOrNull()
                    ErrorMessage(
                        when {
                            budgetCost.isNotBlank() && parsedCost == null -> "Biaya harus angka rupiah (mis. 15000)."
                            budgetCost.isNotBlank() && parsedCost != null && parsedCost <= 0 -> "Biaya harus lebih dari Rp0."
                            budgetQty.isNotBlank() && parsedQty == null -> "Jumlah harus angka bulat, minimal 1."
                            budgetQty.isNotBlank() && parsedQty != null && parsedQty <= 0 -> "Jumlah minimal 1."
                            else -> null
                        },
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PrimaryButton(
                            text = if (editingBudgetId != null) "Simpan perubahan" else "Tambah item",
                            icon = if (editingBudgetId != null) null else Icons.Rounded.Add,
                            enabled = !state.busy && budgetLabel.isNotBlank() &&
                                (parsedCost?.let { it > 0 } == true) &&
                                (parsedQty?.let { it > 0 } == true),
                            modifier = Modifier.weight(1f).padding(vertical = 0.dp),
                        ) {
                            val cost = parsedCost ?: return@PrimaryButton
                            val qty = parsedQty ?: return@PrimaryButton
                            val editingId = editingBudgetId
                            if (editingId != null) {
                                viewModel.updateBudgetItem(editingId, budgetLabel, cost, qty)
                                budgetLabel = ""; budgetCost = ""; budgetQty = "1"; editingBudgetId = null
                            } else {
                                viewModel.addBudgetItem(budgetLabel, cost, qty)
                                budgetLabel = ""; budgetCost = ""; budgetQty = "1"
                            }
                        }
                        if (editingBudgetId != null) {
                            OutlinedButton(
                                onClick = {
                                    editingBudgetId = null; budgetLabel = ""; budgetCost = ""; budgetQty = "1"
                                },
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, E3Line),
                                modifier = Modifier.heightIn(min = 52.dp),
                            ) { Text("Batal") }
                        }
                    }
                }
            }

            if (state.budgetItems.isNotEmpty()) {
                items(state.budgetItems, key = { "b_${it.id}" }) { item ->
                    JournalCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.label, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${item.qty} × ${formatRupiah(item.estCost)} = ${formatRupiah(item.estCost * item.qty)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = E3TerracottaText,
                                )
                            }
                            IconButton(
                                onClick = {
                                    editingBudgetId = item.id
                                    budgetLabel = item.label
                                    budgetCost = item.estCost.toString()
                                    budgetQty = item.qty.toString()
                                },
                            ) {
                                Icon(
                                    Icons.Rounded.Edit,
                                    contentDescription = "Edit item",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            IconButton(onClick = { viewModel.deleteBudgetItem(item.id) }) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = "Hapus item",
                                    tint = E3Error,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }

            // ---- Places Section (Universal Photon Search + Map Picker + Manual) ----
            item {
                SectionTitle("Tempat di destinasi ini (${state.places.size})")
                JournalCard {
                    Text(
                        "Cari kafe, wisata, restoran, atau mal sekitar — atau tandai langsung di peta.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = placeQuery,
                            onValueChange = { placeQuery = it },
                            placeholder = {
                                Text("Cari (mis. Farmhouse)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = fieldColors,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = { if (!state.busy && placeQuery.isNotBlank()) viewModel.searchPlaces(placeQuery) },
                            ),
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            onClick = { viewModel.searchPlaces(placeQuery) },
                            enabled = !state.busy && placeQuery.isNotBlank(),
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
                        onClick = { placeMapPickerOpen = true },
                        enabled = !state.busy,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = E3PrimaryContainer,
                            contentColor = E3TerracottaText,
                        ),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 42.dp),
                    ) {
                        Icon(Icons.Rounded.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Pilih tempat di peta", style = MaterialTheme.typography.labelMedium)
                    }

                    state.placeResults.forEach { result ->
                        JournalCard(
                            onClick = {
                                selectedPlaceItem = result
                                placeName = result.name
                                placeCategory = result.suggestedTags.firstOrNull() ?: result.typeLabel
                            },
                            contentPadding = PaddingValues(12.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(result.name, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        result.address ?: result.subtitle().ifBlank { result.typeLabel },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                MetricPill(
                                    text = result.typeLabel,
                                    containerColor = E3SurfaceContainer,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    val pickedItem = selectedPlaceItem
                    if (pickedItem != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(E3SecondaryContainer)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "Dipilih: ${pickedItem.name}",
                                style = MaterialTheme.typography.labelMedium,
                                color = E3OliveText,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            TextButton(onClick = { selectedPlaceItem = null }) { Text("Batal") }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = E3Line)
                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = placeName,
                        onValueChange = { placeName = it },
                        label = { Text("Nama tempat") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedTextField(
                            value = placeCategory,
                            onValueChange = { placeCategory = it },
                            label = { Text("Kategori") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = fieldColors,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = placeCost,
                            onValueChange = { placeCost = it },
                            label = { Text("Biaya (Rp, 0=gratis)") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = fieldColors,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    TagChips(
                        selected = if (placeCategory.isBlank()) emptySet() else setOf(placeCategory),
                        onToggle = { placeCategory = it },
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    PrimaryButton(
                        text = "Tambah tempat",
                        icon = Icons.Rounded.Add,
                        enabled = !state.busy && placeName.isNotBlank() && placeCost.toLongOrNull() != null,
                        modifier = Modifier.padding(vertical = 0.dp),
                    ) {
                        val cost = placeCost.toLongOrNull() ?: 0L
                        val pick = selectedPlaceItem
                        val action: () -> Unit = {
                            if (pick != null) {
                                viewModel.addPlaceFromSearch(pick.copy(name = placeName), placeCategory, cost)
                            } else {
                                viewModel.addPlace(placeName, placeCategory, cost)
                            }
                            placeName = ""; placeCategory = ""; placeCost = ""; selectedPlaceItem = null
                        }
                        if (hasDuplicateName(state.places.map { it.name }, placeName)) {
                            duplicatePlaceName = placeName.trim()
                            pendingPlaceAction = action
                        } else {
                            action()
                        }
                    }
                }
            }

            if (state.places.isNotEmpty()) {
                items(state.places, key = { "p_${it.id}" }) { place ->
                    JournalCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(E3PrimaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Rounded.Place,
                                    contentDescription = null,
                                    tint = E3Terracotta,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(place.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${place.category} · ${formatRupiah(place.estCost)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = E3TerracottaText,
                                )
                                place.address?.let {
                                    Text(
                                        it,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            if (place.lat != null && place.lng != null) {
                                IconButton(
                                    onClick = { openGoogleMapsPlace(context, place.lat, place.lng, place.name) },
                                ) {
                                    Icon(
                                        Icons.Rounded.Navigation,
                                        contentDescription = "Buka di Maps",
                                        tint = E3Terracotta,
                                        modifier = Modifier.size(19.dp),
                                    )
                                }
                            }
                            IconButton(onClick = { viewModel.deletePlace(place.id) }) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = "Hapus tempat",
                                    tint = E3Error,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (placeMapPickerOpen) {
        val center = if (candidate?.lat != null && candidate.lng != null) {
            candidate.lat to candidate.lng
        } else {
            -6.9175 to 107.6191
        }
        MapPickerDialog(
            title = "Pilih tempat di peta",
            initialCenter = center,
            reverseGeocode = { lat, lng -> viewModel.reverseGeocode(lat, lng) },
            onDismiss = { placeMapPickerOpen = false },
            onConfirm = { picked ->
                placeMapPickerOpen = false
                selectedPlaceItem = picked
                placeName = picked.name
                placeCategory = picked.suggestedTags.firstOrNull() ?: picked.typeLabel
                if (placeCost.isBlank()) placeCost = "0"
            },
        )
    }

    if (pendingPlaceAction != null) {
        AlertDialog(
            containerColor = E3CardSurface,
            onDismissRequest = {
                pendingPlaceAction = null
                duplicatePlaceName = null
            },
            title = { Text("Tempat sudah ada", style = MaterialTheme.typography.titleLarge) },
            text = { Text("\"${duplicatePlaceName.orEmpty()}\" sudah ada di destinasi ini. Tetap tambah salinan lain?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        val action = pendingPlaceAction
                        pendingPlaceAction = null
                        duplicatePlaceName = null
                        action?.invoke()
                    },
                ) { Text("Tetap tambah", color = E3Terracotta) }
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

@Composable
private fun DetailMetricBox(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    label: String,
    value: String,
    sub: String,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(E3Paper)
            .border(1.dp, E3Line, RoundedCornerShape(12.dp))
            .padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Icon(icon, contentDescription = null, tint = E3Terracotta, modifier = Modifier.size(15.dp))
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            sub,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
