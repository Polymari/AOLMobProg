# BandingJalan — Product Requirements Document

| Field | Value |
|---|---|
| Product | BandingJalan (Android) |
| Document | PRD v2 — production-grade rewrite of approved baseline v1 |
| Status | Approved baseline; open questions in §6 must be closed before final demo |
| Type | Mobile Programming final project — requirements: **SQLite + API** |
| Stack | Android Studio default Empty Activity: Kotlin, Jetpack Compose, Material 3, Room (SQLite), Retrofit |
| Team | Solo developer |
| Deadline | **TBD** — not specified; milestone plan in §9 is relative, not calendared |
| Companion docs | `BandingJalan-Blueprint.md` · `BandingJalan-TechSpec.md` · `BandingJalan-TestPlan.md` |

**How to read this document.** §1 is the one-page summary for decision
makers. §2 is the buildable contract: every behavior a developer must
implement appears as a numbered requirement (`FR-*`) with acceptance
criteria. §3 states that there is no AI system and how external APIs are
evaluated. §4 fixes architecture, integrations, data, and quality bars
(`NFR-*`). §5 covers risks, sequencing, and exit gates. Appendices hold
the glossary, the data-provenance rule, and traceability from success
metrics to tests. Where detail is already specified elsewhere, this PRD
states the requirement and links the owning document instead of
duplicating it.

---

## 1. Executive Summary

### 1.1 Problem statement

A student who lives at home and informally organizes weekend trips for
family or friends must currently assemble one decision from many places:
chat threads for opinions, maps for distance, a weather app, and mental
arithmetic for cost. Budget, travel distance, companion preferences, and
weekend crowd/congestion risk are judged separately, under time pressure,
with no saved record of what was decided or why. The cost of getting it
wrong is concrete: overspend, a destination that mismatches the group, or
hours lost to searching and re-deciding.

### 1.2 Proposed solution

BandingJalan is an offline-first Android app for one job: **compare 2–3
candidate weekend destinations for a specific group, decide in under
three minutes, and keep the chosen plan on the device.** The organizer
sets a home origin, group size, total budget, and activity preferences
once; adds candidates by API search, curated preset, or manual fallback;
enriches each with budget lines, places, tags, and a crowd estimate; and
views them side-by-side on the four criteria that actually decide these
trips — **budget fit, distance from home, activity fit, crowd worry**.
The winner choice is saved as an itinerary that remains fully usable
without connectivity.

### 1.3 Goals and success criteria (release gates)

| ID | Criterion | Measurable definition | Owner doc |
|---|---|---|---|
| KPI-1 | Decision in < 3 minutes | Median of 3 first-time persona-matched testers ≤ 180 s from cold start (home unset) to saved winner, ≤ 1 assist each | TestPlan KPI-1 |
| KPI-2 | Offline survival 100% | 100% of saved entities intact after force-stop + airplane mode; stale weather timestamped | TestPlan KPI-2 |
| KPI-3 | API relevance ≥ 90% | ≥ 9/10 destinations and ≥ 9/10 named places return the correct entity in top 3 results | TestPlan KPI-3 |
| KPI-4 | 90-second rubric demo | Scripted demo (TestPlan runbook) completes ≤ 90 s showing API, SQLite, comparison, decision, offline reopen | TestPlan KPI-4 |

### 1.4 Product principles

1. **Honest data.** A value is shown as live/API-sourced only if it is;
   user estimates are labelled as estimates; missing data renders "—",
   never zero or a fabricated default.
2. **Offline-first.** Anything saved must remain viewable and editable
   without network. APIs enrich; Room (SQLite) is the source of truth.
3. **Decision support, not automation.** The app computes and displays
   criteria; the human picks the winner. No composite score in v1.
4. **Five-second capture.** Adding a candidate, place, or budget line
   must never require a long form — capture friction is what kills
   planning tools.
5. **Examiner-visible requirements.** SQLite (Room entities/DAOs) and
   API calls (Retrofit interfaces) must be findable in code and demo in
   under a minute.

---

## 2. User Experience & Functionality

### 2.1 Personas

**Primary — Trip organizer (family/friends first).** A university student
living at home and commuting to campus, active in classes/study groups,
and the household's informal organizer. Plans day trips or one-night
trips for a group of **3–6 people** (family or friends), is budget-
sensitive, departs from the home city, and plans on a phone, often
minutes before asking the group. Success for this persona = a defensible
pick, fast, with the plan saved.

**Secondary — Trip companion.** Receives the organizer's chosen plan
verbally or via screenshot in v1 (view-only, no account, no sync).
Companions do not create or edit trips in v1.

**Explicitly out of scope as primary users:** solo backpackers, travel
agents, tour operators, and the general public browsing destinations.

### 2.2 Jobs to be done

- *When* the group wants a weekend trip but destinations disagree, *I want*
  a side-by-side comparison on budget, distance, fit, and crowd *so that*
  we decide once, quickly, and stop re-arguing in chat.
- *When* I am about to spend money, *I want* the estimated total next to
  our budget *so that* I don't discover overspend on the day.
- *When* connectivity drops (en route, at the venue), *I want* the saved
  plan still openable *so that* the trip doesn't depend on signal.

### 2.3 Core scenario (golden path)

> Saturday morning. Family: “Jalan yuk, budget Rp800 ribu, jangan jauh-
> jauh.” Organizer opens BandingJalan, creates group “Keluarga — Sabtu”
> (4 people, Rp800.000, tags: kuliner, alam), taps presets **Bogor** and
> **Bandung**, adds fuel + ticket budget lines on each, rates weekend
> crowd, attaches *Farmhouse Lembang* to Bandung by name lookup, opens
> Compare, picks the winner, saves the date. On the road, in airplane
> mode, the itinerary still opens.

### 2.4 User journeys & flows

**F-1 First run / home origin.** Home shows an explicit empty state with
one primary action (“Set home city”) → destination search (FR-03) →
pick → saved. Until set, distance-dependent UI shows “set home first”
rather than failing silently.

**F-2 Create comparison.** Home → New trip → Setup (people, budget,
tags) → Add candidates (search, preset, or manual fallback, FR-04) →
each candidate auto-enriches (FR-05) → organizer adds/enriches details
on Candidate detail (FR-06…FR-09) → Compare (FR-10) → choose winner +
planned date → Itinerary (FR-11). Mid-flow exit is safe: everything is
persisted per step, no wizard lock-in.

**F-3 Add a place.** From Candidate detail: manual entry always
available (FR-08a); named lookup searches, lists top results
(name, address, type), user picks one, app saves it with an editable
estimated cost field (FR-08b).

**F-4 Offline use.** Any saved screen renders from Room with network
down; API-dependent actions (new search, refresh weather/route) show a
retryable error and leave saved data untouched (FR-12).

**F-5 Edit/correct.** Every user-entered field (budget lines, tags,
crowd, place costs, vehicle profile) is editable and deletable after
creation; derived values recompute immediately (FR-13).

### 2.5 Functional requirements

Priority key: **M**ust (v1 submission gate), **S**hould (v1 if time),
**C**ould (post-v1). Acceptance criteria are the *Done* definition;
test evidence follows `BandingJalan-TestPlan.md`.

| ID | Requirement | Pri | Acceptance criteria (summary) |
|---|---|---|---|
| FR-01 | **Home origin.** Organizer can search and save one home city (name, region, lat/lng); it persists across restarts and can be changed. | M | Search → pick → saved; relaunch shows same origin; changing origin recomputes distances on next candidate refresh |
| FR-02 | **Trip group.** Create/edit group: name, people count (≥1), total budget (IDR > 0), activity preferences from fixed tag set {alam, kuliner, belanja, family-friendly, museum/budaya, wahana}. | M | Invalid values (0 people, ≤0 budget) blocked with inline errors; group persists offline |
| FR-03 | **Destination search.** Retrofit geocoding search (`language=id`) lists name + admin region + country; user picks a result to create a candidate. | M | Empty query = no call; no-result and offline states are distinct, retryable messages |
| FR-04 | **Three candidate creation modes.** (a) API search shell, (b) curated preset tap-to-add, (c) manual name-only fallback. All modes produce the same editable candidate thereafter. | M | Preset/manual candidates carry `source` = PRESET/MANUAL; manual candidate has null coords/distance/weather and UI shows "—", never 0 |
| FR-05 | **Auto-enrichment.** On creation with coordinates: OSRM distance/duration from home origin + 4-day weather snapshot are fetched and stored with `fetched_at`; duration labelled "tanpa macet". | M | Values persist offline; refresh action exists; failure leaves candidate usable with "—" and a retry affordance |
| FR-06 | **Budget lines.** CRUD lines (label, est. cost IDR, qty) per candidate; candidate total = Σ(cost×qty) + Σ(place costs). | M | Add/edit/delete update totals and Compare immediately; cost 0 allowed only for explicitly free items entered as 0 |
| FR-07 | **Fuel estimate.** If vehicle profile (km/L, Rp/L) is set and distance exists, one tap inserts an editable "Bensin (perkiraan)" line = distance ÷ km/L × Rp/L, rounded to nearest Rp1.000. | M | Never auto-inserted; disabled with explanation when prerequisites missing; formula unit-tested |
| FR-08 | **Places.** (a) Manual: name, category, est. cost. (b) Named lookup: Nominatim search by specific name; user picks result; address/coords/type saved. | M | Manual always available offline; lookup empty/error states distinct; place cost flows into candidate total |
| FR-09 | **Tags + crowd.** Candidate activity tags from FR-02 set; expected weekend crowd 1–5 with label "perkiraanmu" and plain-language level names. | M | Crowd never rendered as live data; unset crowd shows "belum dinilai" |
| FR-10 | **Compare.** Side-by-side table per group: budget status (total, sisa/melebihi, ratio bar), distance/duration, activity-fit %, crowd level. User picks winner + planned date. | M | All candidates render all rows ("—" where missing); picking persists a decision row |
| FR-11 | **Itinerary.** Winner summary: group, date, candidate, totals, places with costs, distance/duration, weather snapshot time. Fully readable offline. | M | Passes KPI-2 checklist in airplane mode |
| FR-12 | **Offline & error behavior.** Saved data viewable/editable offline; network actions fail gracefully with retry; no crash/corruption on timeout, HTTP error, empty result, or no-route. | M | Airplane-mode test (KPI-2) green; error matrix in §4.5 passes |
| FR-13 | **Edit/delete integrity.** Editing any input recomputes derived values; deleting a group cascades to candidates, places, budgets, snapshots, decision. | M | Cascade verified by Room test; no orphan rows |
| FR-14 | **Starter presets.** ~12 destinations (name/region/coords/tags only) ship as suggestions; no costs, crowd, or distances prefilled. | M | Tapping a preset creates a normal editable candidate; preset list itself is replaceable data, not code paths |
| FR-15 | **Manual candidate upgrade.** Search within Candidate detail attaches geocoded coords + enrichment to an existing manual candidate without losing entered lines/places/tags. | S | Existing data intact post-upgrade; distance/weather populate |
| FR-16 | **Duplicate awareness.** When adding a candidate/place whose name already exists in the group/candidate, warn (not silently block) before saving a second copy. | S | Warning shown; user can proceed or cancel |
| FR-17 | **Weather refresh.** Manual refresh of a candidate's snapshot; UI shows age ("diperbarui …"). | S | Refresh replaces snapshots by date; failure keeps old snapshot + timestamp |

### 2.6 Business rules (computed values — no hand-waving)

- **Candidate total** = Σ budget_item(est_cost × qty) + Σ place(est_cost).
- **Budget status:** total ≤ group budget → "Sesuai (sisa RpX)"; else
  "Melebihi RpX". Ratio bar = total/budget capped at 1.0.
- **Activity fit %** = |group tags ∩ (candidate tags ∪ place categories)|
  ÷ |group tags| × 100; undefined ("—") when group has no tags.
- **Fuel estimate** = (distance_km ÷ consumption_kmpl) × fuel_price,
  rounded to nearest Rp1.000; requires distance + vehicle profile.
- **Distance/duration** always OSRM driving baseline, suffixed
  "tanpa macet"; neither value is ever traffic-adjusted in v1.
- **Weather** is display context only; it never affects fit, totals, or
  any ranking in v1.
- **No composite score / no auto-winner in v1.** Criteria are shown;
  the organizer decides. (Prevents false precision from user estimates.)

### 2.7 UX requirements

- Language: Bahasa Indonesia UI (id-ID number/currency formatting);
  API queries use `language=id` where supported.
- Every icon-only control has a content description; touch targets
  ≥ 48 dp (Material default); key flows remain usable at 200% font
  scale and on small portrait phones (see NFR-06).
- Loading states within ~300 ms of any API action (spinner/skeleton);
  primary actions never block on network for already-saved data.
- Empty states are instructions, not blanks: e.g. no candidates →
  “Tambah destinasi pertama” with Search/Preset/Manual choices.

### 2.8 Non-goals (explicit)

- **No live traffic or crowd data** — no traffic APIs, no “popular
  times”; crowd is a labelled user estimate only.
- **No accounts, sync, sharing backend, or companion editing** in v1.
- **No in-app maps/navigation rendering** in v1 — OSRM numbers only.
- **No solo-backpacker mode, public feed, reviews, or booking.**
- **Parked potentials (kept in mind, gated):** C — bounded category
  discovery around coordinates; D — Overpass nearby-POI discovery.
  Neither may block the v1 gate; each needs its own relevance spike.
- **Weather is not a scored criterion** in v1 (context card only).

---

## 3. AI System Requirements

**Not applicable.** BandingJalan v1 contains no AI/ML feature: no model
inference, recommendations engine, OCR, or generative content. All
“intelligence” is deterministic arithmetic defined in §2.6.

### 3.1 External tool requirements (APIs)

| Tool | Purpose | Key/auth | Failure impact |
|---|---|---|---|
| Open-Meteo Geocoding | Destination/home search (FR-01/03/04) | None | Manual fallback remains |
| Open-Meteo Forecast | Weather snapshot card (FR-05) | None | Card shows "—" + retry |
| OSRM public router | Distance/duration (FR-05) | None | "—" + retry; manual entry unaffected |
| Nominatim | Named-place lookup (FR-08b) | None; descriptive User-Agent required | Manual place entry unaffected |

### 3.2 Evaluation strategy (for the tools above)

API quality is evaluated, not assumed: KPI-3 runs fixed lists
(10 destinations, 10 named places; pass = correct entity in top 3;
gate ≥ 9/10 each — lists and protocol in `BandingJalan-TestPlan.md`).
Measured spike baseline (2026-12-09): Bandung geocoded correctly;
Bogor→Puncak routed (28.4 km, ~25 min); named places (Farmhouse
Lembang, Tangkuban Parahu) resolved; **generic category queries failed**
(empty/irrelevant) — which is why discovery-by-category is parked
potential C/D material, not a v1 promise.

---

## 4. Technical Specifications

Detailed contracts live in `BandingJalan-TechSpec.md` (versions, schema,
DTOs, navigation). This section states the binding requirements a
reviewer can verify without opening code.

### 4.1 Architecture

Single-activity Jetpack Compose app (Android Studio Empty Activity
template): Compose screens → ViewModels (`StateFlow<UiState>`) →
Repositories → Room DAOs (source of truth) and Retrofit clients
(DTO → entity mapping inside repositories only). Offline-first rule:
saved screens render from Room; network results are persisted (with
timestamps) before they are presented as saved fact.

### 4.2 Data model (SQLite via Room)

Entities: `home_origin`, `vehicle_profile`, `trip_group`, `candidate`
(source API/PRESET/MANUAL; coords/distance/duration nullable),
`place`, `budget_item`, `weather_snapshot` (unique per candidate+date),
`decision`. Cascade deletes group → children. Full field list, DAO
surface, and migration policy: TechSpec §4.

### 4.3 Integration points

REST/GET only, HTTPS only, no keys, no backend:

- Geocoding: `geocoding-api.open-meteo.com/v1/search`
- Forecast: `api.open-meteo.com/v1/forecast` (daily temp, precip
  probability, weather_code; `timezone=Asia/Jakarta`, 4 days)
- Routing: `router.project-osrm.org/route/v1/driving/{lng,lat;lng,lat}`
- Places: `nominatim.openstreetmap.org/search` with
  `User-Agent: BandingJalan/1.0 …` interceptor; results cached on save.

### 4.4 Security & privacy

- Permissions: `INTERNET` only. **No location permission** — home city
  is typed, never GPS-sampled; coordinates stored are city-level.
- Data leaving the device: only search strings/coordinates needed for
  the four lookups above. No accounts, analytics beacons, or ads.
- No secrets in the repository (public endpoints only).
- Uninstall deletes all local data; in-app group deletion cascades (FR-13).

### 4.5 Error-handling matrix (required behavior)

| Condition | Required behavior |
|---|---|
| No network / timeout (≤ ~12 s) | Retryable error on the triggering action; saved data fully usable |
| HTTP 4xx/5xx/429 | Same as above; no partial writes |
| Empty search results | "Tidak ditemukan — coba nama lain"; manual fallback offered |
| OSRM no route / missing coords | Distance/duration "—"; candidate remains editable/comparable |
| Nominatim empty for a name | Manual place entry offered as the path forward |
| Corrupt/partial JSON | DTO mapping fails safe; nothing half-saved (repository transaction) |

### 4.6 Non-functional requirements

| ID | Requirement | How verified |
|---|---|---|
| NFR-01 | Cold start to interactive Home ≤ 2 s on API 35 emulator (dev machine class) | Manual timing ×5, median |
| NFR-02 | Any API action shows loading ≤ 300 ms and resolves/errors ≤ 12 s | Airplane/slow-network checks |
| NFR-03 | Zero crashes/data loss across KPI-2 force-stop + airplane-mode cycle | TestPlan KPI-2 checklist |
| NFR-04 | All API-derived values stored at fetch time; UI never unlabeled-stale | Code review + snapshot timestamp visible |
| NFR-05 | Compatibility: minSdk 24; verified on API 35 emulator (+ API 24–28 device if available) | TestPlan device matrix |
| NFR-06 | Accessibility basics: ≥48 dp targets, content descriptions, 200% font-scale pass on golden path, text contrast ≥ 4.5:1 | Manual a11y pass |
| NFR-07 | Currency stored as integer IDR (Long), formatted id-ID; no float money math | Unit tests |
| NFR-08 | Rubric visibility: Room entities/DAOs and Retrofit interfaces located by package naming (`data/db`, `data/api`) without hunting | Reviewer walkthrough ≤ 60 s |
| NFR-09 | No API keys, paid services, or backend dependencies anywhere in the build | Gradle/code inspection |

### 4.7 Constraints (confirmed, non-negotiable)

Solo development · Android Studio default stack (Kotlin + Compose +
Material 3; Room 2.6.1 / Retrofit 2.11.0 baseline per TechSpec §1,
wizard-recorded versions supersede pins) · SQLite and API usage visibly
demonstrated · medium integrated scope · Deadline **TBD** (§6).

---

## 5. Risks & Roadmap

### 5.1 Risks and mitigations

| Risk | Impact | Mitigation (already in design) |
|---|---|---|
| Users don't actually compare A-vs-B trips | Product unused | Golden-path test KPI-1 with real persona testers before demo |
| Nominatim misses small/obscure places | Lookup feels broken | Manual entry is the floor (FR-08a); lookup is additive |
| Public OSRM/Nominatim rate limits or downtime | Demo-day failure | Cache everything in Room; demo's offline segment needs no network; graceful errors (FR-12) |
| Geocoding ambiguity (multiple “Bandung”) | Wrong candidate coordinates | User-pick list shows admin region; upgrade path FR-15 |
| Manual estimates feel untrustworthy | Comparison ignored | Totals labelled estimates; ranges/remaining shown, no false precision; no composite score |
| Scope creep from parked C/D | Missed deadline | C/D gated behind named spikes after v1 gate (§5.2) |
| Rubric expects raw `SQLiteOpenHelper` instead of Room | Grading risk | Room **is** SQLite; keep a README mapping (entity↔table, DAO↔query) for the examiner — confirm in §6 if rubric is literal |

### 5.2 Phased rollout (relative — attach dates when deadline is known)

- **Phase 0 — Scaffold gate.** Default template builds + launches;
  record wizard versions in TechSpec §1. *Exit:* clean `assembleDebug`.
- **Phase 1 — Core (MVP).** FR-01…FR-06, FR-09…FR-13, FR-14:
  origin, groups, candidates (3 modes), enrichment, budgets, compare,
  decision, offline. *Exit:* KPI-1 + KPI-2 pass.
- **Phase 2 — Places & estimates (v1 submission).** FR-07, FR-08b,
  FR-15…FR-17 as time allows. *Exit:* KPI-3 + KPI-4 pass; demo runbook
  rehearsed ≤ 90 s.
- **Phase 3 — Parked potentials (only with spare time).** Spike C
  (bounded Nominatim discovery) → adopt only if relevance beats manual
  entry on the KPI-3 named-place list; spike D (Overpass) similarly.
  Neither enters scope by default.
- **v2.0 candidates (post-project):** itinerary export/share, optional
  weather scoring, companion view-only sharing.

### 5.3 Release gate for the final demo

All four KPIs green on the demo device/emulator, unit tests green
(`testDebugUnitTest`), airplane-mode segment rehearsed, and evidence
(screenshots/screen recording) captured per TestPlan. Any red KPI =
fix or explicitly descope the affected FR before demo day — no silent
carry-over.

---

## Appendix A — Glossary

- **Candidate:** a destination being compared (API shell, preset copy,
  or manual stub).
- **Trip group:** the decision unit — people, budget, preferences.
- **Shell:** API-derived identity of a candidate (name/region/coords).
- **Snapshot:** weather/routing values stored at fetch time.
- **Perkiraanmu:** UI label marking a value as the user's own estimate.
- **Potentials C/D:** parked discovery features (bounded search;
  Overpass POIs) — see §2.8.

## Appendix B — Data-provenance rule (summary)

Every compared field is exactly one of: **API-fetched** (geocoding,
OSRM, forecast, Nominatim), **user-entered** (costs, tags, crowd,
vehicle profile), or **computed** (totals, fit %, fuel estimate).
Unsupplied fields render "—"; costs/crowd are never prefilled or
inferred. Full matrix: TechSpec §8.

## Appendix C — Traceability (KPI → requirements → tests)

| KPI | Requirements | Test protocol |
|---|---|---|
| KPI-1 < 3 min | FR-01…FR-05, FR-10, FR-14 | TestPlan KPI-1 (3 testers, median) |
| KPI-2 offline 100% | FR-11…FR-13, NFR-03/04 | TestPlan KPI-2 checklist |
| KPI-3 relevance ≥ 90% | FR-03, FR-08b | TestPlan KPI-3 fixed lists |
| KPI-4 demo ≤ 90 s | FR-03, FR-07, FR-08b, FR-10, FR-11 | TestPlan KPI-4 runbook |

## Appendix D — References

`BandingJalan-Blueprint.md` (exploration record, API spike evidence,
rejected directions) · `BandingJalan-TechSpec.md` (versions, schema,
contracts, scoring) · `BandingJalan-TestPlan.md` (KPI protocols, demo
script, device matrix, defect severities).

---

## 6. Assumptions, decisions & open questions

**Assumptions.**
A1 Planning happens with connectivity; travel happens offline.
A2 Groups are 3–6 people, currency IDR, destinations in Indonesia.
A3 Organizer-entered estimates are acceptable decision inputs when
labelled as such. A4 Public free APIs remain available at classroom
scale for the demo window.

**Key decisions (locked).**
D1 Criteria = budget fit, distance, activity fit, crowd (user-picked);
weather context-only. D2 No composite score/auto-winner. D3 Room for
SQLite; Retrofit per-host clients. D4 Item data = potentials 1/2/3/5
(API shell + manual, presets, fuel estimate, manual fallback);
Google Places rejected (key/billing). D5 C/D parked behind spikes.

**Open questions (must close before demo; owner: developer).**
Q1 Exam/demo deadline date? (drives Phase 0–2 calendar)
Q2 Rubric literal about raw `SQLiteOpenHelper`, or is Room acceptable?
Q3 Final preset list (12) — confirm regions vs. testers' home city.
Q4 Demo device: emulator only, or physical device available?
Q5 Package name (`com.<campus>.bandingjalan`) per campus convention?
