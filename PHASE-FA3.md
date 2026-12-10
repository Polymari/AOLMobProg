# BandingJalan — Phase FA-3 Codeable Core (Room v2 + Sync Engine)

Status: **complete and verified, including live cloud sync + KPI-5**
(user's Supabase project AOLMobProg live 2026-12-09; publishable key via
`SUPABASE_PUBLISHABLE_KEY` → BuildConfig fallback). Scope per spec
§5.2–§5.5 and §10. Google sign-in remains config-missing (OAuth client
not set up) — honestly disabled, not faked.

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

## Live wiring (added 2026-12-09, KPI-5 evidence)

- `data/sync/SyncMappers.kt` — entity ↔ cloud payloads (incl. cloud-only
  column shapes: `candidates.tags`, weather/decision composite PKs,
  prefs keyed by `user_id`), epoch↔ISO-8601 UTC conversion.
- `data/sync/PostgrestRemoteDataSource.kt` — Retrofit GET (pull since
  cursor, tombstones synthesized as deleted records) + POST upserts
  (`resolution=merge-duplicates`, per-table `on_conflict`), `apikey` +
  Bearer session token; base URL normalized to `/rest/v1/`.
- `data/sync/RoomSyncRunner.kt` — gathers Room rows for the signed-in
  user, runs the engine, applies remote records (FK resolution by uuid,
  dirty=0), clears pushed dirty flags, pushes tombstones, persists the
  per-user pull cursor. Failures leave dirty flags set ("Sinkronisasi
  tertunda") — sync never blocks or errors the UI.
- Triggers: claim + sync on login (AppRoot), manual "Sinkronkan sekarang"
  in Profile (enabled when backend configured). Dashboard shows the
  sync-active line.
- **KPI-5 PASS (live, device)**: demo login → created trip `KPI5Live`
  (4 orang, Rp800.000) + preset Bandung → app pushed to cloud (verified
  host-side: trip_groups/candidates rows present) → `pm clear` → demo
  login → login sync pulled → identical trip restored on Dashboard.
- Tests: 64 unit (0 failures; +12 SyncMappersTest) and 9/9 instrumented
  on device (+2 RoomSyncLiveTest: apply graph FK/update-in-place,
  tombstone apply).

## Remaining honest gaps

- **Google sign-in** (FA-3): button remains in its config-missing state;
  needs OAuth client setup in §11. Not claimed done.
- **KPI-1** (3 human testers <180 s) and **KPI-4** (90 s stopwatch
  rehearsal): still need people, not code.
- `place.note` is local-only (cloud `places` has no note column);
  tombstone prune (>90 d) remains deferred per §5.6.

## Exit gate status

- [x] Room v2 + migration preserves data (instrumented, on device)
- [x] Dirty/tombstone/claim/scoping behavior (instrumented + 13 unit tests)
- [x] Sync engine LWW semantics vs fake remote (unit tests, no network)
- [x] KPI-5 live restore — push → pm clear → login → identical pull (device, 2026-12-09)
- [ ] KPI-1 / KPI-4 — human sessions pending
