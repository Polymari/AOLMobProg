package com.bandingjalan.app.domain;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/** Pure domain scoring, formatting, and classification helpers. */
public final class Scoring {

    private Scoring() {}

    /** Fixed activity tag set. Place categories reuse the same set for fit %. */
    public static final List<String> ACTIVITY_TAGS = Collections.unmodifiableList(Arrays.asList(
            "alam",
            "kuliner",
            "belanja",
            "family-friendly",
            "museum/budaya",
            "wahana"
    ));

    private static final Pattern ISO_DATE_PATTERN = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}$");

    private static final Set<String> MUSEUM_TYPES = setOf(
            "museum", "gallery", "arts_centre", "monument", "memorial", "temple", "heritage", "castle", "ruins"
    );
    private static final Set<String> WAHANA_TYPES = setOf(
            "theme_park", "zoo", "aquarium", "water_park", "amusement_arcade"
    );
    private static final Set<String> ALAM_TYPES = setOf(
            "park", "forest", "nature_reserve", "peak", "volcano", "waterfall", "spring",
            "beach", "garden", "viewpoint", "picnic_site", "lake", "cliff", "island", "bay",
            "hot_spring", "camp_site"
    );
    private static final Set<String> BELANJA_TYPES = setOf(
            "mall", "marketplace", "department_store", "market", "supermarket", "gift"
    );
    private static final Set<String> KULINER_TYPES = setOf(
            "restaurant", "cafe", "fast_food", "food_court", "bakery", "ice_cream", "bar", "pub"
    );

    private static Set<String> setOf(String... items) {
        return Collections.unmodifiableSet(new HashSet<>(Arrays.asList(items)));
    }

    /** "alam,kuliner" -> {"alam", "kuliner"}; "" -> empty set. */
    @NonNull
    public static Set<String> parseTags(@Nullable String csv) {
        if (csv == null || csv.trim().isEmpty()) {
            return Collections.emptySet();
        }
        Set<String> out = new LinkedHashSet<>();
        for (String part : csv.split(",")) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty()) {
                out.add(trimmed);
            }
        }
        return out;
    }

    /** Inverse of parseTags; sorted so stored values are deterministic. */
    @NonNull
    public static String tagsToCsv(@Nullable Set<String> tags) {
        if (tags == null || tags.isEmpty()) {
            return "";
        }
        List<String> sorted = new ArrayList<>(tags);
        Collections.sort(sorted);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < sorted.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(sorted.get(i));
        }
        return sb.toString();
    }

    /** Candidate total: sum of budget lines + sum of place costs (Long IDR). */
    public static long candidateTotal(long budgetSum, long placeCostSum) {
        return budgetSum + placeCostSum;
    }

    /** Per-person split in whole IDR; null when total <= 0 or peopleCount <= 0. */
    @Nullable
    public static Long perPersonCost(long total, int peopleCount) {
        if (total <= 0L || peopleCount <= 0) {
            return null;
        }
        return total / (long) peopleCount;
    }

    /** Extract "14.00" from an Open-Meteo hourly ISO timestamp like "2026-12-13T14:00". */
    @NonNull
    public static String formatHourLabel(@Nullable String isoDateTime) {
        if (isoDateTime == null) return "";
        int idx = isoDateTime.indexOf('T');
        if (idx < 0 || idx + 1 >= isoDateTime.length()) {
            return isoDateTime;
        }
        String timePart = isoDateTime.substring(idx + 1);
        if (timePart.length() >= 5) {
            return timePart.substring(0, 5).replace(':', '.');
        }
        return isoDateTime;
    }

    /** Budget fit boundary: total == budget is still "Sesuai". */
    @NonNull
    public static BudgetStatus budgetStatus(long total, long budget) {
        float ratio;
        if (budget > 0L) {
            float raw = (float) total / (float) budget;
            ratio = Math.max(0f, Math.min(1f, raw));
        } else {
            ratio = 0f;
        }
        if (total <= budget) {
            return new BudgetStatus(true, budget - total, ratio);
        } else {
            return new BudgetStatus(false, total - budget, ratio);
        }
    }

    /**
     * Activity fit %: |group tags ∩ (candidate tags ∪ place categories)| / |group tags| * 100.
     * Null ("—") when the group has no tags.
     */
    @Nullable
    public static Integer activityFitPct(
            @NonNull Set<String> groupTags,
            @NonNull Set<String> candidateTags,
            @NonNull Collection<String> placeCategories
    ) {
        if (groupTags.isEmpty()) {
            return null;
        }
        Set<String> available = new HashSet<>(candidateTags);
        for (String cat : placeCategories) {
            if (cat != null) {
                available.add(cat.trim());
            }
        }
        int hits = 0;
        for (String tag : groupTags) {
            if (available.contains(tag)) {
                hits++;
            }
        }
        return (hits * 100) / groupTags.size();
    }

    /** "800000" -> "Rp800.000" (id-ID grouping, manual so unit tests are deterministic). */
    @NonNull
    public static String formatRupiah(long value) {
        boolean negative = value < 0L;
        String digits = Long.toString(Math.abs(value));
        StringBuilder grouped = new StringBuilder();
        int len = digits.length();
        for (int i = 0; i < len; i++) {
            if (i > 0 && (len - i) % 3 == 0) {
                grouped.append('.');
            }
            grouped.append(digits.charAt(i));
        }
        return (negative ? "-Rp" : "Rp") + grouped;
    }

    /** OSRM metres -> "850 m" / "28,4 km". Null -> "—" (never a fake 0). */
    @NonNull
    public static String formatDistance(@Nullable Double distanceM) {
        if (distanceM == null || distanceM < 0.0) {
            return "—";
        }
        if (distanceM < 1000.0) {
            return ((int) distanceM.doubleValue()) + " m";
        }
        return String.format(new Locale("in", "ID"), "%.1f km", distanceM / 1000.0);
    }

    /** OSRM seconds -> "25 mnt" / "1 j 5 mnt" / "2 j". Null -> "—". */
    @NonNull
    public static String formatDuration(@Nullable Double durationS) {
        if (durationS == null || durationS < 0.0) {
            return "—";
        }
        int totalMinutes = (int) (durationS / 60.0);
        int hours = totalMinutes / 60;
        int minutes = totalMinutes % 60;
        if (hours == 0) {
            return minutes + " mnt";
        }
        if (minutes == 0) {
            return hours + " j";
        }
        return hours + " j " + minutes + " mnt";
    }

    /** Crowd label. Null = organizer has not rated yet. */
    @NonNull
    public static String crowdLabel(@Nullable Integer level) {
        if (level == null) return "belum dinilai";
        switch (level) {
            case 1: return "Rendah";
            case 2: return "Sedang";
            case 3: return "Cukup ramai";
            case 4: return "Ramai";
            case 5: return "Sangat ramai";
            default: return "belum dinilai";
        }
    }

    /** Coarse WMO weather-code label for context cards. */
    @NonNull
    public static String weatherCodeLabel(@Nullable Integer code) {
        if (code == null) return "—";
        switch (code) {
            case 0: return "Cerah";
            case 1:
            case 2: return "Cerah berawan";
            case 3: return "Berawan";
            case 45:
            case 48: return "Berkabut";
            case 51:
            case 53:
            case 55:
            case 56:
            case 57: return "Gerimis";
            case 61:
            case 63:
            case 65:
            case 66:
            case 67:
            case 80:
            case 81:
            case 82: return "Hujan";
            case 71:
            case 73:
            case 75:
            case 77:
            case 85:
            case 86: return "Salju";
            case 95:
            case 96:
            case 99: return "Badai petir";
            default: return "—";
        }
    }

    /** Strict yyyy-MM-dd shape check for planned dates (minSdk 24 compatible). */
    public static boolean isIsoDate(@Nullable String text) {
        if (text == null || !ISO_DATE_PATTERN.matcher(text).matches()) {
            return false;
        }
        int month = Integer.parseInt(text.substring(5, 7));
        int day = Integer.parseInt(text.substring(8, 10));
        return month >= 1 && month <= 12 && day >= 1 && day <= 31;
    }

    /**
     * Fuel estimate: distance / consumption * fuel price, rounded to nearest Rp1.000.
     * Returns null when any prerequisite is missing/invalid.
     */
    @Nullable
    public static Long fuelEstimate(@Nullable Double distanceM, double consumptionKmpl, long fuelPricePerLiter) {
        if (distanceM == null || distanceM <= 0.0) return null;
        if (consumptionKmpl <= 0.0 || fuelPricePerLiter < 0L) return null;
        double liters = (distanceM / 1000.0) / consumptionKmpl;
        double rawCost = liters * (double) fuelPricePerLiter;
        return ((long) ((rawCost + 500.0) / 1000.0)) * 1000L;
    }

    /**
     * Map an OSM (Nominatim or Photon) class/type pair to BandingJalan's fixed
     * activity-tag set so searched POIs auto-contribute to activity fit %.
     */
    @NonNull
    public static String nominatimTag(@Nullable String osmClass, @Nullable String type) {
        String t = type == null ? "" : type.toLowerCase(Locale.ROOT);
        String c = osmClass == null ? "" : osmClass.toLowerCase(Locale.ROOT);
        if (MUSEUM_TYPES.contains(t)) return "museum/budaya";
        if ("attraction".equals(t) && !"tourism".equals(c)) return "museum/budaya";
        if (WAHANA_TYPES.contains(t)) return "wahana";
        if (ALAM_TYPES.contains(t)
                || ("natural".equals(c) && !t.trim().isEmpty())
                || ("water".equals(c) && "lake".equals(t))) {
            return "alam";
        }
        if (BELANJA_TYPES.contains(t) || "shop".equals(c)) return "belanja";
        if (KULINER_TYPES.contains(t)) return "kuliner";
        if ("tourism".equals(c) && "attraction".equals(t)) return "family-friendly";
        return "";
    }

    /** Friendly Indonesian place-type badge for Photon/OSM search results. */
    @NonNull
    public static String osmTypeLabel(@Nullable String osmClass, @Nullable String type) {
        String c = osmClass == null ? "" : osmClass.toLowerCase(Locale.ROOT);
        String t = type == null ? "" : type.toLowerCase(Locale.ROOT);
        switch (t) {
            case "city":
            case "town":
            case "municipality":
                return "Kota";
            case "village":
            case "suburb":
            case "hamlet":
            case "locality":
            case "district":
                return "Kawasan";
            case "administrative":
            case "state":
            case "county":
                return "Wilayah";
            case "theme_park":
                return "Taman Hiburan";
            case "water_park":
                return "Waterpark";
            case "zoo":
                return "Kebun Binatang";
            case "aquarium":
                return "Akuarium";
            case "beach":
                return "Pantai";
            case "lake":
            case "reservoir":
                return "Danau";
            case "waterfall":
                return "Air Terjun";
            case "peak":
            case "volcano":
                return "Gunung";
            case "park":
            case "garden":
            case "nature_reserve":
            case "forest":
                return "Taman & Alam";
            case "viewpoint":
                return "Spot Pemandangan";
            case "museum":
                return "Museum";
            case "temple":
            case "monument":
            case "memorial":
            case "heritage":
            case "historic":
                return "Wisata Budaya";
            case "cafe":
                return "Kafe";
            case "restaurant":
            case "fast_food":
            case "food_court":
                return "Kuliner";
            case "mall":
            case "department_store":
                return "Mal";
            case "market":
            case "marketplace":
                return "Pasar";
            case "hotel":
            case "resort":
            case "guest_house":
            case "hostel":
            case "villa":
                return "Penginapan";
            default:
                if ("tourism".equals(c)) return "Wisata";
                if ("leisure".equals(c)) return "Rekreasi";
                if ("shop".equals(c)) return "Belanja";
                if ("amenity".equals(c)) return "Tempat";
                return "Lokasi";
        }
    }

    /** Duplicate awareness: trimmed, case-insensitive name match warns, never blocks. */
    public static boolean hasDuplicateName(@NonNull Collection<String> existingNames, @Nullable String name) {
        if (name == null) return false;
        String target = name.trim().toLowerCase(Locale.ROOT);
        if (target.isEmpty()) return false;
        for (String existing : existingNames) {
            if (existing != null && existing.trim().toLowerCase(Locale.ROOT).equals(target)) {
                return true;
            }
        }
        return false;
    }
}
