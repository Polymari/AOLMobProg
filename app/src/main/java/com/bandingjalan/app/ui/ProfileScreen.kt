package com.bandingjalan.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bandingjalan.app.AppContainer
import com.bandingjalan.app.BuildConfig
import com.bandingjalan.app.data.sync.SyncRunResult
import com.bandingjalan.app.domain.formatRupiah
import kotlinx.coroutines.launch

/**
 * Profile/settings (FA-FR-06, FullApp spec §7): account card + sign-out,
 * Kota asal editor (moved from Home, FR-01 behavior unchanged), vehicle
 * profile editor (FR-07), live sync (FA-3), app version.
 */
@Composable
fun ProfileScreen(
    container: AppContainer,
    email: String?,
    syncEnabled: Boolean = false,
    onSyncNow: suspend () -> SyncRunResult = { SyncRunResult(false, message = "Sinkronisasi belum aktif.") },
    onSignOut: () -> Unit,
    onBack: () -> Unit,
) {
    val viewModel: HomeViewModel = viewModel(
        factory = SimpleViewModelFactory {
            HomeViewModel(container.homeRepository, container.tripGroupRepository)
        },
    )
    val origin by viewModel.origin.collectAsState()
    val vehicle by viewModel.vehicle.collectAsState()
    val results by viewModel.searchResults.collectAsState()
    val searching by viewModel.searching.collectAsState()
    val message by viewModel.message.collectAsState()

    var query by remember { mutableStateOf("") }
    var showSearch by remember { mutableStateOf(false) }
    var vehicleConsumption by remember { mutableStateOf("") }
    var vehiclePrice by remember { mutableStateOf("") }
    var vehiclePrefilled by remember { mutableStateOf(false) }
    var syncBusy by remember { mutableStateOf(false) }
    var syncMessage by remember { mutableStateOf<String?>(null) }
    val syncScope = rememberCoroutineScope()
    LaunchedEffect(vehicle) {
        val current = vehicle
        if (current != null && !vehiclePrefilled) {
            vehicleConsumption = current.consumptionKmpl.toString()
            vehiclePrice = current.fuelPricePerLiter.toString()
            vehiclePrefilled = true
        }
    }

    Scaffold(topBar = { ScreenTopBar("Profil", onBack) }) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 16.dp),
        ) {
            // ---- Account ----
            item {
                SectionTitle("Akun")
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        // Round 7: initials avatar from the real account email.
                        val initials = email
                            ?.substringBefore('@')
                            ?.filter { it.isLetterOrDigit() }
                            ?.take(2)
                            ?.uppercase()
                            ?.ifBlank { "BJ" } ?: "BJ"
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    initials,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(email ?: "—", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Akun aktif",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        // Round 7: sign-out stays quiet and centered.
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            TextButton(onClick = onSignOut, modifier = Modifier.heightIn(min = 48.dp)) {
                                Text("Keluar", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            // ---- Home origin editor (FR-01, moved from Home) ----
            item {
                SectionTitle("Kota asal")
                val current = origin
                // Derived visibility only — never write state during composition.
                val effectiveShowSearch = showSearch || current == null
                if (current == null) {
                    Text("Kota asal belum diatur. Atur sekali agar jarak dari rumah bisa dihitung.")
                } else if (!effectiveShowSearch) {
                    InfoCard {
                        Text(
                            text = "${current.name}${current.admin1?.let { " — $it" }.orEmpty()}",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        OutlinedButton(
                            onClick = { showSearch = true },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        ) { Text("Ganti kota asal") }
                    }
                }
                if (effectiveShowSearch) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        label = { Text("Cari kota asal (mis. Bogor)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row {
                        OutlinedButton(
                            onClick = { viewModel.searchHome(query) },
                            enabled = !searching && query.isNotBlank(),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        ) { Text("Cari") }
                        if (origin != null) {
                            OutlinedButton(
                                onClick = { showSearch = false },
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) { Text("Batal") }
                        }
                        if (searching) {
                            CircularProgressIndicator(modifier = Modifier.padding(start = 12.dp))
                        }
                    }
                    results.forEach { place ->
                        Card(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                                .clickable { viewModel.pickHome(place) },
                        ) {
                            Text(
                                text = listOfNotNull(place.name, place.admin1, place.country)
                                    .joinToString(" — "),
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                }
                ErrorMessage(message)
                Spacer(modifier = Modifier.height(8.dp))
            }

            // ---- Vehicle profile editor (FR-07, moved from Home) ----
            item {
                SectionTitle("Profil kendaraan")
                val currentVehicle = vehicle
                if (currentVehicle == null) {
                    Text("Belum diatur. Isi konsumsi & harga bensin agar perkiraan bensin bisa dihitung per destinasi.")
                } else {
                    Text(
                        "Konsumsi ${currentVehicle.consumptionKmpl} km/L • bensin ${formatRupiah(currentVehicle.fuelPricePerLiter)}/L",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                OutlinedTextField(
                    value = vehicleConsumption,
                    onValueChange = { vehicleConsumption = it },
                    label = { Text("Konsumsi (km/L, mis. 12)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = vehiclePrice,
                    onValueChange = { vehiclePrice = it },
                    label = { Text("Harga bensin (Rp/L, mis. 10000)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedButton(
                    onClick = { viewModel.saveVehicle(vehicleConsumption, vehiclePrice) },
                    enabled = vehicleConsumption.toDoubleOrNull() != null && vehiclePrice.toLongOrNull() != null,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) { Text("Simpan profil kendaraan") }
                Spacer(modifier = Modifier.height(8.dp))
            }

            // ---- Sync (FA-3 live) + version ----
            item {
                SectionTitle("Sinkronisasi")
                Text(
                    if (syncEnabled) {
                        "Sinkronisasi aktif. Perubahan tersinkron antar perangkat; data lokal tetap utuh."
                    } else {
                        "Belum aktif. Setelah backend diatur (FA-3), perubahan akan tersinkron antar perangkat; data lokal tetap utuh."
                    },
                )
                OutlinedButton(
                    onClick = {
                        syncScope.launch {
                            syncBusy = true
                            val result = onSyncNow()
                            syncMessage = result.message
                            syncBusy = false
                        }
                    },
                    enabled = syncEnabled && !syncBusy,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) { Text(if (syncBusy) "Menyinkronkan..." else "Sinkronkan sekarang") }
                syncMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                Spacer(modifier = Modifier.height(8.dp))
                Text("Versi aplikasi ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodySmall)
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}
