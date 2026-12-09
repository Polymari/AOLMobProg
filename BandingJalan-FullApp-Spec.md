# BandingJalan — Full-App Design Spec (FA)

**Status:** Approved design baseline v1 (2026-12-09) · **Supersedes:** nothing — extends
`BandingJalan-PRD.md` (v2), `BandingJalan-TechSpec.md`, `BandingJalan-TestPlan.md`
**Source decisions:** brainstorming round 2026-12-09 (Approach A selected; branding
direction explicitly deferred — see §9)
**Builds on:** Phase 0 scaffold (`SCAFFOLD.md`), Phase 1 core (`PHASE1.md`), Phase 2 (`PHASE2.md`)

---

## 1. Executive summary

BandingJalan today is a working, offline-first MVP (FR-01…FR-17): compare weekend
destinations by budget, distance, activity fit, and crowd estimate; decide; save the
itinerary in SQLite (Room). It has no accounts, five utilitarian screens, and template
visuals.

This spec turns it into a **full-on app**: accounts with cloud sync (Supabase),
a complete page set (onboarding, auth, dashboard, explore, history, profile/settings,
shareable itinerary), a custom brand design system with animation — while keeping the
existing core (Room schema entities, APIs, scoring, repositories) intact and the app
fully functional offline.

**Approach A (selected): "Supabase shell, local-first core."** Room remains the source
of truth on-device. Supabase provides identity (Auth) and an additive cloud mirror
(Postgres) that syncs when the user is logged in and online. The rejected alternatives:
B — cloud-first (Postgres as truth; rewrites repositories, endangers the offline demo)
and C — auth-only, no sync (drops the sync requirement).

### 1.1 Goals and guardrails (binding)

| # | Decision | Consequence |
|---|---|---|
| G1 | Goals: impress grader **and** be real-usable | Auth/pages/design must be genuinely functional, not mockups |
| G2 | Backend: Supabase (Auth + Postgres) | No custom server; RLS-protected tables |
| G3 | Pages: onboarding+auth, dashboard, profile/settings, history, explore, share | §7 defines each |
| G4 | Design: custom brand + animations | Token system ships in FA-1; **brand values TBD in a later pass (§9)** |
| G5 | Keep Phase 1/2 core intact | No repository/API/scoring rewrites; all existing tests stay green |
| G6 | Cloud sync (full graph + preferences) | §5 sync protocol |
| G7 | Offline demo-safe | KPI-2 must re-pass after FA-3; Room paths unchanged when offline |
| G8 | Demo-safe login | Pre-created **demo account**; session persistence means demo day starts inside the app |

### 1.2 Non-goals

- No bottom-navigation shell (top-bar + back-stack retained, per direction).
- No final logo/dark-mode art in FA-1 (palette + type locked to E3 in §9; logo/dark values later).
- No dark-mode values in FA-1 (token roles defined; values land with branding).
- No realtime collaboration, multi-user trip sharing, or comments.
- No iOS/web clients. No push notifications.
- No change to FR-01…FR-17 behavior.

---

## 2. Decomposition and rollout

Three sub-projects, built in order; each ends shippable and demoable.

| Sub-project | Contents | Exit gate |
|---|---|---|
| **FA-1 — Brand shell + auth gate** | Design tokens (§9 structure), animated transitions, onboarding, login/register (email+password), session persistence, auth gate navigation, existing screens re-skinned | §10 FA-1 tests; manual: register → force-stop → still logged in; demo account sign-in works |
| **FA-2 — New pages** | Dashboard home, Explore, History, Profile/settings, Share itinerary | Device walkthrough of §7 flows; existing flows unchanged |
| **FA-3 — Cloud sync + Google sign-in** | Sync engine (§5), Google OAuth, sync status UI, demo-account cloud restore | **KPI-5** (§10); KPI-2 re-pass offline |

Implementation detail level increases per sub-project: this spec is normative for
FA-1/FA-2 behavior and for FA-3's protocol invariants; FA-3 gets a short implementation
plan addendum before coding (sync edge cases enumerated there, §5.6 open list).

---

## 3. Architecture

Single-activity Compose (existing). Additions, each behind a small interface:

```
UI (NavHost: authGraph | appGraph)
 └ ViewModels (existing + Auth, Dashboard, Explore, History, Profile, ShareVM-lite)
    ├ Existing repositories (unchanged contracts; + sync metadata writes, §5.2)
    ├ AuthRepository  → SupabaseAuthClient (interface; fake in tests)
    ├ SyncEngine      → RemoteDataSource (interface; Postgrest impl + fake in tests)
    └ SessionStore    → Supabase session (SDK-managed persistence)
Data: Room (source of truth, unchanged entities + §5.2 columns) ⇄ Postgres mirror (§4)
```

- **Supabase Android SDK:** `supabase-kt` (Auth + Postgrest modules), pinned to the
  latest stable 3.x at FA-1 build time (verify on Maven Central during scaffolding;
  record exact pin in `gradle/libs.versions.toml` + `SCAFFOLD`/FA notes). No other
  backend SDKs.
- **Google sign-in:** Android Credential Manager → Google ID token → Supabase
  `signInWithIdToken`. Requires a Google OAuth **web** client ID + SHA-1 registration
  (setup checklist §11).
- Session restore at cold start determines the start graph (brief splash/loading state
  while restoring — never flash the login gate for a logged-in user).

---

## 4. Cloud data model (Postgres)

Mirror of the Room graph, keyed by stable UUIDs (§5.2). All tables `user_id uuid NOT
NULL REFERENCES auth.users(id)`, Row Level Security enabled with one policy per table:
`auth.uid() = user_id` for SELECT/INSERT/UPDATE/DELETE. The anon key alone therefore
grants nothing.

| Table | Columns (beyond `user_id`, `updated_at timestamptz`) |
|---|---|
| `trip_groups` | `uuid` PK, name, people_count, total_budget, activity_tags |
| `candidates` | `uuid` PK, group_uuid FK, name, admin1, source, lat, lng, distance_m, duration_s, tags, expected_crowd, note |
| `places` | `uuid` PK, candidate_uuid FK, name, category, est_cost, source, address, lat, lng |
| `budget_items` | `uuid` PK, candidate_uuid FK, label, est_cost, qty, note |
| `weather_snapshots` | candidate_uuid + date (PK pair), temp_min/max, precip_prob, weather_code, fetched_at |
| `decisions` | group_uuid PK (one per group), candidate_uuid FK, date |
| `home_origins` | user_id PK, name, admin1, country, lat, lng |
| `vehicle_profiles` | user_id PK, consumption_kmpl, fuel_price_per_liter |
| `tombstones` | `uuid` PK, entity_table text, deleted_at (sync deletes, §5.4) |

Money stays `bigint` (whole rupiah, as today). Coordinates `double precision` nullable
(manual candidates).

---

## 5. Sync protocol (FA-3)

### 5.1 Principles

1. Local-first: every UI action completes against Room first; sync is never on the
   user-visible critical path.
2. Last-write-wins per row via `updated_at` (epoch millis device-side, `timestamptz`
   cloud-side; device clock is the writer — acceptable for this app's scale, noted risk).
3. Sync only when: session exists **and** network available. Offline ⇒ zero behavior change.

### 5.2 Room v2 schema additions

New columns (migration, no destructive fallback):

- `uuid TEXT NOT NULL UNIQUE` on trip_group, candidate, place, budget_item
  (generated at insert; existing rows backfilled by migration).
- `user_id TEXT NOT NULL DEFAULT ''` on all user-owned entities (trip_group root-owned;
  children inherit through their group — denormalized only on trip_group and the two
  preference tables to keep queries simple). **Claim rule:** rows with `user_id = ''`
  (pre-login/legacy) are claimed by the first user who logs in after upgrade and marked dirty.
- `updated_at INTEGER NOT NULL DEFAULT 0`, `dirty INTEGER NOT NULL DEFAULT 0` on all
  syncable entities + preference tables. Every repository mutation bumps `updated_at`
  and sets `dirty = 1` (centralized in DAOs/repositories — the only existing-code touch).
- `tombstones(uuid, entity_table, deleted_at)` table for delete propagation (§5.4).

All existing queries gain `user_id = :currentUser` filtering via repository
`currentUserId` (from session; `''`/legacy handling per claim rule). This is the one
behavioral change to reads and is covered by existing tests adapted with a fixed test user.

### 5.3 Push/pull algorithm

Triggers: login success, app foreground (`ON_START`), and a 5-second debounce after any
local mutation. Manual **Sync now** button in Profile.

1. **Push:** all `dirty = 1` rows (parents before children) upserted to Postgres by
   `uuid`; on success `dirty = 0`. Preferences upserted by `user_id`.
2. **Pull:** fetch rows where `updated_at > lastPullAt(user)`; for each, if remote
   `updated_at` > local → overwrite local fields, `dirty = 0`; if local newer/equal → skip
   (push will/did handle). Apply tombstones (§5.4). Advance `lastPullAt`.
3. Failures (network/5xx): leave flags untouched, log, show "Sync pending" chip;
   retry at next trigger. Never surface an error dialog for sync.

### 5.4 Deletes

Local hard-delete inserts a tombstone `(uuid, table, now)` pushed to Postgres and applied
on pull to other devices (hard-delete there too). Tombstones older than 90 days are pruned.

### 5.5 Account switching

Sign-out: sync stops; local rows keep `user_id` and are filtered out of the UI.
Sign-in as a different user: their rows pull down and appear; previous user's rows remain
local-only under their id (never pushed under the wrong `user_id` — push stamps the
session's `user_id` and asserts row ownership). Account deletion: out of scope for FA-3
(noted; Supabase dashboard deletion + local rows orphaned — revisit post-demo).

### 5.6 FA-3 addendum must still settle

Exact Postgrest upsert batching, snapshot-table merge granularity (per-date rows),
clock-skew guard (if device `updated_at` is >5 min in the future vs server, clamp),
and prune implementation. Invariants above are not negotiable in the addendum.

---

## 6. Auth design (FA-1 shell, Google in FA-3)

### 6.1 Flows

- **Cold start:** restore session → app graph; else onboarding graph.
- **Onboarding:** 3 swipeable pages (idea → compare → decide/save offline), then
  *Masuk* / *Buat akun*. Skippable to the gate (not into the app — gate is mandatory,
  G8 handles demo friction instead).
- **Register:** name-less (email + password only, Supabase user metadata optional);
  validations: email format, password ≥ 6 (Supabase minimum). Inline Indonesian errors;
  distinct messages for invalid credentials vs network vs email-already-registered.
- **Login:** same fields; **Demo account** shortcut button prefilled with the demo
  credentials (one tap sign-in) — visible on the login screen, labeled for the presenter.
- **Google (FA-3):** Credential Manager bottom sheet → ID token → Supabase session →
  app graph. Distinct error state if Google client config missing (dev) — message, not crash.
- **Sign-out:** Profile → *Keluar*; returns to login graph; session cleared.
- **Project setting (conscious trade-off):** Supabase "Confirm email" **disabled** for
  the demo phase so registration is instant. Flagged: re-enable before any real-user
  release; recorded as decision D-FA3 with revisit trigger "first real-user rollout".

### 6.2 Session & scoping

Supabase SDK persists the session. `AuthRepository.sessionState: StateFlow<Session?>`
drives graph selection and `currentUserId` for §5.2 scoping. Expired refresh token →
treated as signed-out (gate), local data intact.

---

## 7. Pages and navigation (FA-2 unless noted)

Auth graph (FA-1): `onboarding`, `login`, `register` — popped entirely on login.
App graph start: `dashboard`. Existing routes retained: `setup/{groupId}`,
`candidate/{id}`, `compare/{groupId}`, `itinerary/{groupId}`.

| Page (FA-FR) | Definition |
|---|---|
| **Dashboard** (FA-FR-01) | Replaces current Home content: greeting header w/ sync-state chip (Synced/Pending/Offline), *active trip* card (most recent group → setup), *recent decisions* row (→ itinerary), quick actions (*Trip baru*, *Jelajahi*), origin + vehicle summary cards. Trip-group list moves here as a section (all groups, tap → setup). FAB retained. |
| **Onboarding** (FA-FR-02) | FA-1. 3 pages + pager indicator + *Lewati/Masuk/Buat akun*. |
| **Login/Register** (FA-FR-03) | FA-1. §6.1; demo-account button; links between login/register. |
| **Explore** (FA-FR-04) | Search field (Open-Meteo geocoding, same as Setup search) + preset catalog grouped by tag; each result/preset has *Tambah ke trip* → trip picker (bottom sheet listing groups; if none, creates prompt to make a group first). Adds via existing repository paths (enrichment identical). |
| **History** (FA-FR-05) | All decisions in Room: date, group name, winning candidate, total. Tap → itinerary screen (existing route). Empty state explains decisions appear after picking a winner in Compare. |
| **Profile/settings** (FA-FR-06) | Account card (email, provider badges, sign-out), *Kota asal* editor (moved from Home — same FR-01 behavior), *Profil kendaraan* editor (moved, FR-07), sync status + *Sync now* (FA-3), app version. |
| **Share itinerary** (FA-FR-07) | On Itinerary screen: *Bagikan* → Android share sheet, plain-text summary (template §7.1). No image rendering in FA-2. |

### 7.1 Share text template

```
Itinerary BandingJalan — {candidate}
Tanggal: {date} • {admin1}
Jarak dari rumah: {distance} • {duration} (tanpa macet)
Total perkiraan: {total} {status}
Tempat: {each: name — Rp}
Rincian biaya: {each: label qty × Rp}
Cuaca ({fetchedAt}): {date range summary}
Dibuat dengan BandingJalan
```

### 7.2 Animation system (FA-1)

NavHost transitions: fade + 24dp horizontal slide, 300 ms, `FastOutSlowInEasing`;
auth↔app graph switch is a crossfade. Dashboard cards stagger in on first composition.
Buttons/chips keep Material ripples. No Lottie/new animation deps in FA-1.

---

## 8. Offline & error matrix (additions to PRD §4.5)

| Situation | Behavior |
|---|---|
| Logged in, offline | Full app from Room; sync chip shows *Offline — akan sinkron nanti* |
| Logged in, session expired mid-use | Reads/writes continue locally; next sync attempt routes to login gate with message (data intact) |
| Login network failure | Distinct message *"Tidak ada koneksi — coba lagi"*; no crash, fields retained |
| Google config missing (dev builds) | Button shows *"Google sign-in belum dikonfigurasi"* state |
| Sync push/pull failure | Silent retry queue (§5.3.3); Profile shows last-success time |
| Two devices edit same row | LWW by `updated_at` (§5.1.2); loser overwritten on next pull — accepted for FA-3 |

---

## 9. Visual identity — E3 "Travel Journal" (locked 2026-12-09)

Source: `BandingJalan-Moodboard-Editorial.html`, variant **E3 — Travel Journal**,
picked by the user 2026-12-09 over E1/E2/E4/E5/E6 siblings and the earlier
14-direction interactive board (Part 1/2 concepts E1–E6). Borrowable details
only from the scrapped directions (ticket leaders, mood copy); E3 owns the look.

### 9.1 Palette (light scheme — Material role mapping)

| Token | Hex | Role |
|---|---|---|
| paper | `#FFFDF6` | background |
| surface | `#FFF9EC` | surface / cards |
| ink | `#2E2A23` | onSurface / headings |
| muted | `#7A7261` | onSurfaceVariant / secondary text |
| terracotta | `#C96F4A` | primary / CTA / amounts |
| olive | `#7A7B52` | secondary / positive status ("Sesuai") |
| line | `#E9DFC8` | outline / dividers / dotted ticket leaders |

Derived roles (computed, not new hues): onPrimary = paper; primaryContainer =
surface tinted toward terracotta; error = platform error red adjusted to the
warm family (value fixed in FA-1 code review, must keep AA on paper).

### 9.2 Typography

- **Display/headlines + amounts: Fraunces 600** (serif, "journal" voice).
- **Body/UI text: Newsreader** (serif body per the board) with system serif
  fallback; if bundled/downloadable font loading fails, degrade to the
  fallback stack — never to a different brand feel silently.
- Labels stay sentence-case Indonesian (existing copy rules); **one loud CTA
  per screen** in terracotta; serif is reserved for headings/amounts in dense
  data rows if body-serif hurts legibility at small sizes (FA-1 device check
  decides, recorded in `PHASE-FA1.md`).

### 9.3 Shapes, surfaces, signature

- Corner radius base **14 dp** cards (pill buttons derived ×2), flat surfaces
  separated by `line` hairlines — no shadows-as-decoration.
- **Itinerary signature = travel-journal ticket:** ruled/dotted leaders between
  item and price ("Bensin (perkiraan) … Rp103.000"), a stamped
  "Pilihan tersimpan" state, weather shown as a journal entry with
  fetched-at ("Diperbarui …").
- Motion per §7.2 (shared-element screen transitions, count-up totals,
  animated meters; `prefers-reduced-motion` equivalent honored on device).

### 9.4 Icon

Simple "BJ" monogram redrawn in Fraunces on paper with a terracotta mark
(FA-1); real logo, dark-scheme values, illustration voice, and store-listing
art remain a future branding pass. Touch points stay `Branding.kt` + icon.

FA-1 delivers (unchanged structure):
- `ui/theme/Branding.kt` — token roles: `BrandColors` (primary/onPrimary, secondary,
  accent, surface, error…), `BrandTypography` scale, `BrandShapes`, `BrandMotion`
  (durations/easings from §7.2), now with the E3 values above (no `BRAND-TBD`).
- `Theme.BandingJalan` consumes tokens (dynamic color OFF — brand identity beats
  wallpaper tinting; recorded decision D-FA1).
- Light scheme only in FA-1; dark-scheme token *roles* exist, values deferred.

---

## 10. Testing

Existing suites must stay green at every FA gate (24 unit + 5 instrumented at FA-1 start).

New tests:
- **AuthViewModel:** login/register validation + error mapping with fake `AuthRepository`;
  session-restore routing decision (pure function unit test).
- **Sync unit tests:** dirty-flag lifecycle, push/pull LWW merge, claim-rule, tombstone
  apply — against a fake `RemoteDataSource` (no network, no Supabase).
- **Migration test:** v1→v2 upgrade on emulator preserves a seeded Phase-2 graph exactly
  (counts + sums), stamps `user_id = ''`, generates UUIDs.
- **Scoping test:** rows of user A invisible to user B queries.

New KPI:
- **KPI-5 (FA-3 exit):** register on device → create trip with candidate + budget →
  `pm clear` (local wipe) → login same account → trip restored identically (totals,
  distance); then airplane-mode + force-stop → trip still fully usable (**and KPI-2's
  itinerary check re-passed**).
- FA-1 exit: register → force-stop → relaunch lands in app (session persisted);
  sign-out → gate; demo-account one-tap sign-in.
- FA-2 exit: device walkthrough of Dashboard/Explore/History/Profile/Share flows;
  FR-01/FR-07 editors behave identically from Profile.

KPI-1 (3 testers <180 s) and KPI-4 (90 s demo rehearsal) remain pending human runs,
now rehearsed against the FA app end-state.

---

## 11. Setup checklist (user-performed, planned steps — FA-1/FA-3)

Agent cannot create these; the implementation plan sequences them with exact clicks:

1. Create Supabase account + project (region: Southeast Asia if offered).
2. Run §4 SQL (tables + RLS policies) in SQL editor — provided verbatim in the plan.
3. Create demo account (dashboard Auth → Add user; password stored in presenter notes).
4. Project settings: disable email confirmation (D-FA3); capture Project URL + anon key
   → `local.properties` (`SUPABASE_URL`, `SUPABASE_ANON_KEY`) → `BuildConfig`.
5. (FA-3) Google: create OAuth web client in Google Cloud Console (needs project
   number from `google-services.json`-equivalent flow), register debug + release SHA-1
   (both project-local keystores), enable Google provider in Supabase with client
   id/secret. `google-services.json` lands in `app/` (not a secret; anon-style config).

Free-tier notes: 500 MB DB / 50k MAU is ample; projects pause after inactivity —
presenter must unpause before demo day if dormant (checklist item, §12 risk R3).

---

## 12. Risks

| # | Risk | Mitigation |
|---|---|---|
| R1 | `supabase-kt` API churn/version surprises | Pin at FA-1 scaffold; thin repository wrappers isolate SDK types from UI |
| R2 | Google OAuth setup friction (SHA-1, client types) | FA-3 isolated last; email auth app is complete without it |
| R3 | Supabase free project paused before demo | Presenter checklist: verify project active day-before; demo account session persists locally regardless (offline demo still works with cached data) |
| R4 | v2 migration bug loses data | Migration test (§10) gate; no destructive fallback anywhere |
| R5 | Sync LWW overwrites real edit (clock skew) | `updated_at` clamp guard in FA-3 addendum (§5.6); single-user-per-device typical case unaffected |
| R6 | Scope creep (branding/design rabbit holes) | Branding slot (§9) hard-deferred; YAGNI non-goals §1.2 |

## 13. Decisions log

| ID | Decision | Why |
|---|---|---|
| D-FA1 | Static brand tokens over Material dynamic color | Identity consistency for grader + shareability |
| D-FA2 | Login gate mandatory pre-app; no guest mode | User selected demo-account over guest bypass; gate = "full-on app" feel |
| D-FA3 | Email confirmation disabled (demo phase) | Frictionless demo/registration; revisit at real-user release |
| D-FA4 | Room remains source of truth; LWW sync | Offline KPI-2 by construction; sync complexity bounded |
| D-FA5 | `user_id` on trip_group + preferences only (children via parent) | Minimal schema churn; ownership unambiguous |
| D-FA6 | Branding locked to E3 "Travel Journal" (2026-12-09) | User pick from `BandingJalan-Moodboard-Editorial.html` E1–E6 board; logo/dark values still future pass (§9.4) |

*Open: FA-3 addendum items §5.6; branding pass spec (future); account deletion (post-demo).*
