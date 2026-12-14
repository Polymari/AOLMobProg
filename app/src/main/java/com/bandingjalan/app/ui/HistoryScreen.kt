package com.bandingjalan.app.ui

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bandingjalan.app.AppContainer
import com.bandingjalan.app.domain.formatRupiah
import com.bandingjalan.app.ui.theme.E3Paper
import com.bandingjalan.app.ui.theme.E3SurfaceContainer
import com.bandingjalan.app.ui.theme.E3Terracotta
import com.bandingjalan.app.ui.theme.E3TerracottaAccent
import com.bandingjalan.app.ui.theme.E3TerracottaText

/**
 * History (FA-FR-05): every saved decision in Room — date, group name,
 * winning candidate, total. Tap opens the offline Itinerary.
 */
@Composable
fun HistoryScreen(
    container: AppContainer,
    onSelectTab: (MainTab) -> Unit,
    onOpenItinerary: (Long) -> Unit,
) {
    val viewModel: HistoryViewModel = viewModel(
        factory = SimpleViewModelFactory {
            HistoryViewModel(container.tripGroupRepository, container.candidateRepository)
        },
    )
    val history by viewModel.history.collectAsState()

    Scaffold(
        containerColor = E3Paper,
        topBar = {
            ScreenTopBar(
                title = "Riwayat",
                eyebrow = "ARSIP PERJALANAN",
                trailing = {
                    if (history.isNotEmpty()) {
                        MetricPill(
                            text = "${history.size} catatan",
                            containerColor = E3SurfaceContainer,
                        )
                    }
                },
            )
        },
        bottomBar = {
            AppBottomBar(current = MainTab.History, onSelect = onSelectTab)
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 14.dp, bottom = 28.dp),
        ) {
            if (history.isEmpty()) {
                item {
                    JournalCard(
                        modifier = Modifier.padding(top = 24.dp),
                        contentPadding = PaddingValues(28.dp),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            BjMotif(size = 80.dp, filled = true)
                            Spacer(modifier = Modifier.height(16.dp))
                            Text("Belum ada keputusan", style = MaterialTheme.typography.titleLarge)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                "Bandingkan destinasi di salah satu grup trip kamu lalu pilih tujuan terbaik untuk menyimpannya di arsip ini.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            } else {
                items(history.size, key = { idx -> "${history[idx].groupId}_${history[idx].plannedDate}_$idx" }) { index ->
                    val entry = history[index]
                    val isLatest = index == 0
                    JournalCard(
                        highlighted = isLatest,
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
                                    .height(58.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (isLatest) E3Terracotta else E3TerracottaAccent.copy(alpha = 0.5f)),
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
                                        color = E3TerracottaText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = if (entry.total > 0) {
                                        "Total estimasi ${formatRupiah(entry.total)}"
                                    } else {
                                        "Belum ada estimasi biaya"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            if (isLatest) {
                                CircularStamp("SIAP", size = 64.dp)
                            } else {
                                Icon(
                                    Icons.Rounded.ChevronRight,
                                    contentDescription = "Lihat itinerary",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
