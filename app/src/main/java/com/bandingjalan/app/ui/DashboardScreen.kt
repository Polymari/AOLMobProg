package com.bandingjalan.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bandingjalan.app.AppContainer
import com.bandingjalan.app.data.db.TripGroupEntity
import com.bandingjalan.app.domain.formatRupiah
import com.bandingjalan.app.domain.parseTags
import com.bandingjalan.app.domain.weatherCodeLabel
import com.bandingjalan.app.ui.theme.BrandMotion
import com.bandingjalan.app.ui.theme.E3CardSurface
import com.bandingjalan.app.ui.theme.E3Olive
import com.bandingjalan.app.ui.theme.E3Paper
import com.bandingjalan.app.ui.theme.E3PrimaryContainer
import com.bandingjalan.app.ui.theme.E3SecondaryContainer
import com.bandingjalan.app.ui.theme.E3SurfaceContainer
import com.bandingjalan.app.ui.theme.E3Terracotta
import com.bandingjalan.app.ui.theme.E3TerracottaAccent
import com.bandingjalan.app.ui.theme.E3TerracottaText

/**
 * Dashboard (FA-FR-01): editorial greeting, active trip hero, recent decision
 * journal stub, compact origin/vehicle setup row, full trip-group list,
 * Extended FAB ("Trip baru"), and persistent bottom navigation.
 */
@Composable
fun DashboardScreen(
    container: AppContainer,
    email: String?,
    syncEnabled: Boolean = false,
    onOpenGroup: (Long) -> Unit,
    onCreateGroup: () -> Unit,
    onSelectTab: (MainTab) -> Unit,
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
    val liveWeather by viewModel.liveWeather.collectAsState()

    Scaffold(
        containerColor = E3Paper,
        topBar = {
            ScreenTopBar(
                title = "BandingJalan",
                leading = { BjMotif(size = 34.dp, filled = true) },
                trailing = {
                    FitPill(
                        text = if (syncEnabled) "Tersinkron" else "Offline",
                        kind = if (syncEnabled) FitKind.PAS else FitKind.NONE,
                        iconOverride = if (syncEnabled) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                    )
                },
            )
        },
        bottomBar = {
            AppBottomBar(current = MainTab.Dashboard, onSelect = onSelectTab)
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onCreateGroup,
                containerColor = E3Terracotta,
                contentColor = E3CardSurface,
                shape = RoundedCornerShape(16.dp),
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text("Trip baru", style = MaterialTheme.typography.labelLarge) },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 16.dp, bottom = 96.dp),
        ) {
            // ---- Editorial Greeting Hero ----
            item {
                StaggerItem(0) {
                    val greetingName = email?.substringBefore('@')?.takeIf { it.isNotBlank() }
                    Text(
                        "JURNAL AKHIR PEKAN",
                        style = MaterialTheme.typography.labelSmall,
                        color = E3TerracottaAccent,
                        letterSpacing = 1.6.sp,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (greetingName != null) "Halo, $greetingName" else "Halo, Penjelajah",
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    JournalRule()
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (syncEnabled) {
                            "Rencanakan, bandingkan, dan simpan rute terbaik — tersinkron otomatis."
                        } else {
                            "Data tersimpan aman secara lokal dan tetap bisa dibuka offline."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // ---- Live Weather Card (Home Origin or Latest Trip Destination) ----
            val currentLive = liveWeather
            val liveCond = currentLive?.bundle?.current
            if (currentLive != null && liveCond != null) {
                item {
                    StaggerItem(1) {
                        Spacer(modifier = Modifier.height(10.dp))
                        JournalCard(contentPadding = PaddingValues(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(CircleShape)
                                        .background(E3PrimaryContainer),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    WeatherIcon(
                                        code = liveCond.weatherCode,
                                        isDay = liveCond.isDay,
                                        modifier = Modifier.size(26.dp),
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (currentLive.isHomeOrigin) {
                                            "CUACA LANGSUNG · ${currentLive.locationLabel.uppercase()}"
                                        } else {
                                            "CUACA TUJUAN · ${currentLive.locationLabel.uppercase()}"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = E3TerracottaAccent,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        weatherCodeLabel(liveCond.weatherCode),
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                    val metaParts = listOfNotNull(
                                        liveCond.feelsLikeC?.let { "Terasa ${it.toInt()}°" },
                                        liveCond.humidityPct?.let { "Lembap $it%" },
                                        liveCond.windKmh?.let { "Angin ${it.toInt()} km/j" },
                                    ).joinToString(" · ")
                                    if (metaParts.isNotBlank()) {
                                        Text(
                                            metaParts,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    "${liveCond.tempC.toInt()}°",
                                    style = MaterialTheme.typography.displaySmall,
                                    color = E3TerracottaText,
                                )
                            }
                        }
                    }
                }
            }

            // ---- Active Trip Hero ----
            val activeTrip = groups.firstOrNull()
            if (activeTrip != null) {
                item {
                    StaggerItem(1) {
                        SectionHeader(
                            title = "Trip aktif",
                            actionLabel = "Jelajahi",
                            onAction = { onSelectTab(MainTab.Explore) },
                        )
                        GroupCard(
                            group = activeTrip,
                            onClick = { onOpenGroup(activeTrip.id) },
                            highlighted = true,
                        )
                    }
                }
            }

            // ---- Recent Decision Stub ----
            if (history.isNotEmpty()) {
                item {
                    StaggerItem(2) {
                        SectionHeader(
                            title = "Keputusan terakhir",
                            actionLabel = "Lihat semua",
                            onAction = { onSelectTab(MainTab.History) },
                        )
                        history.take(2).forEach { entry ->
                            JournalCard(
                                onClick = { onOpenItinerary(entry.groupId) },
                                contentPadding = PaddingValues(16.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(3.5.dp)
                                            .height(54.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(E3Terracotta),
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            entry.candidateName,
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        ) {
                                            Icon(
                                                Icons.Rounded.CalendarMonth,
                                                contentDescription = null,
                                                tint = E3TerracottaAccent,
                                                modifier = Modifier.size(14.dp),
                                            )
                                            Text(
                                                "${formatIndonesianDate(entry.plannedDate)} · ${entry.groupName}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = if (entry.total > 0) {
                                                "Estimasi ${formatRupiah(entry.total)}"
                                            } else {
                                                "Belum ada rincian biaya"
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (entry.total > 0) E3TerracottaText else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    CircularStamp("SIAP", size = 64.dp)
                                }
                            }
                        }
                    }
                }
            }

            // ---- Compact 2-Column Setup Summary (Origin + Vehicle) ----
            item {
                StaggerItem(3) {
                    SectionTitle("Persiapan perjalanan")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        val currentOrigin = origin
                        SetupSummaryTile(
                            modifier = Modifier.weight(1f),
                            icon = Icons.Rounded.LocationOn,
                            iconTint = if (currentOrigin != null) E3Olive else E3Terracotta,
                            iconBg = if (currentOrigin != null) E3SecondaryContainer else E3PrimaryContainer,
                            title = "Kota asal",
                            value = currentOrigin?.name ?: "Belum diatur",
                            subtitle = currentOrigin?.admin1 ?: "Ketuk untuk atur",
                            onClick = { onSelectTab(MainTab.Profile) },
                        )
                        val currentVehicle = vehicle
                        SetupSummaryTile(
                            modifier = Modifier.weight(1f),
                            icon = Icons.Rounded.DirectionsCar,
                            iconTint = if (currentVehicle != null) E3Olive else E3Terracotta,
                            iconBg = if (currentVehicle != null) E3SecondaryContainer else E3PrimaryContainer,
                            title = "Kendaraan",
                            value = if (currentVehicle != null) {
                                "${currentVehicle.consumptionKmpl} km/L"
                            } else {
                                "Belum diatur"
                            },
                            subtitle = if (currentVehicle != null) {
                                "${formatRupiah(currentVehicle.fuelPricePerLiter)}/L"
                            } else {
                                "Ketuk untuk atur"
                            },
                            onClick = { onSelectTab(MainTab.Profile) },
                        )
                    }
                }
            }

            // ---- All Trip Groups ----
            item {
                SectionHeader(
                    title = "Semua trip (${groups.size})",
                )
            }
            if (groups.isEmpty()) {
                item {
                    JournalCard {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .background(E3PrimaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Rounded.Explore,
                                    contentDescription = null,
                                    tint = E3Terracotta,
                                    modifier = Modifier.size(26.dp),
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text("Belum ada trip-group", style = MaterialTheme.typography.titleMedium)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                "Tekan tombol \"Trip baru\" di bawah untuk mulai membandingkan destinasi.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            items(groups, key = { it.id }) { group ->
                GroupCard(group = group, onClick = { onOpenGroup(group.id) })
            }
        }
    }
}

@Composable
private fun SetupSummaryTile(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    title: String,
    value: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    JournalCard(
        modifier = modifier,
        onClick = onClick,
        contentPadding = PaddingValues(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(iconBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp),
                )
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            title,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            value,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Cards stagger in on first composition (§7.2); instant when reduced motion is on. */
@Composable
private fun StaggerItem(index: Int, content: @Composable () -> Unit) {
    val reducedMotion = rememberReducedMotion()
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }
    val delay = if (reducedMotion) 0 else index * 60
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(BrandMotion.NAV_DURATION_MS, delayMillis = delay)) +
            slideInVertically(tween(BrandMotion.NAV_DURATION_MS, delayMillis = delay)) { it / 4 },
    ) {
        Column { content() }
    }
}

@Composable
internal fun GroupCard(group: TripGroupEntity, onClick: () -> Unit, highlighted: Boolean = false) {
    JournalCard(
        highlighted = highlighted,
        onClick = onClick,
        contentPadding = PaddingValues(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                if (highlighted) {
                    Text(
                        "SEDANG DIRENCANAKAN",
                        style = MaterialTheme.typography.labelSmall,
                        color = E3TerracottaText,
                        letterSpacing = 1.2.sp,
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                }
                Text(
                    group.name,
                    style = if (highlighted) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricPill(
                        text = "${group.peopleCount} orang",
                        icon = Icons.Rounded.Group,
                        containerColor = if (highlighted) E3CardSurface else E3SurfaceContainer,
                    )
                    MetricPill(
                        text = formatRupiah(group.totalBudget),
                        icon = Icons.Rounded.AccountBalanceWallet,
                        containerColor = if (highlighted) E3CardSurface else E3SurfaceContainer,
                        contentColor = E3TerracottaText,
                    )
                }
                val tags = parseTags(group.activityTags)
                if (tags.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        tags.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(if (highlighted) E3CardSurface else E3SurfaceContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = "Buka trip",
                    tint = if (highlighted) E3Terracotta else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}
