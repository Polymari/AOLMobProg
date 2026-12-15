package com.bandingjalan.app.data.repository;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Collections;
import java.util.List;

/** Live current + 24h hourly weather bundle (backed offline by WeatherSnapshotEntity). */
public final class LiveWeatherBundle {
    @Nullable public final LiveCurrentWeather current;
    @NonNull public final List<HourlyWeatherPoint> hourlyNext24h;
    public final long fetchedAt;

    public LiveWeatherBundle(
            @Nullable LiveCurrentWeather current,
            @NonNull List<HourlyWeatherPoint> hourlyNext24h,
            long fetchedAt
    ) {
        this.current = current;
        this.hourlyNext24h = Collections.unmodifiableList(hourlyNext24h);
        this.fetchedAt = fetchedAt;
    }

    public static final class LiveCurrentWeather {
        public final double tempC;
        @Nullable public final Double feelsLikeC;
        @Nullable public final Integer humidityPct;
        @Nullable public final Double windKmh;
        @Nullable public final Double precipMm;
        @Nullable public final Integer weatherCode;
        public final boolean isDay;

        public LiveCurrentWeather(
                double tempC,
                @Nullable Double feelsLikeC,
                @Nullable Integer humidityPct,
                @Nullable Double windKmh,
                @Nullable Double precipMm,
                @Nullable Integer weatherCode,
                boolean isDay
        ) {
            this.tempC = tempC;
            this.feelsLikeC = feelsLikeC;
            this.humidityPct = humidityPct;
            this.windKmh = windKmh;
            this.precipMm = precipMm;
            this.weatherCode = weatherCode;
            this.isDay = isDay;
        }
    }

    public static final class HourlyWeatherPoint {
        @NonNull public final String isoTime;
        @Nullable public final Double tempC;
        @Nullable public final Integer precipProb;
        @Nullable public final Integer weatherCode;

        public HourlyWeatherPoint(
                @NonNull String isoTime,
                @Nullable Double tempC,
                @Nullable Integer precipProb,
                @Nullable Integer weatherCode
        ) {
            this.isoTime = isoTime;
            this.tempC = tempC;
            this.precipProb = precipProb;
            this.weatherCode = weatherCode;
        }
    }
}
