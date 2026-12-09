# BandingJalan — Phase 2 Implementation Record

Scope per PRD §5.2: FR-07 (fuel estimate from vehicle profile), FR-08b
(Nominatim named-place lookup), FR-15 (manual candidate upgrade),
FR-16 (duplicate awareness), FR-17 (weather refresh — implemented in
Phase 1, re-verified here). Exit criteria: KPI-3 (API relevance) and
KPI-4 (90-second rubric demo).

## What was built

| FR | Implementation |
|---|---|
| FR-07 fuel estimate | `HomeRepository.saveVehicle/observeVehicle` (single-row `vehicle_profile`, clear+upsert) + Home "Profil kendaraan" form. `CandidateRepository.insertFuelEstimate` inserts one editable `Bensin (perkiraan)` budget line = distance ÷ km/L × Rp/L, half-up rounded to Rp1.000 (`Scoring.fuelEstimate`, unit-tested). Never auto-inserted; button disabled with explanation when profile or distance is missing. |
| FR-08b Nominatim | `NominatimApi` (jsonv2, limit 5, `accept-language=id`, dedicated `User-Agent: BandingJalan/1.0 (student project)`, 10 s connect / 12 s read). Pick-result flow: name/address/coords/type saved (`PlaceEntity` source `NOMINATIM`), category auto-mapped by `Scoring.nominatimTag` (museum→`museum/budaya`, theme_park/zoo→`wahana`, park/peak/waterfall→`alam`, mall/market→`belanja`, restaurant→`kuliner`, else raw type) and editable; organizer-entered cost flows into the candidate total. Empty result and network error are distinct messages. |
| FR-15 upgrade | `CandidateDao.updateAttachedCoords` updates only lat/lng/admin1/source; then existing enrichment adds distance + weather. Name, tags, crowd, budget lines, and places are preserved (proven on device, below). Section renders only for coordinate-less candidates. |
| FR-16 duplicates | `Scoring.hasDuplicateName` (trim + case-insensitive). Adding a candidate (search/preset/manual) or place with an existing name shows a warn-not-block dialog ("Tetap tambah" / "Batal"). |
| FR-17 refresh | Phase 1 behavior re-verified: "Segarkan cuaca" replaces snapshots by date and updates `fetched_at`; failures keep the old snapshot. |

No schema migration was needed: `vehicle_profile` and
`PlaceEntity.source = NOMINATIM` already existed in schema v1.

## Verification evidence (2026-12-09)

- `./gradlew testDebugUnitTest assembleDebug assembleDebugAndroidTest`
  — **BUILD SUCCESSFUL** (42 s). Unit tests: ExampleUnitTest 1 +
  MapperAndPresetTest 7 + ScoringTest 16 = **24 tests, 0 failures**
  (new: fuel formula incl. Rp103.000 exact case and half-up rounding,
  null prerequisites, `nominatimTag` mappings, duplicate-name matching,
  Nominatim DTO→entity mapping incl. bad-coordinate rejection).
  APK 10.28 MB, project-local caches/keystore unchanged.
- `./gradlew connectedDebugAndroidTest` (API 35 emulator) —
  **BUILD SUCCESSFUL, 5/5 tests pass**: Phase 1's 3 plus 2 new
  `RoomPhase2Test` (attach-coords preserves name/tags/crowd/budget/
  place while setting coords+source; fuel insert = Rp103.000 for
  123,6 km @ 12 km/L × Rp10.000/L, exactly one editable row).
- KPI-3 live spike with the app's exact Nominatim parameters:
  **named places 10/10 correct entity at #1** (Farmhouse Lembang,
  Tangkuban Parahu, Kebun Raya Bogor, Dusun Bambu Lembang, Museum
  Angkut Batu, Keraton Yogyakarta, Taman Safari Cisarua, Curug
  Cimahi, Floating Market Lembang, Gedung Sate). Destinations list
  unchanged from Phase 1: **8/10 strict** (Yogyakarta→"DI Yogyakarta",
  Malang→"Kabupaten Malang" at #1 — correct entities, different
  labels). Combined KPI-3 reading: places pass 10/10; destinations
  pass by entity-in-top-3 (10/10 usable) but only 8/10 against the
  TestPlan's literal expected strings.
- Full device walkthrough (fresh install, ADB-driven, API 35):
  1. Home: saved vehicle profile 12 km/L, Rp10.000/L → card shows
     "Konsumsi 12.0 km/L • bensin Rp10.000/L".
  2. Home origin: live search → "Kota Bogor — Jawa Barat — Indonesia"
     saved.
  3. Group "KeluargaSabtu" (4 orang, Rp800.000, tag kuliner); preset
     "Kota Bandung" added → enrichment computed **123,6 km • 1 j 33 mnt
     (tanpa macet)** from Bogor automatically.
  4. **FR-16 candidate:** tapping the Bandung preset again →
     dialog "Destinasi sudah ada …" → Batal (no copy created).
  5. **FR-07:** "Hitung perkiraan bensin" tap → editable line
     "Bensin (perkiraan) 1 × Rp103.000" inserted; total updates.
  6. **FR-08b:** Nominatim search "Farmhouse Lembang" → live results
     (park + theme_park variants with full addresses); picked #1 →
     banner + category auto-set to *alam*; cost Rp25.000 →
     place listed as "alam • Rp25.000 • NOMINATIM" with address;
     total Rp103.000 + Rp25.000 = **Rp128.000**.
  7. **FR-16 place:** re-adding "Farmhouse Lembang" → dialog
     "Tempat sudah ada …" → Batal.
  8. **FR-17:** "Segarkan cuaca" → "Cuaca diperbarui."; fetched-at
     advanced 22:05 → 22:09.
  9. **FR-15:** manual candidate "CibodasManual" (distance "—",
     fuel button explains "Jarak belum tersedia…") + budget line
     "Tiket Rp50.000" → upgrade search "Cibodas" → attached
     Kabupaten Cianjur result → coords −7,26980/107,04560,
     **141,0 km • 2 j 5 mnt (tanpa macet)**, live weather, name
     kept, Tiket line and Rp50.000 total intact.
  10. Compare sanity: Bandung Rp128.000 "Sesuai (sisa Rp672.000)",
      CibodasManual Rp50.000 "Sesuai (sisa Rp750.000)".

## KPI-4 — 90-second demo runbook

Segment budgets per TestPlan §KPI-4, mapped to the paths verified
above. Presenter script (declare any seeding beforehand; TestPlan
allows pre-seeding the home origin only):

| Time | Segment | Working path |
|---|---|---|
| 0–15 s | Home city + create group (4 orang, Rp800.000) | Home origin search (live) → "Trip baru" → fill name/people/budget → Simpan |
| 15–35 s | Search + add Bandung | Setup destination search (Open-Meteo) → tap result; OSRM distance + weather appear on the card. (Preset "Tambah" is the fast fallback and was used in verification.) |
| 35–55 s | Budget lines + crowd on Bandung | Detail: add "Bensin (perkiraan)" via one tap if vehicle profile was set at Home (profile form also lives on Home — set it during segment 1 if time allows), else type a line manually; tap crowd chip |
| 55–70 s | Compare → pick winner + date | "Bandingkan (2)" → scoreboard (total/status, distance, fit, crowd) → "Pilih ini" → date → "Simpan pilihan" |
| 70–80 s | Named-place lookup | Back in winner detail: search "Farmhouse Lembang" → pick result → cost → "Tambah tempat"; total updates |
| 80–90 s | Airplane mode → reopen itinerary | Toggle airplane mode → open Itinerary → label: offline-safe (Room + fetched-at shown) |

Honest status: every step above was executed on the emulator via
ADB taps (untimed). The **timed stopwatch rehearsal by the human
presenter is still pending** — do not claim KPI-4 passed until that
run is done. KPI-1 (<3 min with 3 human testers) likewise still
needs people, unchanged from Phase 1.

## Phase 2 exit gate status

- [x] FR-07, FR-08b, FR-15, FR-16 implemented; FR-17 re-verified
- [x] `testDebugUnitTest` (24) + `connectedDebugAndroidTest` (5) green
- [x] KPI-3 evidence: places 10/10 at #1; destinations 8/10 strict (10/10 by entity)
- [ ] KPI-4 — steps verified untimed; human stopwatch rehearsal pending
- [ ] KPI-1 — needs 3 human testers (carried over)

Next: human rehearsals (KPI-1, KPI-4), then Phase 3 only if time
allows — parked potentials C (bounded Nominatim category discovery)
and D (Overpass POIs) remain unimplemented by design; they must
never block the core loop above.
