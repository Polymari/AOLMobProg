package com.bandingjalan.app.data.api.dto;

import androidx.annotation.Nullable;

import java.util.List;

/** Open-Meteo Forecast DTOs: current + hourly + daily. */
public final class ForecastDtos {

    private ForecastDtos() {}

    public static class ForecastResponse {
        @Nullable public DailyForecast daily;
        @Nullable public CurrentWeather current;
        @Nullable public HourlyForecast hourly;
    }

    public static class CurrentWeather {
        @Nullable public String time;
        @Nullable public Double temperature_2m;
        @Nullable public Double apparent_temperature;
        @Nullable public Integer relative_humidity_2m;
        @Nullable public Double precipitation;
        @Nullable public Integer weather_code;
        @Nullable public Double wind_speed_10m;
        @Nullable public Integer is_day;
    }

    public static class HourlyForecast {
        @Nullable public List<String> time;
        @Nullable public List<Double> temperature_2m;
        @Nullable public List<Integer> precipitation_probability;
        @Nullable public List<Integer> weather_code;
    }

    public static class DailyForecast {
        @Nullable public List<String> time;
        @Nullable public List<Double> temperature_2m_max;
        @Nullable public List<Double> temperature_2m_min;
        @Nullable public List<Integer> precipitation_probability_max;
        @Nullable public List<Integer> weather_code;
        @Nullable public List<Double> uv_index_max;
    }
}
