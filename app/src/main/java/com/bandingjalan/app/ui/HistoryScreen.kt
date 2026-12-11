package com.bandingjalan.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bandingjalan.app.AppContainer
import com.bandingjalan.app.domain.formatRupiah

/**
 * History (FA-FR-05, FullApp spec §7): every decision in Room — planned date,
 * group name, winning candidate, total. Tap opens the itinerary (Room-only).
 */
@Composable
fun HistoryScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onOpenItinerary: (Long) -> Unit,
) {
    val viewModel: HistoryViewModel = viewModel(
        factory = SimpleViewModelFactory {
            HistoryViewModel(container.tripGroupRepository, container.candidateRepository)
        },
    )
    val history by viewModel.history.collectAsState()

    Scaffold(
        topBar = {
            ScreenTopBar(
                title = "Riwayat",
                onBack = onBack,
                eyebrow = "ARSIP PERJALANAN",
                trailing = {
                    if (history.isNotEmpty()) {
                        Text(
                            "${history.size} catatan",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 16.dp),
        ) {
            if (history.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(top = 48.dp, bottom = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        BjMotif()
                        Spacer(modifier = Modifier.height(16.dp))
                        Text("Belum ada keputusan", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            "Bandingkan destinasi di salah satu grup trip kamu lalu pilih tujuan terbaik untuk menyimpannya di sini.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            } else {
                items(history.size) { index ->
                    val entry = history[index]
                    Card(
                        colors = if (index == 0) {
                            CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                            )
                        } else {
                            CardDefaults.cardColors()
                        },
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                            .clickable { onOpenItinerary(entry.groupId) },
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(entry.candidateName, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "${entry.plannedDate} • ${entry.groupName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        "Total ${formatRupiah(entry.total)}",
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                                if (index == 0) {
                                    CircularStamp("SIAP", size = 72.dp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
