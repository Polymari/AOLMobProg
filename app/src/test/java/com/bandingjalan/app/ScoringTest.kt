package com.bandingjalan.app

import com.bandingjalan.app.domain.activityFitPct
import com.bandingjalan.app.domain.budgetStatus
import com.bandingjalan.app.domain.candidateTotal
import com.bandingjalan.app.domain.crowdLabel
import com.bandingjalan.app.domain.formatDistance
import com.bandingjalan.app.domain.formatDuration
import com.bandingjalan.app.domain.formatRupiah
import com.bandingjalan.app.domain.fuelEstimate
import com.bandingjalan.app.domain.hasDuplicateName
import com.bandingjalan.app.domain.isIsoDate
import com.bandingjalan.app.domain.nominatimTag
import com.bandingjalan.app.domain.parseTags
import com.bandingjalan.app.domain.tagsToCsv
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScoringTest {

    @Test
    fun candidateTotal_sumsBudgetAndPlaces() {
        assertEquals(350_000L, candidateTotal(200_000L, 150_000L))
        assertEquals(0L, candidateTotal(0L, 0L))
    }

    @Test
    fun budgetStatus_equalBudget_isWithinWithZeroRemaining() {
        val status = budgetStatus(total = 800_000L, budget = 800_000L)
        assertTrue(status.isWithinBudget)
        assertEquals(0L, status.diff)
        assertEquals(1f, status.ratio, 0.001f)
    }

    @Test
    fun budgetStatus_overByOneRupiah_isOver() {
        val status = budgetStatus(total = 800_001L, budget = 800_000L)
        assertFalse(status.isWithinBudget)
        assertEquals(1L, status.diff)
        assertEquals(1f, status.ratio, 0.001f) // capped for the bar
    }

    @Test
    fun budgetStatus_underBudget_reportsRemaining() {
        val status = budgetStatus(total = 600_000L, budget = 800_000L)
        assertTrue(status.isWithinBudget)
        assertEquals(200_000L, status.diff)
        assertEquals(0.75f, status.ratio, 0.001f)
    }

    @Test
    fun activityFit_fullMatchIs100() {
        val fit = activityFitPct(
            groupTags = setOf("alam", "kuliner"),
            candidateTags = setOf("alam"),
            placeCategories = listOf("kuliner"),
        )
        assertEquals(100, fit)
    }

    @Test
    fun activityFit_partialAndEmptyGroup() {
        assertEquals(
            50,
            activityFitPct(setOf("alam", "kuliner"), setOf("alam"), emptyList()),
        )
        assertNull(activityFitPct(emptySet(), setOf("alam"), listOf("kuliner")))
    }

    @Test
    fun tagsCsv_roundTrips() {
        val csv = tagsToCsv(setOf("kuliner", "alam"))
        assertEquals(setOf("alam", "kuliner"), parseTags(csv))
        assertEquals(emptySet<String>(), parseTags(""))
        assertEquals(emptySet<String>(), parseTags(null))
    }

    @Test
    fun formatRupiah_groupsThousands() {
        assertEquals("Rp0", formatRupiah(0L))
        assertEquals("Rp800.000", formatRupiah(800_000L))
        assertEquals("Rp1.500.000", formatRupiah(1_500_000L))
        assertEquals("Rp999", formatRupiah(999L))
    }

    @Test
    fun formatDistanceAndDuration_nullIsDashNeverZero() {
        assertEquals("—", formatDistance(null))
        assertEquals("—", formatDuration(null))
        assertTrue(formatDistance(28_351.0).endsWith("km"))
        assertEquals("850 m", formatDistance(850.0))
        assertEquals("25 mnt", formatDuration(1_500.0))
        assertEquals("1 j 5 mnt", formatDuration(3_900.0))
    }

    @Test
    fun crowdLabel_unsetIsBelumDinilai() {
        assertEquals("belum dinilai", crowdLabel(null))
        assertEquals("Rendah", crowdLabel(1))
        assertEquals("Sangat ramai", crowdLabel(5))
    }

    @Test
    fun isIsoDate_acceptsOnlyIsoShape() {
        assertTrue(isIsoDate("2026-12-13"))
        assertFalse(isIsoDate("13-12-2026"))
        assertFalse(isIsoDate("2026-13-01"))
        assertFalse(isIsoDate(""))
    }

    // ---- Phase 2: FR-07 fuel, FR-08b mapping, FR-16 duplicate ----

    @Test
    fun fuelEstimate_distanceOverConsumptionTimesPrice() {
        // Bogor->Bandung on device: 123.6 km @ 12 km/L, Rp10.000/L -> 10.3 L -> Rp103.000
        assertEquals(103_000L, fuelEstimate(123_600.0, 12.0, 10_000L))
    }

    @Test
    fun fuelEstimate_roundsToNearestThousandHalfUp() {
        // 100.4 km @ 10 km/L x Rp9.999 = Rp100.389,96 -> Rp100.000
        assertEquals(100_000L, fuelEstimate(100_400.0, 10.0, 9_999L))
        // exactly half: 100.5 km @ 10 km/L x Rp10.000 = Rp100.500 -> Rp101.000
        assertEquals(101_000L, fuelEstimate(100_500.0, 10.0, 10_000L))
    }

    @Test
    fun fuelEstimate_missingPrerequisitesAreNullNeverZero() {
        assertNull(fuelEstimate(null, 12.0, 10_000L))
        assertNull(fuelEstimate(0.0, 12.0, 10_000L))
        assertNull(fuelEstimate(50_000.0, 0.0, 10_000L))
        assertNull(fuelEstimate(50_000.0, 12.0, -1L))
    }

    @Test
    fun nominatimTag_mapsKnownTypesToTagSet() {
        assertEquals("museum/budaya", nominatimTag("tourism", "museum"))
        assertEquals("wahana", nominatimTag("tourism", "theme_park"))
        assertEquals("wahana", nominatimTag("tourism", "zoo"))
        assertEquals("alam", nominatimTag("leisure", "park"))
        assertEquals("alam", nominatimTag("natural", "waterfall"))
        assertEquals("alam", nominatimTag("natural", "peak"))
        assertEquals("belanja", nominatimTag("shop", "mall"))
        assertEquals("kuliner", nominatimTag("amenity", "restaurant"))
        assertEquals("", nominatimTag("building", "train_station"))
        assertEquals("", nominatimTag(null, null))
    }

    @Test
    fun hasDuplicateName_trimmedCaseInsensitive() {
        val existing = listOf("Kota Bandung", "Bogor")
        assertTrue(hasDuplicateName(existing, " kota bandung "))
        assertTrue(hasDuplicateName(existing, "BOGOR"))
        assertFalse(hasDuplicateName(existing, "Cibodas"))
        assertFalse(hasDuplicateName(existing, ""))
        assertFalse(hasDuplicateName(existing, "   "))
    }
}
