package com.bandingjalan.app.ui

import com.bandingjalan.app.data.db.BudgetItemEntity
import com.bandingjalan.app.data.db.CandidateEntity
import com.bandingjalan.app.data.db.PlaceEntity
import com.bandingjalan.app.data.db.WeatherSnapshotEntity
import com.bandingjalan.app.domain.formatDistance
import com.bandingjalan.app.domain.formatDuration
import com.bandingjalan.app.domain.formatRupiah

/**
 * Plain-text itinerary share summary (FullApp spec §7.1 template, FA-FR-07).
 * Pure function of Room values — no network, no image rendering in FA-2.
 */
fun buildShareText(
    candidate: CandidateEntity,
    plannedDate: String,
    statusText: String,
    total: Long,
    places: List<PlaceEntity>,
    budgetItems: List<BudgetItemEntity>,
    weather: List<WeatherSnapshotEntity>,
): String {
    val lines = mutableListOf<String>()
    lines += "Itinerary BandingJalan — ${candidate.name}"
    lines += "Tanggal: $plannedDate • ${candidate.admin1 ?: "—"}"
    lines += "Jarak dari rumah: ${formatDistance(candidate.distanceM)} • " +
        "${formatDuration(candidate.durationS)} (tanpa macet)"
    lines += "Total perkiraan: ${formatRupiah(total)} — $statusText"
    if (places.isEmpty()) {
        lines += "Tempat: belum ada"
    } else {
        lines += "Tempat:"
        places.forEach { place -> lines += "• ${place.name} — ${formatRupiah(place.estCost)}" }
    }
    if (budgetItems.isEmpty()) {
        lines += "Rincian biaya: belum ada"
    } else {
        lines += "Rincian biaya:"
        budgetItems.forEach { item ->
            lines += "• ${item.label} ${item.qty} × ${formatRupiah(item.estCost)}"
        }
    }
    val fetchedAt = weather.maxOfOrNull { it.fetchedAt }
    lines += if (fetchedAt == null) {
        "Cuaca: belum tersedia"
    } else {
        "Cuaca (${formatFetchedAt(fetchedAt)}): ${weatherSummary(weather)}"
    }
    lines += "Dibuat dengan BandingJalan"
    return lines.joinToString("\n")
}

/** "{first}–{last}, {minTemp}–{maxTemp}°C" over cached snapshots; honest "—" for missing temps. */
fun weatherSummary(weather: List<WeatherSnapshotEntity>): String {
    if (weather.isEmpty()) return "belum tersedia"
    val sorted = weather.sortedBy { it.date }
    val minTemp = sorted.mapNotNull { it.tempMin }.minOrNull()
    val maxTemp = sorted.mapNotNull { it.tempMax }.maxOrNull()
    val range = if (minTemp != null && maxTemp != null) {
        "${minTemp.toInt()}–${maxTemp.toInt()}°C"
    } else {
        "—"
    }
    return "${sorted.first().date}–${sorted.last().date}, $range"
}
