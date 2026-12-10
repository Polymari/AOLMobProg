package com.bandingjalan.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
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

    Scaffold(topBar = { ScreenTopBar("Riwayat", onBack) }) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 16.dp),
        ) {
            if (history.isEmpty()) {
                item {
                    Text(
                        "Belum ada keputusan. Keputusan muncul di sini setelah kamu memilih pemenang di Bandingkan.",
                        modifier = Modifier.padding(top = 32.dp, bottom = 12.dp),
                    )
                }
            } else {
                items(history, key = { it.groupId }) { entry ->
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                            .clickable { onOpenItinerary(entry.groupId) },
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(entry.candidateName, style = MaterialTheme.typography.titleMedium)
                            Text("${entry.plannedDate} • ${entry.groupName}")
                            Text(
                                "Total ${formatRupiah(entry.total)}",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            }
        }
    }
}
