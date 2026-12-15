package com.bandingjalan.app.ui;

import androidx.annotation.NonNull;

import com.bandingjalan.app.data.db.BudgetItemEntity;
import com.bandingjalan.app.data.db.CandidateEntity;
import com.bandingjalan.app.data.db.PlaceEntity;
import com.bandingjalan.app.data.db.WeatherSnapshotEntity;
import com.bandingjalan.app.domain.Scoring;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Plain-text itinerary share summary (pure function of Room values). */
public final class ShareText {

    private ShareText() {}

    @NonNull
    public static String buildShareText(
            @NonNull CandidateEntity candidate,
            @NonNull String plannedDate,
            @NonNull String statusText,
            long total,
            @NonNull List<PlaceEntity> places,
            @NonNull List<BudgetItemEntity> budgetItems,
            @NonNull List<WeatherSnapshotEntity> weather
    ) {
        List<String> lines = new ArrayList<>();
        lines.add("Itinerary BandingJalan — " + candidate.name);
        lines.add("Tanggal: " + plannedDate + " • " + (candidate.admin1 != null ? candidate.admin1 : "—"));
        lines.add("Jarak dari rumah: " + Scoring.formatDistance(candidate.distanceM) + " • "
                + Scoring.formatDuration(candidate.durationS) + " (tanpa macet)");
        lines.add("Total perkiraan: " + Scoring.formatRupiah(total) + " — " + statusText);

        if (places.isEmpty()) {
            lines.add("Tempat: belum ada");
        } else {
            lines.add("Tempat:");
            for (PlaceEntity place : places) {
                lines.add("• " + place.name + " — " + Scoring.formatRupiah(place.estCost));
            }
        }

        if (budgetItems.isEmpty()) {
            lines.add("Rincian biaya: belum ada");
        } else {
            lines.add("Rincian biaya:");
            for (BudgetItemEntity item : budgetItems) {
                lines.add("• " + item.label + " " + item.qty + " × " + Scoring.formatRupiah(item.estCost));
            }
        }

        Long maxFetchedAt = null;
        for (WeatherSnapshotEntity w : weather) {
            if (maxFetchedAt == null || w.fetchedAt > maxFetchedAt) {
                maxFetchedAt = w.fetchedAt;
            }
        }
        if (maxFetchedAt == null) {
            lines.add("Cuaca: belum tersedia");
        } else {
            lines.add("Cuaca (" + DateWeatherUi.formatFetchedAt(maxFetchedAt) + "): " + weatherSummary(weather));
        }

        lines.add("Dibuat dengan BandingJalan");

        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < lines.size(); i++) {
            if (i > 0) sb.append('\n');
            sb.append(lines.get(i));
        }
        return sb.toString();
    }

    /** "{first}–{last}, {minTemp}–{maxTemp}°C" over cached snapshots; honest "—" for missing temps. */
    @NonNull
    public static String weatherSummary(@NonNull List<WeatherSnapshotEntity> weather) {
        if (weather.isEmpty()) return "belum tersedia";
        List<WeatherSnapshotEntity> sorted = new ArrayList<>(weather);
        sorted.sort(Comparator.comparing(w -> w.date));

        Double minTemp = null;
        Double maxTemp = null;
        for (WeatherSnapshotEntity w : sorted) {
            if (w.tempMin != null && (minTemp == null || w.tempMin < minTemp)) minTemp = w.tempMin;
            if (w.tempMax != null && (maxTemp == null || w.tempMax > maxTemp)) maxTemp = w.tempMax;
        }
        String range = (minTemp != null && maxTemp != null)
                ? ((int) minTemp.doubleValue()) + "–" + ((int) maxTemp.doubleValue()) + "°C"
                : "—";
        return sorted.get(0).date + "–" + sorted.get(sorted.size() - 1).date + ", " + range;
    }
}
