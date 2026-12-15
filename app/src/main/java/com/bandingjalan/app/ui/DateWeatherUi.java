package com.bandingjalan.app.ui;

import androidx.annotation.ColorRes;
import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.bandingjalan.app.R;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Date formatting and weather icon helpers (API 24+ safe). */
public final class DateWeatherUi {

    private DateWeatherUi() {}

    private static final String[] MONTHS_ID = {
            "Jan", "Feb", "Mar", "Apr", "Mei", "Jun",
            "Jul", "Ags", "Sep", "Okt", "Nov", "Des"
    };

    /** "2026-12-15" -> "15 Des 2026". Falls back to input if malformed. */
    @NonNull
    public static String formatIndonesianDate(@Nullable String isoDate) {
        if (isoDate == null || isoDate.length() < 10) return isoDate != null ? isoDate : "—";
        try {
            String year = isoDate.substring(0, 4);
            int month = Integer.parseInt(isoDate.substring(5, 7));
            int day = Integer.parseInt(isoDate.substring(8, 10));
            if (month >= 1 && month <= 12) {
                return day + " " + MONTHS_ID[month - 1] + " " + year;
            }
        } catch (Exception ignored) {
        }
        return isoDate;
    }

    /** "2026-12-15" -> "15 Des". */
    @NonNull
    public static String shortWeatherDate(@Nullable String isoDate) {
        if (isoDate == null || isoDate.length() < 10) return isoDate != null ? isoDate : "—";
        try {
            int month = Integer.parseInt(isoDate.substring(5, 7));
            int day = Integer.parseInt(isoDate.substring(8, 10));
            if (month >= 1 && month <= 12) {
                return day + " " + MONTHS_ID[month - 1];
            }
        } catch (Exception ignored) {
        }
        return isoDate;
    }

    /** Epoch millis -> "15 Des 14.30". */
    @NonNull
    public static String formatFetchedAt(long epochMs) {
        SimpleDateFormat fmt = new SimpleDateFormat("dd MMM HH.mm", new Locale("in", "ID"));
        return fmt.format(new Date(epochMs));
    }

    @DrawableRes
    public static int weatherIconRes(@Nullable Integer code, boolean isDay) {
        if (code == null) return R.drawable.ic_weather_cloud;
        if (code == 0 || code == 1) {
            return isDay ? R.drawable.ic_weather_sun : R.drawable.ic_weather_night;
        }
        if (code == 2 || code == 3 || code == 45 || code == 48) {
            return R.drawable.ic_weather_cloud;
        }
        if (code >= 95) {
            return R.drawable.ic_weather_storm;
        }
        return R.drawable.ic_weather_rain;
    }

    @ColorRes
    public static int weatherTintRes(@Nullable Integer code, boolean isDay) {
        if (code == null) return R.color.e3_muted;
        if (code == 0 || code == 1) {
            return isDay ? R.color.e3_terracotta : R.color.e3_muted;
        }
        if (code >= 95) {
            return R.color.e3_error;
        }
        if (code >= 51) {
            return R.color.e3_olive;
        }
        return R.color.e3_muted;
    }
}
