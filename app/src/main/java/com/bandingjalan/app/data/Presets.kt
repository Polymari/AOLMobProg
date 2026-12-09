package com.bandingjalan.app.data

/**
 * Curated starter presets (FR-14, adopted potential 2).
 *
 * Replaceable data, not code paths: name/region/coordinates/tags only.
 * NO costs, crowd ratings, or distances are ever prefilled — distance is
 * computed from the organizer's own home origin when a preset is tapped
 * (TechSpec §8 rule 1). Coordinates follow Open-Meteo geocoding results
 * for these well-known Indonesian weekend destinations.
 */
data class PresetDestination(
    val name: String,
    val admin1: String,
    val lat: Double,
    val lng: Double,
    val tags: Set<String>,
)

val STARTER_PRESETS: List<PresetDestination> = listOf(
    PresetDestination("Kota Bandung", "Jawa Barat", -6.92222, 107.60694, setOf("kuliner", "belanja", "family-friendly")),
    PresetDestination("Kota Bogor", "Jawa Barat", -6.59714, 106.80604, setOf("alam", "kuliner", "family-friendly")),
    PresetDestination("Puncak", "Jawa Barat", -6.70495, 106.96088, setOf("alam", "family-friendly")),
    PresetDestination("Lembang", "Jawa Barat", -6.81639, 107.61646, setOf("alam", "kuliner", "family-friendly")),
    PresetDestination("Kota Yogyakarta", "DI Yogyakarta", -7.79558, 110.36949, setOf("museum/budaya", "kuliner", "belanja")),
    PresetDestination("Kota Malang", "Jawa Timur", -7.96662, 112.63242, setOf("kuliner", "alam")),
    PresetDestination("Kota Batu", "Jawa Timur", -7.86714, 112.52083, setOf("wahana", "family-friendly", "alam")),
    PresetDestination("Kota Semarang", "Jawa Tengah", -6.96667, 110.41667, setOf("kuliner", "museum/budaya")),
    PresetDestination("Sentul", "Jawa Barat", -6.57389, 106.86385, setOf("alam", "family-friendly")),
    PresetDestination("Cibodas", "Jawa Barat", -6.73333, 107.01667, setOf("alam")),
    PresetDestination("Kota Sukabumi", "Jawa Barat", -6.92691, 106.92943, setOf("alam", "kuliner")),
    PresetDestination("Kota Cirebon", "Jawa Barat", -6.73197, 108.55203, setOf("kuliner", "museum/budaya")),
)
