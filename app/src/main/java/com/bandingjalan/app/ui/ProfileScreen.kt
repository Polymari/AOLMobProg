package com.bandingjalan.app.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bandingjalan.app.AppContainer
import com.bandingjalan.app.BuildConfig
import com.bandingjalan.app.data.sync.SyncRunResult
import com.bandingjalan.app.domain.formatRupiah
import com.bandingjalan.app.ui.theme.E3CardSurface
import com.bandingjalan.app.ui.theme.E3Error
import com.bandingjalan.app.ui.theme.E3Line
import com.bandingjalan.app.ui.theme.E3Olive
import com.bandingjalan.app.ui.theme.E3OliveText
import com.bandingjalan.app.ui.theme.E3Paper
import com.bandingjalan.app.ui.theme.E3PrimaryContainer
import com.bandingjalan.app.ui.theme.E3SecondaryContainer
import com.bandingjalan.app.ui.theme.E3SurfaceContainer
import com.bandingjalan.app.ui.theme.E3Terracotta
import com.bandingjalan.app.ui.theme.E3TerracottaText
import kotlinx.coroutines.launch

/**
 * Profile & Settings (FA-FR-06): account card + sign-out, Kota asal editor
 * (universal search + 1-tap GPS + map picker), vehicle profile, live sync.
 */
@Composable
fun ProfileScreen(
    container: AppContainer,
    email: String?,
    syncEnabled: Boolean = false,
    onSyncNow: suspend () -> SyncRunResult = { SyncRunResult(false, message = "Sinkronisasi belum aktif.") },
    onSignOut: () -> Unit,
    onSelectTab: (MainTab) -> Unit,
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
    val context = LocalContext.current

    var query by remember { mutableStateOf("") }
    var showSearch by remember { mutableStateOf(false) }
    var mapPickerOpen by remember { mutableStateOf(false) }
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

    fun readAndSaveCurrentLocation() {
        val loc = bestLastKnownLocation(context)
        if (loc != null) {
            viewModel.pickHomeFromGps(loc.latitude, loc.longitude)
            showSearch = false
        } else {
            viewModel.setInfoMessage("Sinyal GPS belum tersedia di perangkat ini — coba Pilih di peta atau ketik kota.")
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            readAndSaveCurrentLocation()
        } else {
            viewModel.setInfoMessage("Izin lokasi ditolak — kamu tetap bisa mengetik kota atau memilih di peta.")
        }
    }

    fun triggerGpsLookup() {
        val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (hasFine || hasCoarse) {
            readAndSaveCurrentLocation()
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                    Manifest.permission.ACCESS_FINE_LOCATION,
                ),
            )
        }
    }

    Scaffold(
        containerColor = E3Paper,
        topBar = {
            ScreenTopBar(title = "Profil", eyebrow = "PENGATURAN")
        },
        bottomBar = {
            AppBottomBar(current = MainTab.Profile, onSelect = onSelectTab)
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 14.dp, bottom = 32.dp),
        ) {
            // ---- Account Card ----
            item {
                val initials = email
                    ?.substringBefore('@')
                    ?.filter { it.isLetterOrDigit() }
                    ?.take(2)
                    ?.uppercase()
                    ?.ifBlank { "BJ" } ?: "BJ"
                JournalCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(E3PrimaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                initials,
                                style = MaterialTheme.typography.titleLarge,
                                color = E3Terracotta,
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                email ?: "—",
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            FitPill(
                                text = "Akun aktif",
                                kind = FitKind.PAS,
                                iconOverride = Icons.Rounded.CheckCircle,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = E3Line)
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onSignOut,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, E3Error.copy(alpha = 0.35f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = E3Error),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Keluar dari akun", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            // ---- Home Origin Card (Search + 1-Tap GPS + Map Picker) ----
            item {
                SectionTitle("Kota asal")
                JournalCard {
                    CardHeaderRow(
                        icon = Icons.Rounded.LocationOn,
                        iconTint = if (origin != null) E3Olive else E3Terracotta,
                        iconBg = if (origin != null) E3SecondaryContainer else E3PrimaryContainer,
                        title = "Titik keberangkatan",
                        subtitle = "Dipakai menghitung jarak, rute peta & cuaca langsung.",
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    val current = origin
                    val effectiveShowSearch = showSearch || current == null
                    if (current != null && !effectiveShowSearch) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(E3SecondaryContainer)
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(current.name, style = MaterialTheme.typography.titleSmall)
                                current.admin1?.let {
                                    Text(
                                        it,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            TextButton(onClick = { showSearch = true }) {
                                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Ganti")
                            }
                        }
                    }
                    if (effectiveShowSearch) {
                        // 1-Tap GPS + Map Picker shortcuts
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FilledTonalButton(
                                onClick = { triggerGpsLookup() },
                                enabled = !searching,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = E3SecondaryContainer,
                                    contentColor = E3OliveText,
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                            ) {
                                Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Lokasi saya", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                            }
                            FilledTonalButton(
                                onClick = { mapPickerOpen = true },
                                enabled = !searching,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = E3PrimaryContainer,
                                    contentColor = E3TerracottaText,
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                            ) {
                                Icon(Icons.Rounded.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Pilih di peta", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedTextField(
                                value = query,
                                onValueChange = { query = it },
                                placeholder = {
                                    Text("Cari kota/tempat (mis. Bogor)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                },
                                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = E3Paper,
                                    unfocusedContainerColor = E3Paper,
                                    unfocusedBorderColor = E3Line,
                                    focusedBorderColor = E3Terracotta,
                                ),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(
                                    onSearch = { if (!searching && query.isNotBlank()) viewModel.searchHome(query) },
                                ),
                                modifier = Modifier.weight(1f),
                            )
                            Button(
                                onClick = { viewModel.searchHome(query) },
                                enabled = !searching && query.isNotBlank(),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = E3Terracotta,
                                    contentColor = E3CardSurface,
                                ),
                                modifier = Modifier.height(56.dp),
                            ) {
                                if (searching) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = E3CardSurface,
                                    )
                                } else {
                                    Text("Cari")
                                }
                            }
                        }
                        if (origin != null) {
                            TextButton(
                                onClick = { showSearch = false },
                                modifier = Modifier.align(Alignment.End),
                            ) { Text("Batal") }
                        }
                        if (results.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            results.forEach { place ->
                                JournalCard(
                                    onClick = {
                                        viewModel.pickHome(place)
                                        showSearch = false
                                    },
                                    contentPadding = PaddingValues(12.dp),
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(place.name, style = MaterialTheme.typography.titleSmall)
                                            val sub = place.subtitle()
                                            if (sub.isNotBlank()) {
                                                Text(
                                                    sub,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                        MetricPill(
                                            text = place.typeLabel,
                                            containerColor = E3SurfaceContainer,
                                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    ErrorMessage(message)
                }
            }

            // ---- Vehicle Profile Card ----
            item {
                SectionTitle("Profil kendaraan")
                JournalCard {
                    val currentVehicle = vehicle
                    CardHeaderRow(
                        icon = Icons.Rounded.DirectionsCar,
                        iconTint = if (currentVehicle != null) E3Olive else E3Terracotta,
                        iconBg = if (currentVehicle != null) E3SecondaryContainer else E3PrimaryContainer,
                        title = "Konsumsi & bahan bakar",
                        subtitle = if (currentVehicle != null) {
                            "Aktif: ${currentVehicle.consumptionKmpl} km/L · ${formatRupiah(currentVehicle.fuelPricePerLiter)}/L"
                        } else {
                            "Isi untuk menghitung estimasi bensin per destinasi."
                        },
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedTextField(
                            value = vehicleConsumption,
                            onValueChange = { vehicleConsumption = it },
                            label = { Text("km/L") },
                            placeholder = { Text("12") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = E3Paper,
                                unfocusedContainerColor = E3Paper,
                                unfocusedBorderColor = E3Line,
                                focusedBorderColor = E3Terracotta,
                            ),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = vehiclePrice,
                            onValueChange = { vehiclePrice = it },
                            label = { Text("Bensin (Rp/L)") },
                            placeholder = { Text("10000") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = E3Paper,
                                unfocusedContainerColor = E3Paper,
                                unfocusedBorderColor = E3Line,
                                focusedBorderColor = E3Terracotta,
                            ),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    PrimaryButton(
                        text = "Simpan profil kendaraan",
                        enabled = vehicleConsumption.toDoubleOrNull() != null && vehiclePrice.toLongOrNull() != null,
                    ) {
                        viewModel.saveVehicle(vehicleConsumption, vehiclePrice)
                    }
                }
            }

            // ---- Cloud Sync Card ----
            item {
                SectionTitle("Sinkronisasi cloud")
                JournalCard {
                    CardHeaderRow(
                        icon = if (syncEnabled) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                        iconTint = if (syncEnabled) E3Olive else MaterialTheme.colorScheme.onSurfaceVariant,
                        iconBg = if (syncEnabled) E3SecondaryContainer else E3Paper,
                        title = if (syncEnabled) "Sinkronisasi aktif" else "Mode lokal",
                        subtitle = if (syncEnabled) {
                            "Perubahan tersinkron antar perangkat; data lokal tetap utuh."
                        } else {
                            "Data tersimpan aman di perangkat ini."
                        },
                    )
                    Spacer(modifier = Modifier.height(12.dp))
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
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, E3Line),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = E3TerracottaText),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        if (syncBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (syncBusy) "Menyinkronkan..." else "Sinkronkan sekarang")
                    }
                    syncMessage?.let {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    "BandingJalan · Versi ${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    if (mapPickerOpen) {
        val start = origin?.let { it.lat to it.lng } ?: (-6.2088 to 106.8456)
        MapPickerDialog(
            title = "Pilih kota asal di peta",
            initialCenter = start,
            reverseGeocode = { lat, lng -> viewModel.reverseGeocode(lat, lng) },
            onDismiss = { mapPickerOpen = false },
            onConfirm = { picked ->
                mapPickerOpen = false
                viewModel.pickHome(picked)
                showSearch = false
            },
        )
    }
}

@SuppressLint("MissingPermission")
private fun bestLastKnownLocation(context: Context): Location? {
    val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
    val providers = listOf(
        LocationManager.GPS_PROVIDER,
        LocationManager.NETWORK_PROVIDER,
        LocationManager.PASSIVE_PROVIDER,
    )
    return providers.mapNotNull { provider ->
        runCatching { lm.getLastKnownLocation(provider) }.getOrNull()
    }.maxByOrNull { it.time }
}

@Composable
private fun CardHeaderRow(
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    title: String,
    subtitle: String,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(iconBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
