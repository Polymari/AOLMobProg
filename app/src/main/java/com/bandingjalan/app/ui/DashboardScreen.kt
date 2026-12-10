package com.bandingjalan.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bandingjalan.app.AppContainer
import com.bandingjalan.app.data.db.TripGroupEntity
import com.bandingjalan.app.domain.formatRupiah
import com.bandingjalan.app.domain.parseTags
import com.bandingjalan.app.ui.theme.BrandMotion

/**
 * Dashboard (FA-FR-01, FullApp spec §7): greeting + sync chip, active trip,
 * recent decisions, quick actions, origin/vehicle summaries, group list.
 * Replaces the old Home content; editors now live in Profile (FA-FR-06).
 */
@Composable
fun DashboardScreen(
    container: AppContainer,
    email: String?,
    syncEnabled: Boolean = false,
    onOpenGroup: (Long) -> Unit,
    onCreateGroup: () -> Unit,
    onExplore: () -> Unit,
    onHistory: () -> Unit,
    onProfile: () -> Unit,
    onOpenItinerary: (Long) -> Unit,
) {
    val viewModel: DashboardViewModel = viewModel(
        factory = SimpleViewModelFactory {
            DashboardViewModel(
                container.homeRepository,
                container.tripGroupRepository,
                container.candidateRepository,
            )
        },
    )
    val origin by viewModel.origin.collectAsState()
    val vehicle by viewModel.vehicle.collectAsState()
    val groups by viewModel.groups.collectAsState()
    val history by viewModel.history.collectAsState()

    Scaffold(
        topBar = { ScreenTopBar("BandingJalan") },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 16.dp),
        ) {
            // ---- Greeting + sync chip (FA-3 wires the real sync state) ----
            item {
                StaggerItem(0) {
                    val greetingName = email?.substringBefore('@')?.takeIf { it.isNotBlank() }
                    Text(
                        text = if (greetingName != null) "Halo, $greetingName" else "Halo",
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    Text(
                        if (syncEnabled) {
                            "Sinkronisasi aktif — data di perangkat ini juga tersimpan aman di akunmu."
                        } else {
                            "Sinkronisasi belum aktif — data tersimpan aman di perangkat ini."
                        },
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }

            // ---- Active trip ----
            val activeTrip = groups.firstOrNull()
            if (activeTrip != null) {
                item {
                    StaggerItem(1) {
                        SectionTitle("Trip aktif")
                        GroupCard(group = activeTrip, onClick = { onOpenGroup(activeTrip.id) })
                    }
                }
            }

            // ---- Recent decisions ----
            if (history.isNotEmpty()) {
                item {
                    StaggerItem(2) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            SectionTitle("Keputusan terakhir")
                            TextButton(onClick = onHistory, modifier = Modifier.heightIn(min = 48.dp)) { Text("Lihat semua") }
                        }
                        history.take(3).forEach { entry ->
                            Card(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                                    .clickable { onOpenItinerary(entry.groupId) },
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(entry.candidateName, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${entry.plannedDate} • ${entry.groupName} • ${formatRupiah(entry.total)}",
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // ---- Quick actions ----
            item {
                StaggerItem(3) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onCreateGroup, modifier = Modifier.heightIn(min = 48.dp)) { Text("Trip baru") }
                        OutlinedButton(onClick = onExplore, modifier = Modifier.heightIn(min = 48.dp)) { Text("Jelajahi") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = onHistory, modifier = Modifier.heightIn(min = 48.dp)) { Text("Riwayat") }
                        TextButton(onClick = onProfile, modifier = Modifier.heightIn(min = 48.dp)) { Text("Profil") }
                    }
                }
            }

            // ---- Origin + vehicle summaries (tap → Profile editors) ----
            item {
                StaggerItem(4) {
                    SectionTitle("Ringkasan")
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                            .clickable(onClick = onProfile),
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("Kota asal", style = MaterialTheme.typography.titleSmall)
                            val current = origin
                            Text(
                                if (current == null) "Belum diatur — ketuk untuk mengatur"
                                else "${current.name}${current.admin1?.let { " — $it" }.orEmpty()}",
                            )
                        }
                    }
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                            .clickable(onClick = onProfile),
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("Profil kendaraan", style = MaterialTheme.typography.titleSmall)
                            val currentVehicle = vehicle
                            Text(
                                if (currentVehicle == null) "Belum diatur — ketuk untuk mengatur"
                                else "Konsumsi ${currentVehicle.consumptionKmpl} km/L • " +
                                    "bensin ${formatRupiah(currentVehicle.fuelPricePerLiter)}/L",
                            )
                        }
                    }
                }
            }

            // ---- All trip groups ----
            item { SectionTitle("Trip-group saya") }
            if (groups.isEmpty()) {
                item {
                    Text("Belum ada trip-group. Tekan \"Trip baru\" untuk mulai membandingkan destinasi.")
                }
            }
            items(groups, key = { it.id }) { group ->
                GroupCard(group = group, onClick = { onOpenGroup(group.id) })
            }
            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}

/** Cards stagger in on first composition (§7.2); instant when reduced motion is on. */
@Composable
private fun StaggerItem(index: Int, content: @Composable () -> Unit) {
    val reducedMotion = rememberReducedMotion()
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }
    val delay = if (reducedMotion) 0 else index * 70
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(BrandMotion.NAV_DURATION_MS, delayMillis = delay)) +
            slideInVertically(tween(BrandMotion.NAV_DURATION_MS, delayMillis = delay)) { it / 3 },
    ) {
        // AnimatedVisibility lays content out in a Box: without this Column,
        // sibling children (texts, rows, title+cards) stack on top of each
        // other instead of flowing vertically.
        Column { content() }
    }
}

@Composable
internal fun GroupCard(group: TripGroupEntity, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable(onClick = onClick),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(group.name, style = MaterialTheme.typography.titleMedium)
            Text("${group.peopleCount} orang • budget ${formatRupiah(group.totalBudget)}")
            val tags = parseTags(group.activityTags)
            if (tags.isNotEmpty()) {
                Text(tags.joinToString(", "), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
