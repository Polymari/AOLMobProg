# BandingJalan — Technical Specification (deepening of PRD §4)

Baseline: `BandingJalan-PRD.md` (approved). Stack: Android Studio default
Empty Activity template direction — Kotlin + Jetpack Compose + Material 3,
Room for SQLite, Retrofit for APIs.

## 1. Version baseline (pinned, known-compatible)

| Component | Pinned | Notes |
|---|---|---|
| compileSdk / targetSdk | 35 / 35 | Installed locally (platforms to android-37.0) |
| minSdk | 24 | Broad device coverage |
| AGP | 8.7.3 | Requires Gradle 8.9+, JDK 17+ (local JDK 18 OK; Studio JBR preferred) |
| Kotlin | 2.0.21 | Compose compiler via Kotlin plugin |
| KSP | 2.0.21-1.0.28 | Room compiler |
| Compose BOM | 2024.12.01 | ui, ui-graphics, material3, tooling |
| Activity Compose | 1.9.3 | `ComponentActivity.setContent` |
| Lifecycle VM Compose | 2.8.7 | `viewModel()` in Compose |
| Navigation Compose | 2.8.5 | Typed string routes (see §3) |
| Room | 2.6.1 | runtime + ktx + compiler (KSP) |
| Retrofit | 2.11.0 | + converter-gson 2.11.0 |
| Coroutines | 1.9.0 | via lifecycle/room-ktx transitives |

If the wizard offers newer patches at scaffold time, accept them and
record the final versions here before first commit.

## 2. Architecture

Single activity, unidirectional data flow, offline-first:

```
Compose screens -> ViewModels (StateFlow<UiState>) -> Repositories
  -> Room DAOs (source of truth for UI)
  -> Retrofit clients (Open-Meteo, OSRM, Nominatim) -> DTOs -> entities
```

Rules:
- UI never reads DTOs directly; repositories map DTO → entity and insert.
- API failure never blocks viewing/editing saved data; errors surface as
  UiState.Error with retry.
- Weather snapshots and OSRM values are stored with fetched timestamps;
  staleness is displayed, never hidden.

## 3. Navigation & screens

Routes: `home` · `setup/{groupId?}` · `candidate/{candidateId}` ·
`compare/{groupId}` · `itinerary/{groupId}`

1. **Home** — trip groups list, create button, last decision summary.
2. **Setup** — home origin (search once, reuse), people count, total
   budget, activity tag multi-select.
3. **Add candidate** (in Setup/Detail) — destination search results
   (name, admin1/admin2, country), tap to add.
4. **Candidate detail** — weather card (4-day, fetched-at), OSRM
   distance/duration ("tanpa macet"), budget lines CRUD, activity tags,
   crowd slider 1–5 ("perkiraanmu"), places list.
5. **Places** — manual add form (name/category/est. cost) + named-place
   lookup (Nominatim results list, pick one to save).
6. **Compare** — table of group × candidates: budget fit, distance/
   duration, activity fit %, crowd level; "Pilih ini" saves decision.
7. **Itinerary** — winner summary, places + costs, planned date,
   offline-readable.

## 4. Room schema (v1)

All PKs `autoGenerate`. FK cascade delete from group → candidate →
place/budget/snapshot. Indexes: candidate(group_id), place(candidate_id),
budget_item(candidate_id), weather_snapshot(candidate_id, date) UNIQUE.

| Entity | Fields |
|---|---|
| `home_origin` | id, name, lat, lng (single-row; DAO upsert) |
| `vehicle_profile` | id (single-row), consumption_kmpl (Double), fuel_price_per_liter (Long, IDR) — inputs for the fuel-estimate action only |
| `trip_group` | id, name, people_count, total_budget (Long, IDR), activity_tags (CSV), created_at |
| `candidate` | id, group_id FK, source (`API`/`PRESET`/`MANUAL`), name, admin1?, lat?, lng?, distance_m?, duration_s?, activity_tags (CSV), expected_crowd (1–5), note, created_at — `?` = nullable for manual-only candidates |
| `place` | id, candidate_id FK, name, category, address, lat?, lng?, est_cost (Long), source (`MANUAL`/`NOMINATIM`), note |
| `budget_item` | id, candidate_id FK, label, est_cost (Long), qty |
| `weather_snapshot` | id, candidate_id FK, date (ISO), temp_min, temp_max, precip_prob, weather_code, fetched_at |
| `decision` | id, group_id FK, candidate_id FK, planned_date, created_at |

DAO highlights: `observeGroups()`, `candidatesForGroup(groupId)` (Flow),
`placeCostSum(candidateId)`, `budgetSum(candidateId)`,
`upsertSnapshots(...)` (REPLACE on unique date), `insertDecision(...)`.
Migration policy v1: `version = 1, exportSchema = false`; destructive
fallback allowed only during development, removed before final demo.

## 5. API contracts (Retrofit interfaces — rubric-visible)

Separate client per host (different base URLs/auth headers):

- **OpenMeteoApi** `https://geocoding-api.open-meteo.com/v1/`
  `GET search?name,count,language=id,format=json` →
  `results[{id,name,latitude,longitude,country,admin1,admin2,timezone}]`
- **OpenMeteoForecastApi** `https://api.open-meteo.com/v1/`
  `GET forecast?latitude,longitude,daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max,weather_code,timezone=Asia/Jakarta,forecast_days=4`
  → `daily{time[],temperature_2m_max[],...}`
- **OsrmApi** `https://router.project-osrm.org/route/v1/driving/`
  `GET {lng1},{lat1};{lng2},{lat2}?overview=false` →
  `routes[0]{distance (m), duration (s)}`
- **NominatimApi** `https://nominatim.openstreetmap.org/`
  `GET search?q,format=jsonv2,limit` + interceptor header
  `User-Agent: BandingJalan/1.0 (student project)` →
  `[{name,display_name,lat:"...",lon:"...",class,type,category?}]`
  (lat/lon arrive as strings — map to Double.)

Validation: null/empty `results` → "tidak ditemukan, coba nama lain"
state; HTTP errors mapped to one user message + logcat tag `BandingJalan`.

## 6. Scoring/display rules (no composite score in v1)

- **Candidate total** = Σ budget_item(est_cost × qty) + Σ place.est_cost.
- **Budget status:** total ≤ group budget → "Sesuai (sisa RpX)";
  else "Melebihi RpX". Bar shows total/budget ratio capped at 1.0.
- **Distance:** km from OSRM metres; duration formatted h/m, suffix
  "tanpa macet".
- **Activity fit %:** |candidate tags ∪ place categories ∩ group tags| /
  |group tags| × 100; if group has no tags show "—".
- **Crowd:** 1 Rendah … 5 Sangat ramai, label "perkiraanmu".
- Winner is chosen by the user on Compare; app never auto-recommends
  in v1 (avoids false precision).

## 7. Permissions, privacy, conventions

- Permissions: `INTERNET` only. No location permission (city search is
  typed, not GPS). `usesCleartextTraffic=false`.
- Package: `com.<campus>.bandingjalan` (confirm at scaffold).
- Naming for rubric visibility: `*Dao`, `*Repository`, `*Api`, entities
  in `data/db`, DTOs in `data/api/dto`, screens in `ui/*`.
- Currency: store IDR as Long, format `Rp` with id-ID locale grouping.

## 8. Data provenance (where every compared item's data comes from)

A candidate is not fetched as a finished object from one API. It is
assembled at creation time and then enriched by the organizer:

| Field | Source | Notes |
|---|---|---|
| Destination name, admin region, lat/lng | Open-Meteo Geocoding API (user types the name, picks a result); presets copied from the static seed list; manual fallback may have no coordinates at all | Ambiguity resolved by user pick; admin shown; missing coords shown as "—" |
| Distance + driving duration from home | OSRM API from stored home coords to candidate coords | Labelled "tanpa macet" baseline |
| Weather card | Open-Meteo Forecast API, cached as snapshot with `fetched_at` | Context only, not scored |
| Place name/address/coords/category | Manual entry (A) or Nominatim named search (B) | B verified for specific names; category from OSM `class/type` |
| Place estimated cost, budget lines (transport/food/tickets/parking) | **User-entered only** | No free API gives reliable IDR prices for Indonesian venues |
| Activity tags (candidate) | User-selected from fixed tag set | Destination-level tags have no reliable API source |
| Activity fit % | Computed: group tags ∩ candidate/place tags | See §6 |
| Expected crowd (1–5) | **User-entered only**, labelled "perkiraanmu" | No credible free live/popular-times API (Google Places needs key/billing) |

Rules: (1) fields without an API source stay blank until the user fills
them — never prefill costs or crowd ratings as if they were data;
(2) everything user-entered is editable later; (3) derived values
(distance, totals, fit %) are computed in-app and stored, not typed.

Adopted item-data potentials (chosen 1/2/3/5):
1. **API shell + manual estimates** — the table above is the default path.
2. **Curated starter presets** — a static seed list (~12 destinations,
   coordinates/tags only, sourced from geocoding at build time) shown as
   tap-to-add suggestions; tapping copies them into a fully editable
   candidate. No costs, crowd ratings, or distances prefilled (distance
   is computed from the user's own home origin at add time).
3. **Derived fuel estimate** — button on Candidate detail, enabled only
   when distance exists and `vehicle_profile` is set:
   `est = (distance_km / consumption_kmpl) × fuel_price_per_liter`,
   rounded to nearest Rp1.000, inserted as an editable budget line
   labelled "Bensin (perkiraan)". Never auto-inserted into totals.
5. **Manual-only fallback** — candidate with name only (`source=MANUAL`,
   coords/distance/duration null). Compare renders "—" for missing
   values. Later upgrade path: search the same name in Candidate detail
   and attach the geocoded result without losing entered data.
