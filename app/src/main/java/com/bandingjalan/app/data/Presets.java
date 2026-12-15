package com.bandingjalan.app.data;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Curated starter presets for Indonesian weekend destinations. */
public final class Presets {

    private Presets() {}

    private static Set<String> tags(String... values) {
        return new LinkedHashSet<>(Arrays.asList(values));
    }

    public static final List<PresetDestination> STARTER_PRESETS = Collections.unmodifiableList(Arrays.asList(
            new PresetDestination("Kota Bandung", "Jawa Barat", -6.92222, 107.60694, tags("kuliner", "belanja", "family-friendly")),
            new PresetDestination("Kota Bogor", "Jawa Barat", -6.59714, 106.80604, tags("alam", "kuliner", "family-friendly")),
            new PresetDestination("Puncak", "Jawa Barat", -6.70495, 106.96088, tags("alam", "family-friendly")),
            new PresetDestination("Lembang", "Jawa Barat", -6.81639, 107.61646, tags("alam", "kuliner", "family-friendly")),
            new PresetDestination("Kota Yogyakarta", "DI Yogyakarta", -7.79558, 110.36949, tags("museum/budaya", "kuliner", "belanja")),
            new PresetDestination("Kota Malang", "Jawa Timur", -7.96662, 112.63242, tags("kuliner", "alam")),
            new PresetDestination("Kota Batu", "Jawa Timur", -7.86714, 112.52083, tags("wahana", "family-friendly", "alam")),
            new PresetDestination("Kota Semarang", "Jawa Tengah", -6.96667, 110.41667, tags("kuliner", "museum/budaya")),
            new PresetDestination("Sentul", "Jawa Barat", -6.57389, 106.86385, tags("alam", "family-friendly")),
            new PresetDestination("Cibodas", "Jawa Barat", -6.73333, 107.01667, tags("alam")),
            new PresetDestination("Kota Sukabumi", "Jawa Barat", -6.92691, 106.92943, tags("alam", "kuliner")),
            new PresetDestination("Kota Cirebon", "Jawa Barat", -6.73197, 108.55203, tags("kuliner", "museum/budaya"))
    ));
}
