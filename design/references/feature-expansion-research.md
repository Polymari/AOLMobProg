# BandingJalan — Feature Expansion Research

Date: 2026-12-13  
Target stack: Kotlin 2.0.21, Jetpack Compose (BOM `2024.12.01`), AGP 8.7.3, `minSdk 24`, `compileSdk 35`, Room 2.6.1, Retrofit 2.11.0, Supabase PostgREST sync.

This document evaluates primary-source APIs and Android libraries for expanding BandingJalan beyond city-only search into **any-place search & POI discovery**, **live + hourly weather**, **interactive maps & route drawing**, and **high-impact travel features**, prioritizing **zero-billing / no-API-key** options that remain reliable in Indonesia and offline-first.

---

## 1. Adding Places & POIs as Destinations (Not Only Cities)

### Root Cause in Current Codebase
- `CandidateRepository.searchDestinations()` and `ExploreScreen` currently query **Open-Meteo Geocoding** (`https://geocoding-api.open-meteo.com/v1/search`), which indexes populated places/cities from GeoNames only — not cafes, beaches, malls, theme parks, or landmarks.
- `NominatimApi` already exists in `Apis.kt`, but is only wired inside `CandidateDetailScreen` for sub-places (FR-08b), not for adding top-level destinations or discovering nearby spots.

### Primary-Source Comparison

| Option | Primary Source | Coverage in Indonesia | Auth / Cost | Limits / Tradeoffs |
|---|---|---|---|---|
| **Photon (Komoot)** *(Recommended primary)* | [github.com/komoot/photon](https://github.com/komoot/photon) (`docs/api-v1.md`) | Excellent OSM POIs + cities + landmarks (verified live: `"Farmhouse Lembang"` → `tourism:theme_park`, `"Kawah Putih"` → `water:lake`) | **None / Free** | Supports `lat`/`lon` location bias, `limit`, `lang`, `osm_tag` filter, and `/reverse` geocoding. Public instance fair-use; no strict 1 req/s wall like Nominatim. |
| **Nominatim (OSM)** *(Fallback / existing)* | [nominatim.org/release-docs/latest/api/Search](https://nominatim.org/release-docs/latest/api/Search/) | Excellent OSM POIs + addresses | **None / Free** (requires `User-Agent`) | Strict 1 req/sec policy, explicitly forbids type-ahead autocomplete. Keep for explicit named-place fallback. |
| **Wikipedia ID Geosearch** *(Nearby POI discovery)* | [mediawiki.org/wiki/API:Geosearch](https://www.mediawiki.org/wiki/API:Geosearch) | Real Indonesian landmarks with descriptions + CC-licensed thumbnails (verified live around Bandung: Jalan Braga, Gedung DENIS, etc.) | **None / Free** (`User-Agent` header) | Radius max `10000` m (`ggsradius`); best for *"Tempat menarik sekitar"* + hero thumbnails, not for small cafes. |
| **Google Places API (New)** | [developers.google.com/maps/documentation/places/android-sdk](https://developers.google.com/maps/documentation/places/android-sdk) | Best commercial Indonesian POI coverage (cafes, malls, ratings) | **Billing account + API key required** | Free monthly cap per SKU, but requires credit card setup in Google Cloud. |

### Recommended Implementation
1. Add `PhotonApi` (`https://photon.komoot.io/`) to `Apis.kt` supporting both `/api` (forward search with optional `lat`/`lon` bias toward the user's `home_origin` or Indonesia center) and `/reverse` (for GPS & map pin drops).
2. Unify destination search in **Setup** and **Explore** to query **Photon** so users can add **cities, beaches, theme parks, cafes, malls, or tourist spots** directly as trip candidates — automatically displaying a type badge (`Taman Hiburan`, `Danau`, `Kota`, `Kafe`) and pre-mapping `osm_key`/`osm_value` into BandingJalan's activity tags via `nominatimTag()`.
3. Keep Open-Meteo Geocoding / Nominatim as silent fallback if Photon times out, and keep manual mode for offline.
4. Add a **"Rekomendasi sekitar"** horizontal discovery carousel in `CandidateDetailScreen` powered by **Indonesian Wikipedia Geosearch** (`id.wikipedia.org/w/api.php`) so users can browse nearby landmarks with real descriptions/photos and tap `+ Tambah` into their places list.

---

## 2. Live Weather (Current Conditions + Hourly Timeline + Extended Forecast)

### Root Cause in Current Codebase
- `OpenMeteoForecastApi` currently only requests `daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max,weather_code` with `forecast_days=4`.
- There is no live current temperature, feels-like temp, humidity, wind speed, day/night icon, hourly rain curve, or dashboard weather card.

### Primary-Source Verification (Open-Meteo Forecast API)
- Source: [open-meteo.com/en/docs](https://open-meteo.com/en/docs) (verified live against `api.open-meteo.com/v1/forecast` for Bandung `-6.92222, 107.60694`).
- Single existing HTTP call supports all three blocks simultaneously with **no API key and no extra latency**:
  - `current=temperature_2m,apparent_temperature,relative_humidity_2m,precipitation,weather_code,wind_speed_10m,is_day`
  - `hourly=temperature_2m,precipitation_probability,weather_code` (next 24 hours sliced client-side)
  - `daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max,weather_code,uv_index_max` with `forecast_days=7` (up to `16` days supported!)
  - `timezone=auto` (automatically handles WIB / WITA / WIT across Indonesia instead of hardcoding `Asia/Jakarta`!).

### Recommended Implementation
1. Extend `OpenMeteoForecastApi` and `ForecastResponse` DTO with nullable `current` and `hourly` models + `forecast_days=7` + `timezone=auto`.
2. **Live Weather Hero Banner** on `CandidateDetailScreen` (big current temp `22°C`, condition icon with day/night awareness, `"Terasa 25°C · Lembap 96% · Angin 4 km/j"`), followed by a **24-hour horizontal hourly strip** (time, icon, temp, rain %) and the **7-day forecast strip** (highlighting the trip's planned date if within range!).
3. **Dashboard Live Weather Pill/Strip**: when `home_origin` or an active decision exists, show a live weather mini-card right on the Dashboard (cached in memory/Room so offline still degrades gracefully to the last snapshot + `"Diperbarui ..."` timestamp).
4. Zero breaking Room migration required for live current/hourly (can be kept in a clean cache table or lightweight `current_weather` columns / in-memory cache backed by the existing Room `weather_snapshot` table for offline daily persistence).

---

## 3. Interactive Maps Integration & Route Drawing

### Primary-Source Comparison

| Option | Primary Source | Vector vs Raster | API Key / Billing | Android / Compose Fit |
|---|---|---|---|---|
| **MapLibre Native Android (`org.maplibre.gl:android-sdk-opengl` or `android-sdk`) + OpenFreeMap** *(Recommended)* | [maplibre.org](https://maplibre.org/maplibre-native/android/api/) & [openfreemap.org](https://openfreemap.org/) | **Crisp 60fps Vector Tiles** (`https://tiles.openfreemap.org/styles/liberty`, verified live: 111 layers) | **None / 100% Free** | Works cleanly inside Compose via `AndroidView` (zero KMP/Compose BOM conflicts on Kotlin 2.0.21 + minSdk 24), supports GeoJSON `LineString` routes, custom markers, tap-to-pick coordinates, and camera `LatLngBounds` animation. Note: `android-sdk-opengl` avoids Vulkan quirks on older devices/emulators. |
| **MapLibre Compose (`org.maplibre.compose:maplibre-compose`)** | [github.com/maplibre/maplibre-compose](https://github.com/maplibre/maplibre-compose) | Crisp Vector Tiles | **None / 100% Free** | Declarative Compose API (`0.18.0`), requires matching Kotlin/Compose versions; worth trying or falling back to native `MapView` wrapper if version conflicts arise. |
| **Google Maps Compose (`maps-compose`)** | [developers.google.com/maps/documentation/android-sdk](https://developers.google.com/maps/documentation/android-sdk) | Best Indonesian POI labels | **Google Cloud Billing account + API key required** | Great UX, but requires credit card/billing setup and API key injection in `local.properties` / `AndroidManifest.xml`. |
| **Google Maps Android Intents** *(Complementary — always add!)* | [developers.google.com/maps/documentation/urls/android-intents](https://developers.google.com/maps/documentation/urls/android-intents) | Launches Google Maps app | **None / Free** | 1-tap `"Buka di Google Maps"` (`geo:lat,lng?q=name` and `google.navigation:q=lat,lng`) for turn-by-turn navigation & Street View without billing. |

### Free Driving Route Geometry (Already Half-Built!)
- Primary source: [project-osrm.org/docs/v5.24.0/api](https://project-osrm.org/docs/v5.24.0/api/).
- `OsrmApi` currently sends `overview=false`, discarding the driving path.
- Switching to `overview=simplified&geometries=geojson` returns a ready-to-render GeoJSON `LineString` of `[lng, lat]` pairs along real Indonesian roads!

### Where Maps Fit Best in BandingJalan
1. **Candidate Detail Mini-Map Card (expandable to full-screen):** Shows the candidate pin, driving route line from `Kota Asal`, and pins for every added `Place` inside that destination, plus a `"Navigasi (Google Maps)"` intent button.
2. **Compare Map View Toggle (List ↔ Map):** On `CompareScreen`, toggle between scoreboard cards and a map showing `Kota Asal` + all candidate destinations color-coded by budget fit (olive = hemat, terracotta = selected, crimson = lewat), tapping a pin highlights its card!
3. **Itinerary Route Map:** Visualizes the winning destination + numbered place stops (`1`, `2`, `3`) + `"Mulai Navigasi"` button.
4. **Drop-Pin Picker ("Pilih di peta"):** Let users tap anywhere on the map to add a custom place/destination or set their `Kota Asal`!

---

## 4. High-Impact Extra Features ("Wow Factor" for Final Project Demo)

| Feature | Tech / API Needed | Effort | Demo Impact |
|---|---|---|---|
| **1. Destination Hero Photos + Descriptions** | Wikimedia REST API (`id.wikipedia.org/api/rest_v1/page/summary/{title}`) + **Coil Compose** (`coil-compose`) — zero API key, cached on disk | Low | **Huge** — transforms cards & Candidate/Itinerary headers with real photos of Bandung, Lembang, Yogyakarta, Borobudur, etc. |
| **2. Per-Person Budget Split** | Pure domain math (`total / group.peopleCount`) — zero API, zero DB changes | Very Low | **High** — instantly shows `"Rp200.000 / orang"` on Compare, Candidate Detail, and Itinerary share text! |
| **3. 1-Tap GPS "Lokasi saya"** | Android `LocationManager` (or `play-services-location`) + Photon `/reverse` + runtime `ACCESS_COARSE_LOCATION` permission | Low | **High** — sets `Kota Asal` in 1 tap instead of typing a city. |
| **4. One-Tap Google Maps Handoff** | Android `Intent.ACTION_VIEW` (`google.navigation:q=lat,lng` & `geo:lat,lng?q=...`) | Very Low | **High** — practical real-world finish to every Itinerary and Place row. |
| **5. Packing / Trip Checklist** | Small Room table (`checklist_item` linked to `trip_group`) with checkboxes on Itinerary | Medium | **Medium-High** — turns Itinerary into an interactive pre-departure checklist. |

---

## 5. Proposed Implementation Roadmap (Modular Phases)

- **Phase A — Universal Place Search + Live & Hourly Weather (Zero new heavy SDKs, fast win):**
  - Add `PhotonApi` for searching **any place/POI or city** in Setup, Explore, and Place Lookup (with type badges & auto-tags).
  - Upgrade `OpenMeteoForecastApi` with `current` + `hourly` (24h) + `7-day` daily forecast + `timezone=auto`.
  - Add live weather hero + 24h hourly strip on Candidate Detail & live home/trip weather card on Dashboard.
  - Add **Per-Person Budget Split** (`Rp…/orang`) across Compare, Detail, and Itinerary.
- **Phase B — Interactive MapLibre Vector Maps + OSRM Route Lines + Google Maps Handoff:**
  - Integrate **MapLibre Android (`org.maplibre.gl:android-sdk-opengl`)** + **OpenFreeMap (`liberty`)** vector tiles (zero API key, zero billing).
  - Enable OSRM `overview=simplified&geometries=geojson` to draw real driving routes from Home → Destination.
  - Add interactive map cards on **Candidate Detail**, **Itinerary** (with numbered stop pins), **Compare** (List/Map toggle), plus **Map Pin Picker** & **1-tap Google Maps Navigation intent**.
- **Phase C — Real Photos, Nearby Discovery & GPS:**
  - Add **Coil** + **Wikipedia ID API** for real destination cover photos and *"Rekomendasi sekitar"* nearby landmark discovery.
  - Add 1-tap **"Gunakan lokasi saat ini"** GPS button on Profile (`Kota asal`) using Photon reverse geocoding.
