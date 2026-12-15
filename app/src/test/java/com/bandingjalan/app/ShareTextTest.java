package com.bandingjalan.app;

import static org.junit.Assert.*;

import com.bandingjalan.app.data.db.BudgetItemEntity;
import com.bandingjalan.app.data.db.CandidateEntity;
import com.bandingjalan.app.data.db.DbConstants;
import com.bandingjalan.app.data.db.PlaceEntity;
import com.bandingjalan.app.data.db.WeatherSnapshotEntity;
import com.bandingjalan.app.ui.ShareText;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

public class ShareTextTest {

    @Test
    public void buildShareTextFormatsCompleteItinerary() {
        CandidateEntity cand = new CandidateEntity(
                1L, 1L, DbConstants.SOURCE_API, "Kota Bandung", "Jawa Barat",
                -6.92, 107.61, 150_000.0, 9_000.0, "kuliner", 3, "", 1000L, "u1", 1000L, 0
        );
        PlaceEntity place = new PlaceEntity(1L, "Braga", "kuliner", null, null, null, 50_000L, DbConstants.PLACE_SOURCE_MANUAL, 1000L);
        BudgetItemEntity budget = new BudgetItemEntity(1L, "Hotel", 600_000L, 1, 1000L);
        WeatherSnapshotEntity w1 = new WeatherSnapshotEntity(1L, "2026-12-20", 19.0, 28.0, 20, 1, 1766000000000L);
        WeatherSnapshotEntity w2 = new WeatherSnapshotEntity(1L, "2026-12-21", 18.0, 29.0, 30, 2, 1766000000000L);

        String text = ShareText.buildShareText(
                cand,
                "2026-12-20",
                "Sesuai",
                650_000L,
                Collections.singletonList(place),
                Collections.singletonList(budget),
                Arrays.asList(w1, w2)
        );
        assertTrue(text.contains("Itinerary BandingJalan — Kota Bandung"));
        assertTrue(text.contains("Rp650.000"));
        assertTrue(text.contains("• Braga — Rp50.000"));
        assertTrue(text.contains("• Hotel 1 × Rp600.000"));
        assertTrue(text.contains("2026-12-20–2026-12-21, 18–29°C"));
        assertTrue(text.endsWith("Dibuat dengan BandingJalan"));
    }

    @Test
    public void buildShareTextHandlesEmptySectionsGracefully() {
        CandidateEntity cand = new CandidateEntity(1L, DbConstants.SOURCE_MANUAL, "Dieng", null, null, null, "", 1000L);
        String text = ShareText.buildShareText(
                cand, "2026-12-20", "Sesuai", 0L,
                Collections.emptyList(), Collections.emptyList(), Collections.emptyList()
        );
        assertTrue(text.contains("Tempat: belum ada"));
        assertTrue(text.contains("Rincian biaya: belum ada"));
        assertTrue(text.contains("Cuaca: belum tersedia"));
    }
}
