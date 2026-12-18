package com.bandingjalan.app.ui;

import android.content.Context;
import android.view.View;
import android.view.inputmethod.InputMethodManager;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.bandingjalan.app.data.db.WeatherSnapshotEntity;
import com.bandingjalan.app.domain.Scoring;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Shared UI helpers for keyboard dismissal and human-friendly display copy. */
public final class UiUtils {

    private UiUtils() {}

    public static void hideKeyboard(@Nullable View view) {
        if (view == null) return;
        view.clearFocus();
        InputMethodManager imm = (InputMethodManager) view.getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) {
            imm.hideSoftInputFromWindow(view.getWindowToken(), 0);
        }
    }

    /** Human-friendly Indonesian weather range for UI cards: "18–24 Des · 21–30°C". */
    @NonNull
    public static String formatWeatherRangeId(@Nullable List<WeatherSnapshotEntity> weather) {
        if (weather == null || weather.isEmpty()) return "Belum ada prakiraan";
        List<WeatherSnapshotEntity> sorted = new ArrayList<>(weather);
        sorted.sort(Comparator.comparing(w -> w.date));
        int startIdx = Math.max(0, sorted.size() - 7);
        List<WeatherSnapshotEntity> recent = sorted.subList(startIdx, sorted.size());

        Double minT = null;
        Double maxT = null;
        for (WeatherSnapshotEntity w : recent) {
            if (w.tempMin != null && (minT == null || w.tempMin < minT)) minT = w.tempMin;
            if (w.tempMax != null && (maxT == null || w.tempMax > maxT)) maxT = w.tempMax;
        }
        String first = DateWeatherUi.shortWeatherDate(recent.get(0).date);
        String last = DateWeatherUi.shortWeatherDate(recent.get(recent.size() - 1).date);
        String dateRange = first.equals(last) ? first : (first + "–" + last);
        if (minT != null && maxT != null) {
            return dateRange + " · " + ((int) Math.round(minT)) + "–" + ((int) Math.round(maxT)) + "°C";
        }
        return dateRange;
    }

    /** Honest cost display: never shows misleading Rp0 when no items exist. */
    @NonNull
    public static String formatCostOrEmpty(long total) {
        return total > 0L ? Scoring.formatRupiah(total) : "Belum ada biaya";
    }
}
