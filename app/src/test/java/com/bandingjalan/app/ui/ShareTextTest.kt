package com.bandingjalan.app.ui

import com.bandingjalan.app.data.db.BudgetItemEntity
import com.bandingjalan.app.data.db.CandidateEntity
import com.bandingjalan.app.data.db.PlaceEntity
import com.bandingjalan.app.data.db.WeatherSnapshotEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** FA-FR-07 share template (§7.1): pure text from Room values. */
class ShareTextTest {

    private val candidate = CandidateEntity(
        id = 1,
        groupId = 1,
        source = "PRESET",
        name = "Kota Bandung",
        admin1 = "Jawa Barat",
        lat = -6.92222,
        lng = 107.60694,
        distanceM = 123600.0,
        durationS = 5580.0,
        createdAt = 0L,
    )

    @Test
    fun `buildShareText follows the section 7_1 template`() {
        val text = buildShareText(
            candidate = candidate,
            plannedDate = "2026-12-13",
            statusText = "Sesuai (sisa Rp672.000)",
            total = 128000L,
            places = listOf(
                PlaceEntity(candidateId = 1, name = "Farmhouse Lembang", category = "alam", estCost = 25000L),
            ),
            budgetItems = listOf(
                BudgetItemEntity(candidateId = 1, label = "Bensin (perkiraan)", estCost = 103000L, qty = 1),
            ),
            weather = listOf(
                WeatherSnapshotEntity(candidateId = 1, date = "2026-12-12", tempMin = 21.0, tempMax = 28.0, fetchedAt = 1000L),
                WeatherSnapshotEntity(candidateId = 1, date = "2026-12-13", tempMin = 20.0, tempMax = 29.0, fetchedAt = 1000L),
            ),
        )

        assertTrue(text.startsWith("Itinerary BandingJalan — Kota Bandung"))
        assertTrue(text.contains("Tanggal: 2026-12-13 • Jawa Barat"))
        assertTrue(text.contains("Jarak dari rumah: 123,6 km • 1 j 33 mnt (tanpa macet)"))
        assertTrue(text.contains("Total perkiraan: Rp128.000 — Sesuai (sisa Rp672.000)"))
        assertTrue(text.contains("• Farmhouse Lembang — Rp25.000"))
        assertTrue(text.contains("• Bensin (perkiraan) 1 × Rp103.000"))
        assertTrue(text.contains("2026-12-12–2026-12-13, 20–29°C"))
        assertTrue(text.endsWith("Dibuat dengan BandingJalan"))
    }

    @Test
    fun `empty places, budget and weather stay honest`() {
        val text = buildShareText(
            candidate = candidate.copy(distanceM = null, durationS = null, admin1 = null),
            plannedDate = "2026-12-13",
            statusText = "—",
            total = 0L,
            places = emptyList(),
            budgetItems = emptyList(),
            weather = emptyList(),
        )

        assertTrue(text.contains("Tempat: belum ada"))
        assertTrue(text.contains("Rincian biaya: belum ada"))
        assertTrue(text.contains("Cuaca: belum tersedia"))
        assertEquals("belum tersedia", weatherSummary(emptyList()))
    }
}
