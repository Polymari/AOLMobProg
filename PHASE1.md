# BandingJalan — Phase 1 (Core MVP) Implementation Record

Scope per PRD §5.2: FR-01…FR-06, FR-09…FR-14, plus FR-08a (manual places —
the only FR-08 half not deferred to Phase 2). FR-07 (fuel estimate),
FR-08b (Nominatim lookup), FR-15…FR-17 UI remain Phase 2. Schema v1
already contains `vehicle_profile` and snapshot REPLACE semantics so
Phase 2 needs no migration.

## What was built

| Area | Implementation |
|---|---|
| Stack additions | Room 2.6.1 (KSP 2.0.21-1.0.28) — runtime/ktx/compiler; Retrofit 2.11.0 + converter-gson; Navigation-Compose 2.8.5; Lifecycle ViewModel-Compose 2.8.7; Coroutines 1.9.0. All pinned in `gradle/libs.versions.toml` (TechSpec §1). |
| Room schema v1 | `data/db/Entities.kt` + `Daos.kt` + `BandingJalanDatabase.kt` (version 1, exportSchema=false, no destructive fallback). 8 entities exactly per TechSpec §4; FK cascade group→candidate→place/budget/snapshot/decision; unique index on (candidateId, date) for snapshots. |
| APIs (Retrofit) | `data/api/Apis.kt` — `OpenMeteoApi` (geocoding), `OpenMeteoForecastApi`, `OsrmApi`; DTOs in `data/api/dto/Dtos.kt`; 10 s timeouts (NFR-02). INTERNET permission only, cleartext off. |
| Mapping | `data/repository/Mappers.kt` — pure DTO→entity functions (candidate shell, home origin, forecast zip, OSRM first route). Null-tolerant: missing API values stay null → UI "—". |
| Repositories | `HomeRepository` (FR-01), `TripGroupRepository` (FR-02 validation), `CandidateRepository` (FR-03…FR-06, FR-08a, FR-10): 3 creation modes, enrichment legs fail independently, budget/place CRUD, crowd 1–5 / null, decision replace transaction. |
| Scoring (pure) | `domain/Scoring.kt` — candidate total, budget status boundary (equal = "Sesuai"), activity fit %, Rp id-ID grouping, distance/duration format, crowd labels, ISO-date check. No composite score, no auto-winner. |
| Presets (FR-14) | `data/Presets.kt` — 12 destinations, name/region/coords/tags only; tap copies to an editable candidate and enrichment computes distance from the user's home. |
| UI | Single-activity Compose: `HomeScreen` (origin setup + groups, F-1), `SetupScreen` (group fields/validation + 3 candidate modes), `CandidateDetailScreen` (weather card w/ fetched-at, OSRM "tanpa macet", budget CRUD, manual places, tags, crowd "perkiraanmu"), `CompareScreen` (scoreboard + ratio bar + pick winner/date), `ItineraryScreen` (Room-only, offline). Routes per TechSpec §3. |

Data provenance is enforced in code (TechSpec §8): costs/crowd/tags are
user-entered only; distance/weather are API-derived and stored with
`fetched_at`; manual candidates keep null coords/distance/weather.

## Verification evidence (2026-12-09)

- `./gradlew testDebugUnitTest assembleDebug` — **BUILD SUCCESSFUL** (48 s).
  - Unit tests: ExampleUnitTest 1 + MapperAndPresetTest 5 + ScoringTest 11
    = **17 tests, 0 failures/errors**.
  - APK: `app/build/outputs/apk/debug/app-debug.apk`, **10.11 MB**,
    signed with the project-local debug keystore (Phase 0 scheme unchanged;
    all caches still inside this folder).
- `./gradlew assembleDebugAndroidTest` — **BUILD SUCCESSFUL**: the
  instrumented `RoomCascadeTest` (cascade delete = no orphans; snapshot
  REPLACE on same date) compiles.
- KPI-3 destinations live check (same Open-Meteo params as the app,
  top-3 rule): **8/10 strict** against TestPlan's expected strings.
  Misses: Yogyakarta → "DI Yogyakarta" is #1 (correct entity, different
  label than "Kota Yogyakarta"); Malang → "Kabupaten Malang" is #1
  (correct region, not the city). By correct-entity-in-top-3 both count
  as recognizable hits (effectively 10/10 usable) — recorded here
  honestly rather than rounded up. KPI-3's formal gate belongs to
  Phase 2 (it also includes the Nominatim places list).
- Emulator (API 35, project-local AVD `bj_api35` in `.user-home`,
  `emulator-5554`): **verified on device 2026-12-09**.
  - `connectedDebugAndroidTest` — **BUILD SUCCESSFUL, 3/3 tests pass**
    (2× RoomCascadeTest + ExampleInstrumentedTest).
  - Full golden-path UI run via ADB taps: set home origin (Bogor, live
    Open-Meteo) → create group "KeluargaSabtu" (4 orang, Rp800.000) →
    add preset candidate Kota Bandung → detail shows live weather
    (4 days + fetched-at) → set crowd 3/5 → add budget line
    "Bensin 1 × Rp100.000" → after origin was set, retry enrichment
    shows OSRM **123,6 km • 1 j 33 mnt (tanpa macet)** Bogor→Bandung →
    Compare shows total Rp100.000, "Sesuai (sisa Rp700.000)",
    fit 0% (no candidate tags), crowd "Cukup ramai" → decide with
    date 2026-12-13 → Itinerary renders winner + lines + weather.
  - **KPI-2 offline check: PASS.** Airplane mode on + force-stop +
    relaunch: Home (group + origin), Compare (identical totals/
    distance/crowd), and Itinerary all render the same persisted
    values with no network. Airplane mode turned back off after.
  - Bug found & fixed during the run: `HomeScreen` wrote state during
    composition (`showSearch = true` when origin was null), making the
    search UI stick after relaunch. Fixed to derived visibility
    (`showSearch || origin == null`); rebuilt (`testDebugUnitTest
    assembleDebug` BUILD SUCCESSFUL, 26 s), reinstalled with `-r`
    (data preserved), relaunch verified: origin card
    "Kota Bogor — Jawa Barat" shows with no stuck search field.

## Known Phase 1 gaps (honest)

- KPI-1 (<3 min with 3 human testers) not yet run — needs people, not code.
- KPI-2 checklist (force-stop + airplane): **passed on emulator**
  (see verification evidence above).
- FR-16 duplicate warning, FR-15 upgrade, FR-17 dedicated refresh button
  beyond the detail-screen weather refresh: Phase 2.
- `vehicle_profile` table exists; its UI lands with FR-07 in Phase 2.

## Phase 1 exit gate status

- [x] FR-01…FR-06, FR-08a, FR-09…FR-14 implemented
- [x] `testDebugUnitTest` green; `assembleDebug` green
- [ ] KPI-1 (3 testers < 180 s median) — not runnable solo
- [x] KPI-2 full device checklist — airplane-mode + force-stop run on emulator, identical persisted values offline

Next: Phase 2 (FR-07 fuel estimate + vehicle UI, FR-08b Nominatim,
FR-15…FR-17), then KPI-3/KPI-4.
