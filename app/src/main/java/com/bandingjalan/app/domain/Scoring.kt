package com.bandingjalan.app.domain

import java.util.Locale

/** Fixed activity tag set (FR-02/FR-09). Place categories reuse the same set for fit %. */
val ACTIVITY_TAGS: List<String> = listOf(
    "alam",
    "kuliner",
    "belanja",
    "family-friendly",
    "museum/budaya",
    "wahana",
)

/** "alam,kuliner" -> {"alam", "kuliner"}; "" -> empty set. Pure logic, unit-tested. */
fun parseTags(csv: String?): Set<String> =
    csv.orEmpty().split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()

/** Inverse of [parseTags]; sorted so stored values are deterministic. */
fun tagsToCsv(tags: Set<String>): String = tags.sorted().joinToString(",")

/** Candidate total (FR-06): Σ budget lines + Σ place costs. All money is Long IDR. */
fun candidateTotal(budgetSum: Long, placeCostSum: Long): Long = budgetSum + placeCostSum

data class BudgetStatus(
    val isWithinBudget: Boolean,
    /** >0 = remaining when within; >0 = overspend when over. */
    val diff: Long,
    /** total/budget capped at 1.0 for the ratio bar (FR-10). */
    val ratio: Float,
)

/** Budget fit boundary (FR-10): total == budget is still "Sesuai". */
fun budgetStatus(total: Long, budget: Long): BudgetStatus {
    val ratio = if (budget > 0) (total.toFloat() / budget.toFloat()).coerceIn(0f, 1f) else 0f
    return if (total <= budget) {
        BudgetStatus(isWithinBudget = true, diff = budget - total, ratio = ratio)
    } else {
        BudgetStatus(isWithinBudget = false, diff = total - budget, ratio = ratio)
    }
}

/**
 * Activity fit % (TechSpec §6): |group tags ∩ (candidate tags ∪ place categories)|
 * ÷ |group tags| × 100. Null ("—") when the group has no tags.
 */
fun activityFitPct(
    groupTags: Set<String>,
    candidateTags: Set<String>,
    placeCategories: Collection<String>,
): Int? {
    if (groupTags.isEmpty()) return null
    val available = candidateTags + placeCategories.map { it.trim() }
    val hits = groupTags.count { it in available }
    return (hits * 100) / groupTags.size
}

/** "800000" -> "Rp800.000" (id-ID grouping, manual so unit tests are deterministic). */
fun formatRupiah(value: Long): String {
    val negative = value < 0
    val digits = kotlin.math.abs(value).toString()
    val grouped = digits.reversed().chunked(3).joinToString(".").reversed()
    return (if (negative) "-Rp" else "Rp") + grouped
}

/** OSRM metres -> "850 m" / "28,4 km". Null -> "—" (never a fake 0). */
fun formatDistance(distanceM: Double?): String {
    if (distanceM == null || distanceM < 0) return "—"
    return if (distanceM < 1000) {
        "${distanceM.toInt()} m"
    } else {
        String.format(Locale("in", "ID"), "%.1f km", distanceM / 1000.0)
    }
}

/** OSRM seconds -> "25 mnt" / "1 j 5 mnt" / "2 j". Null -> "—". */
fun formatDuration(durationS: Double?): String {
    if (durationS == null || durationS < 0) return "—"
    val totalMinutes = (durationS / 60.0).toInt()
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return when {
        hours == 0 -> "$minutes mnt"
        minutes == 0 -> "$hours j"
        else -> "$hours j $minutes mnt"
    }
}

/** Crowd label (FR-09). Null = the organizer has not rated yet. Always "perkiraanmu". */
fun crowdLabel(level: Int?): String = when (level) {
    null -> "belum dinilai"
    1 -> "Rendah"
    2 -> "Sedang"
    3 -> "Cukup ramai"
    4 -> "Ramai"
    5 -> "Sangat ramai"
    else -> "belum dinilai"
}

/** Coarse WMO weather-code label for the context card (not scored). */
fun weatherCodeLabel(code: Int?): String = when (code) {
    null -> "—"
    0 -> "Cerah"
    1, 2 -> "Cerah berawan"
    3 -> "Berawan"
    45, 48 -> "Berkabut"
    51, 53, 55, 56, 57 -> "Gerimis"
    61, 63, 65, 66, 67, 80, 81, 82 -> "Hujan"
    71, 73, 75, 77, 85, 86 -> "Salju"
    95, 96, 99 -> "Badai petir"
    else -> "—"
}

/** Strict yyyy-MM-dd shape check for planned dates (no java.time before API 26). */
fun isIsoDate(text: String): Boolean {
    if (!Regex("""^\d{4}-\d{2}-\d{2}$""").matches(text)) return false
    val month = text.substring(5, 7).toInt()
    val day = text.substring(8, 10).toInt()
    return month in 1..12 && day in 1..31
}

/**
 * Fuel estimate (FR-07): distance ÷ consumption × fuel price, rounded to the
 * nearest Rp1.000. Returns null when any prerequisite is missing/invalid —
 * the caller must show an explanation, never a fake number.
 */
fun fuelEstimate(distanceM: Double?, consumptionKmpl: Double, fuelPricePerLiter: Long): Long? {
    if (distanceM == null || distanceM <= 0) return null
    if (consumptionKmpl <= 0 || fuelPricePerLiter < 0) return null
    val liters = (distanceM / 1000.0) / consumptionKmpl
    val rawCost = liters * fuelPricePerLiter.toDouble()
    return ((rawCost + 500.0) / 1000.0).toLong() * 1000L
}

/**
 * Map a Nominatim result to the fixed activity-tag set (FR-08b) so lookup
 * places can count toward activity fit %. Unknown types return "" — the UI
 * then keeps the raw OSM type as the category text for the user to adjust.
 */
fun nominatimTag(osmClass: String?, type: String?): String {
    val t = type.orEmpty().lowercase()
    val c = osmClass.orEmpty().lowercase()
    return when {
        t in setOf("museum", "gallery", "arts_centre", "attraction") && c != "tourism" || t == "museum" -> "museum/budaya"
        t in setOf("theme_park", "zoo", "aquarium", "water_park") -> "wahana"
        t in setOf(
            "park", "forest", "nature_reserve", "peak", "waterfall", "spring",
            "beach", "garden", "viewpoint", "picnic_site",
        ) -> "alam"
        t in setOf("mall", "marketplace", "department_store", "market") -> "belanja"
        t in setOf("restaurant", "cafe", "fast_food", "food_court") -> "kuliner"
        c == "tourism" && t == "museum" -> "museum/budaya"
        else -> ""
    }
}

/** Duplicate awareness (FR-16): trimmed, case-insensitive name match warns, never blocks. */
fun hasDuplicateName(existingNames: Collection<String>, name: String): Boolean {
    val target = name.trim().lowercase()
    if (target.isEmpty()) return false
    return existingNames.any { it.trim().lowercase() == target }
}
