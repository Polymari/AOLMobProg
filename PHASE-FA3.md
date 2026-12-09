# BandingJalan — Phase FA-3 Codeable Core (Room v2 + Sync Engine)

Status: **codeable core complete and verified**. Live cloud sync remains
blocked on the user's Supabase setup (FullApp spec §11) — nothing here
pretends otherwise. Scope per spec §5.2–§5.5 and §10.

## What shipped

| Piece | Implementation |
|---|---|
| Room v1 → v2 | `data/db/Migrations.kt` MIGRATION_1_2: additive ALTERs (camelCase columns matching Room's generated DDL), tombstone table, `updatedAt` backfill (prefs=now, groups/candidates/decisions=`createdAt`, places/budget via candidate, weather=`fetchedAt`), UUID backfill, then unique uuid indexes. No destructive fallback. |
| v2 columns | `uuid` (generated at insert) on trip_group/candidate/place/budget_item; `userId` denormalized only on trip_group + home_origin + vehicle_profile (D-FA5 — children inherit via group); `updatedAt` + `dirty` (default 1) on all syncable entities. |
| Scoping | Repositories take a `currentUserId` supplier (session userId, `''` when signed out): trip reads/writes are `*ForUser`-scoped, prefs are per-user; children inherit ownership through their group. |
| Dirty lifecycle | Every repository mutation stamps `updatedAt=now, dirty=1` (custom SQL updates in CandidateDao take an `updatedAt` param). Deletes go through tombstone DAO methods: `deleteWithTombstones` inserts tombstone rows for the group/candidate/place/budget uuids in the same transaction, then hard-deletes (cascade). |
| Claim rule | `SyncClaimer.claimLegacyRows(userId)` stamps `user_id=''` legacy rows to the first signed-in user and marks the whole graph dirty. Blank userId is a no-op. Wired in AppRoot via `LaunchedEffect(userId)` on IO. |
| Sync engine | `data/sync/SyncEngine.kt`: `SyncRecord(table, uuid, updatedAt, dirty, deleted, payload)`, `RemoteDataSource` interface, `FakeRemoteDataSource` (LWW store, per-user), `SyncPlanner` (pure: dirty-local pushes, remote-newer pulls, ties keep local, tombstones suppress resurrection, parents-before-children order), `markPushed()` (dirty→0), `SyncEngine.syncOnce` (pull → plan → push first → apply → advance cursor). |

## Verification evidence (2026-12-09)

- `testDebugUnitTest assembleDebug assembleDebugAndroidTest` —
  **BUILD SUCCESSFUL** (45 s, first try).
  - Unit: AuthViewModelTest 13 + ExampleUnitTest 1 + MapperAndPresetTest 7
    + ScoringTest 16 + **SyncEngineTest 13** + ui.ShareTextTest 2
    = **52 tests, 0 failures**.
  - APK: `app-debug.apk`, 11,330,721 bytes.
- `connectedDebugAndroidTest` — **7/7 pass on device** (ExampleInstrumented 1
  + RoomCascade 2 + RoomPhase2 2 + **RoomSyncV2 2**). Two fixture-DDL
  corrections were needed along the way (Room emits `INTEGER PRIMARY KEY
  AUTOINCREMENT NOT NULL`; v1 `precipProb` is INTEGER) — the migration
  ALTERs themselves matched Room's expected v2 schema from the first run.
  - `migration_v1_to_v2_preserves_graph_and_backfills`: raw v1 SQLite file →
    Room+migration → all rows/sums preserved, UUIDs backfilled+unique,
    `userId=''`, `updatedAt=createdAt`, `dirty=1`, tombstone table present.
  - `claim_scoping_and_tombstone_delete`: claim stamps user-a; repo scoped
    to A sees the trip, scoped to B sees nothing; delete creates tombstones
    for group+candidate+place+budget uuids.
- Device smoke: `install -r` + test-seeded session → Dashboard renders on
  v2 ("Halo, demo", sync stub, empty trip state). `pm clear` → onboarding
  gate again (honest signed-out state; seed disclosed, not a shipped bypass).

## Honest gaps — all blocked on user §11 Supabase setup

- **Live `RemoteDataSource` (Postgrest)**: the interface + fake are done;
  the real implementation needs the project URL/anon key (local.properties →
  BuildConfig) and the §4 SQL tables with RLS. Until then Profile's
  "Sinkronkan sekarang" stays the disabled stub and Dashboard shows
  "Sinkronisasi belum aktif" — no fake success states anywhere.
- **Room ↔ SyncRecord mappers + apply step**: `syncOnce` proves planner +
  fake-remote lifecycle in tests; mapping entities to/from records against
  Room lands with the live remote (same engine, real transport).
- **Sync triggers** (login success / foreground / 5 s debounce): wired
  claim-on-login only; full trigger wiring ships with the live remote.
- **KPI-5** (register → create → pm clear → login → identical restore +
  KPI-2 re-pass): not runnable until a real Supabase project exists.
- **Google sign-in** (FA-3): button remains in its config-missing state;
  needs OAuth client setup in §11.
- **KPI-1** (3 human testers <180 s) and **KPI-4** (90 s stopwatch
  rehearsal): still need people, not code.

## Exit gate status

- [x] Room v2 + migration preserves data (instrumented, on device)
- [x] Dirty/tombstone/claim/scoping behavior (instrumented + 13 unit tests)
- [x] Sync engine LWW semantics vs fake remote (unit tests, no network)
- [ ] KPI-5 live restore — blocked on §11 Supabase setup
- [ ] KPI-1 / KPI-4 — human sessions pending
