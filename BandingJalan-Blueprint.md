# BandingJalan — Product Blueprint

> Mobile Programming final project (Android). Requirements: **SQLite + API**.
> Exploration constraint chosen by user: genuinely useful to real users,
> medium integrated scope, multiple potentials iterated in parallel.

## 1. Concept (one line)

Compare 2–3 weekend destinations for family/friends and decide in minutes —
by **total budget fit, distance from home, activity fit for companions, and
expected crowd level** — then save the chosen plan offline.

**Working name:** BandingJalan
**Primary user:** Student living at home (commuter), classes/study groups,
informal family trip organizer ("a bit of everything" role).
**Core loop:** Search destination (API) → compare criteria → save itinerary
(SQLite, offline) → go on the trip.

Rejected earlier directions (kept for the record): ArsipKu vault
(records/files, felt forced — API was decorative, capture was homework),
generic to-do/notes/expense clones, two-sided marketplaces (empty-demo risk).

## 2. Decision scoreboard (from user-selected criteria)

| Criterion | How v1 computes it | Source |
|---|---|---|
| Total budget fit | Sum of user-entered budget lines (transport, food, tickets, parking) × people vs. group budget | SQLite |
| Distance from home | Route km + driving duration from saved home origin to candidate | OSRM API |
| Activity fit | Destination/place tags (alam, kuliner, belanja, family-friendly) matched against companion preferences | SQLite (user-set) |
| Crowd & traffic worry | User-rated expected weekend crowd level (1–5), always labelled as user's estimate | SQLite (user-set) |

Weather (Open-Meteo forecast) is shown as a context card on each candidate —
informative, **not** a scored criterion (user did not select rain risk).

Honesty rule: no live traffic/crowd claims; no free API provides them
reliably for Indonesian destinations.

## 3. Layers / scope

### Layer 1 — Core (guaranteed buildable)
- Set home origin once (city search → stored coordinates).
- Create a trip group: name, people count, total budget, activity preferences.
- Add 2–3 destination candidates (Open-Meteo geocoding search).
- For each candidate: OSRM distance/duration from home, weather snapshot
  card, budget lines, activity tags, expected-crowd rating.
- Side-by-side comparison view of the 4 criteria → choose winner →
  save decision + itinerary in SQLite.
- Saved comparisons/plans open offline; weather card shows its
  "fetched at" timestamp (stale-data honesty).

### Layer 2 — Places (A+B locked)
- **A. Manual itinerary:** user adds places with category + estimated cost.
- **B. Named-place lookup:** Nominatim search by specific place name
  (verified: "Farmhouse Lembang", "Tangkuban Perahu" return coordinates,
  address, category/type). User picks the correct result; saved to SQLite.
- Places attach to a candidate; their estimated costs feed the budget total.

### Parked / staged potentials (keep in mind, do not block core)
- **C. Bounded category discovery:** Nominatim with viewbox around candidate
  coordinates (`bounded=1`) for "museum"/"kafe" queries. Generic unbounded
  queries failed the spike ("tempat wisata di Bandung" → `[]`;
  "museum di Bandung" → irrelevant Yogyakarta result). Spike again only
  after Layer 1+2(A/B) work.
- **D. Overpass nearby POIs:** radius/category search around coordinates.
  Most powerful, most fragile (query complexity, usage policy). Stretch only.

## 4. API spike results (2026-12-09, real calls)

- **Open-Meteo geocoding** ✅ — "Bandung" → `Kota Bandung`, Jawa Barat,
  lat -6.92222, lon 107.60694, timezone Asia/Jakarta.
- **Open-Meteo forecast** ✅ — daily temp min/max, precipitation
  probability, weather_code for Bandung coordinates.
- **OSRM routing** ✅ — Bogor (-6.597, 106.806) → Puncak (-6.705, 106.961):
  28,351 m, duration 1,521 s (~25 min, no-traffic baseline).
- **Nominatim specific names** ✅ — Farmhouse Lembang (tourism/theme_park,
  full address), Tangkuban Parahu (natural peak).
- **Nominatim generic categories** ❌ — see C above.

Bases: `geocoding-api.open-meteo.com/v1/search`,
`api.open-meteo.com/v1/forecast`, `router.project-osrm.org/route/v1/driving`,
`nominatim.openstreetmap.org/search` (requires descriptive User-Agent;
respect usage policy — classroom-scale use, cache results in SQLite).

## 5. SQLite schema (draft)

- `home_origin(id, name, lat, lng)` — single row
- `trip_group(id, name, people_count, total_budget, activity_tags, created_at)`
- `candidate(id, group_id, name, lat, lng, distance_m, duration_s,
  activity_tags, expected_crowd, notes)`
- `place(id, candidate_id, name, category, address, lat, lng, est_cost,
  source[manual|nominatim], notes)`
- `budget_item(id, candidate_id, label, est_cost, qty)`
- `weather_snapshot(id, candidate_id, date, temp_min, temp_max,
  precip_prob, weather_code, fetched_at)`
- `decision(id, group_id, chosen_candidate_id, planned_date, created_at)`

## 6. Screens (draft)

1. Home / Trip list — saved comparisons, "Minggu ini ke mana?" entry point
2. Trip setup — group (people, budget, activities), home origin
3. Add candidate — destination search (API), auto distance + weather card
4. Candidate detail — budget lines, tags, crowd rating, places list
5. Compare — 4-criteria side-by-side scoreboard, choose winner
6. Itinerary — chosen plan, places + costs, offline view

## 7. Demo script (~90 seconds)

1. Set home city once.
2. Create group: 4 people, Rp800k budget, kuliner + alam.
3. Add Bogor vs Bandung (API search) → cards show OSRM distance/duration
   and weather snapshot.
4. Fill budget lines + crowd rating → compare scoreboard → pick winner.
5. Add a named place via Nominatim lookup → cost joins the total.
6. Airplane mode → reopen saved plan offline (weather labelled with
   fetched-at time).

## 8. Risks & cheapest tests

| Risk | Test |
|---|---|
| Users don't actually compare trips | Reconstruct last real group outing: was there an A-vs-B moment? |
| Manual budget estimates feel untrustworthy | Show ranges/totals labelled "perkiraanmu", never false precision |
| Nominatim named search is hit-or-miss | Already spiked ✅ for famous places; manual entry (A) is the floor |
| Crowd rating subjectivity | Label as user estimate; optional heuristic note only |
| API usage policies (Nominatim/OSRM demo) | Cache aggressively in SQLite; classroom scale; descriptive UA |

## 9. Open decisions

- **Stack:** project folder is currently empty. Kotlin + Jetpack Compose is
  the modern default; Java + XML Views matches many course syllabi.
  SQLite via Room vs raw `SQLiteOpenHelper` depends on what the course
  taught / rubric expects.
- Re-adding rain-risk scoring (weather is context-only in v1).
- OSRM duration display wording ("tanpa macet" baseline).

## 10. Build order (proposed)

1. Scaffold project (stack per §9 decision) + Retrofit clients (Open-Meteo, OSRM)
2. SQLite layer (schema above) + trip group/candidate CRUD
3. Comparison scoreboard + decision save
4. Places: manual (A) → Nominatim named lookup (B)
5. Offline polish: cached weather timestamps, empty states
6. Staged spikes if time: C (bounded discovery), D (Overpass)
