# BandingJalan — Test Plan (details PRD §1 KPIs)

Baseline: `BandingJalan-PRD.md` (approved). How each KPI is proven,
with fixed data, scripts, and pass gates. Evidence is captured as
screenshots/screen-recordings in `docs/evidence/` (create when building).

## KPI-1 — Decision in < 3 minutes (usability timing)

- **Testers:** 3 people matching the primary persona (family/friends
  trip organizers), none of whom saw the app before.
- **Setup given:** "Plan a Saturday trip for 4 people, budget Rp800.000,
  they like kuliner and alam. Compare Bogor vs Bandung and pick a winner."
- **Procedure:** start timer at app open (home origin unset) → tester
  completes unaided → stop at saved decision. Observer logs assists
  (verbal hints) and wrong taps.
- **Pass:** median ≤ 180 s AND ≤ 1 assist per tester.
- **Fail action:** simplify the failing step (usually candidate add or
  budget entry) and retest with 1 fresh tester.

## KPI-2 — Offline survival 100%

- **Procedure:** create group + 2 candidates + ≥ 3 budget lines +
  ≥ 2 places + decision → force-stop app → enable airplane mode →
  relaunch → open Compare and Itinerary → reopen after killing from
  Recents again.
- **Checklist (all must match pre-test values):** group fields, candidate
  count/coords/distance/duration, budget totals, place list/costs,
  decision winner/date, weather card shows `fetched_at` timestamp.
- **Pass:** 100% of checklist items match; zero crashes.
- **Also verify:** adding a *new* API search in airplane mode shows the
  retryable error state and does not corrupt saved data.

## KPI-3 — API relevance test (fixed lists, top-3 rule)

Pass per item = correct entity appears in the first 3 results of a fresh
search from the app (or raw API call with identical params pre-build).
Overall pass ≥ 90% per list (≥ 9/10).

### Destinations (Open-Meteo geocoding, language=id)
1. Bandung → Kota Bandung, Jawa Barat
2. Bogor → Kota Bogor, Jawa Barat
3. Puncak → Puncak area, Jawa Barat (recognizable Bogor highland result)
4. Lembang → Lembang, Jawa Barat
5. Yogyakarta → Kota Yogyakarta, DI Yogyakarta
6. Malang → Kota Malang, Jawa Timur
7. Semarang → Kota Semarang, Jawa Tengah
8. Sentul → Sentul, Jawa Barat
9. Cibodas → Cibodas, Jawa Barat
10. Batu → Kota Batu, Jawa Timur

### Named places (Nominatim, specific-name queries)
1. Farmhouse Lembang
2. Tangkuban Perahu (OSM spelling "Tangkuban Parahu" counts as correct)
3. Kebun Raya Bogor
4. Dusun Bambu Lembang
5. Museum Angkut (Batu)
6. Keraton Yogyakarta
7. Taman Safari Indonesia (Cisarua)
8. Curug Cimahi
9. Floating Market Lembang
10. Gedung Sate (Bandung)

Baseline note: pre-build spike already verified #1–2 named places and
Bandung geocoding; generic category queries are **not** in this test
(they failed the spike and are parked potential C).

## KPI-4 — 90-second rubric demo (runbook)

Rehearse with a stopwatch; segment budgets:

| Time | Segment | Shows |
|---|---|---|
| 0–15 s | Set home city + create group (4 people, Rp800rb) | Setup, SQLite writes |
| 15–35 s | Search + add Bogor & Bandung | Retrofit geocoding, OSRM km/min |
| 35–55 s | Budget lines + crowd rating on one candidate | CRUD, totals |
| 55–70 s | Compare scoreboard → pick winner | 4 criteria, decision saved |
| 70–80 s | Named-place lookup adds a place | Nominatim + cost joins total |
| 80–90 s | Airplane mode → reopen itinerary | Offline survival, fetched-at label |

**Pass:** ≤ 90 s with no dead air; pre-seed nothing except home origin
if needed (declare any seeding before the demo).

## Automated & unit tests (minimum gate)

- Repository mapping: canned JSON fixtures (geocoding, forecast, OSRM,
  Nominatim) → entity assertions (MockWebServer or local fixtures).
- Room: in-memory DB tests for insert/query sums, cascade delete,
  snapshot REPLACE on same (candidate, date).
- Scoring: budget status boundaries (equal/over by Rp1), activity-fit %
  (empty tags, full match), currency formatting id-ID.
- Item-data potentials: preset tap creates an editable candidate with
  no prefilled costs/crowd; manual-only candidate renders "—" for
  distance/weather and survives KPI-2 offline checklist; fuel estimate
  = distance ÷ consumption × price (rounding Rp1.000) and inserts an
  *editable* line only on explicit button tap.
- UI smoke (Compose test or manual): create group → add candidate →
  compare renders both candidates.
- Gate: `./gradlew testDebugUnitTest` green before demo rehearsal.

## Device matrix

- Emulator: API 35, default phone profile (primary demo target).
- Physical device if available: one low-end/old Android (API 24–28)
  sanity pass for text scaling and small screens.
- Network: campus Wi-Fi, mobile data, airplane mode (per KPI-2/4).

## Defect severity for demo fixes

- **Blocker:** crash, data loss, API search returns nothing for test
  list items, comparison wrong totals → fix before demo.
- **Major:** confusing labels, stale weather not flagged → fix or
  script around it in the demo narration.
- **Minor:** spacing/copy → backlog only.
