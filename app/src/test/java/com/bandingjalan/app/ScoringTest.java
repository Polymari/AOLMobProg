package com.bandingjalan.app;

import static org.junit.Assert.*;

import com.bandingjalan.app.domain.BudgetStatus;
import com.bandingjalan.app.domain.Scoring;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

public class ScoringTest {

    @Test
    public void parseAndSerializeTagsRoundTrip() {
        Set<String> parsed = Scoring.parseTags(" kuliner , alam , ");
        assertEquals(new HashSet<>(Arrays.asList("alam", "kuliner")), parsed);
        assertEquals("alam,kuliner", Scoring.tagsToCsv(parsed));
        assertTrue(Scoring.parseTags("").isEmpty());
        assertTrue(Scoring.parseTags(null).isEmpty());
    }

    @Test
    public void candidateTotalAndPerPersonSplit() {
        assertEquals(1_250_000L, Scoring.candidateTotal(1_000_000L, 250_000L));
        assertEquals(Long.valueOf(250_000L), Scoring.perPersonCost(1_000_000L, 4));
        assertNull(Scoring.perPersonCost(0L, 4));
        assertNull(Scoring.perPersonCost(1_000_000L, 0));
    }

    @Test
    public void budgetStatusBoundary() {
        BudgetStatus exact = Scoring.budgetStatus(1_000_000L, 1_000_000L);
        assertTrue(exact.isWithinBudget);
        assertEquals(0L, exact.diff);
        assertEquals(1.0f, exact.ratio, 0.001f);

        BudgetStatus under = Scoring.budgetStatus(600_000L, 1_000_000L);
        assertTrue(under.isWithinBudget);
        assertEquals(400_000L, under.diff);
        assertEquals(0.6f, under.ratio, 0.001f);

        BudgetStatus over = Scoring.budgetStatus(1_250_000L, 1_000_000L);
        assertFalse(over.isWithinBudget);
        assertEquals(250_000L, over.diff);
        assertEquals(1.0f, over.ratio, 0.001f);
    }

    @Test
    public void activityFitCombinesCandidateTagsAndPlaceCategories() {
        Set<String> group = new HashSet<>(Arrays.asList("alam", "kuliner", "belanja", "wahana"));
        Set<String> cand = new HashSet<>(Collections.singletonList("alam"));
        Integer fit = Scoring.activityFitPct(group, cand, Arrays.asList("kuliner", "belanja"));
        assertEquals(Integer.valueOf(75), fit);
        assertNull(Scoring.activityFitPct(Collections.emptySet(), cand, Collections.emptyList()));
    }

    @Test
    public void rupiahDistanceDurationAndHourFormatting() {
        assertEquals("Rp800.000", Scoring.formatRupiah(800_000L));
        assertEquals("-Rp1.250.000", Scoring.formatRupiah(-1_250_000L));
        assertEquals("Rp0", Scoring.formatRupiah(0L));

        assertEquals("—", Scoring.formatDistance(null));
        assertEquals("850 m", Scoring.formatDistance(850.0));
        assertTrue(Scoring.formatDistance(28_400.0).contains("28"));

        assertEquals("—", Scoring.formatDuration(null));
        assertEquals("25 mnt", Scoring.formatDuration(1500.0));
        assertEquals("2 j", Scoring.formatDuration(7200.0));
        assertEquals("1 j 5 mnt", Scoring.formatDuration(3900.0));

        assertEquals("14.00", Scoring.formatHourLabel("2026-12-13T14:00"));
    }

    @Test
    public void fuelEstimateRoundsToNearestThousand() {
        assertEquals(Long.valueOf(120_000L), Scoring.fuelEstimate(120_000.0, 12.0, 12_000L));
        assertNull(Scoring.fuelEstimate(null, 12.0, 12_000L));
        assertNull(Scoring.fuelEstimate(10_000.0, 0.0, 12_000L));
    }

    @Test
    public void osmClassificationAndDuplicateAwareness() {
        assertEquals("kuliner", Scoring.nominatimTag("amenity", "cafe"));
        assertEquals("alam", Scoring.nominatimTag("natural", "beach"));
        assertEquals("wahana", Scoring.nominatimTag("tourism", "theme_park"));
        assertEquals("Kafe", Scoring.osmTypeLabel("amenity", "cafe"));
        assertEquals("Pantai", Scoring.osmTypeLabel("natural", "beach"));

        assertTrue(Scoring.hasDuplicateName(Arrays.asList("Kota Bandung", "Lembang"), "  kota bandung "));
        assertFalse(Scoring.hasDuplicateName(Arrays.asList("Kota Bandung"), "Bogor"));

        assertTrue(Scoring.isIsoDate("2026-12-20"));
        assertFalse(Scoring.isIsoDate("2026-13-01"));
        assertFalse(Scoring.isIsoDate("20-12-2026"));
    }
}
