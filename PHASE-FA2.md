# BandingJalan — Full App Phase FA-2 (Pages) Record

Scope per `BandingJalan-FullApp-Spec.md` §7: FA-FR-01 Dashboard, FA-FR-04
Explore, FA-FR-05 History, FA-FR-06 Profile, FA-FR-07 Share. Navigation is
dashboard-as-hub (no bottom nav — not selected in the design round);
start destination `dashboard`; existing routes
`setup/{groupId}` / `candidate/{id}` / `compare/{groupId}` /
`itinerary/{groupId}` retained behind the auth gate.

## What was built

| Area | Implementation |
|---|---|
| Dashboard (FA-FR-01) | `ui/DashboardScreen.kt` — greeting with email local part, sync stub line (FA-3 wires real state), active-trip card, recent decisions (latest 3), quick actions (Trip baru / Jelajahi / Riwayat / Profil), origin + vehicle summary cards routing to Profile, all-groups section, FAB retained, staggered fade+slide entrance (reduced-motion aware) |
| Explore (FA-FR-04) | `ui/ExploreScreen.kt` + `ExploreViewModel` — Open-Meteo search and the 12-preset catalog grouped by primary activity tag; "Tambah ke trip" opens a trip-picker bottom sheet (empty state offers "Buat trip baru"); FR-16 duplicate warning before adding; adds go through the same repository enrichment paths as Setup |
| History (FA-FR-05) | `ui/HistoryScreen.kt` — all decisions newest-first (candidate, date, group, total), tap opens that group's itinerary; spec empty-state copy |
| Profile (FA-FR-06) | `ui/ProfileScreen.kt` — account card (email, provider chip, sign-out), Kota asal editor and Profil kendaraan editor moved from the old Home screen (derived-visibility bugfix retained), sync status stub, app version |
| Share (FA-FR-07) | `ui/ShareText.kt` + Itinerary "Bagikan" button — plain-text `ACTION_SEND` per spec §7.1 (destination/date/region, distance · duration "tanpa macet", total + budget status, Tempat lines or honest "belum ada", Rincian lines, Cuaca summary with fetched-at, "Dibuat dengan BandingJalan") |
| Data | `DecisionDao.observeAll()` (createdAt DESC); `CandidateRepository.observeAllDecisions()` |

`HomeScreen.kt` was deleted; its editors live in Profile and its group card
moved into `DashboardScreen.kt` as an internal composable.

## Verification evidence (2026-12-09)

- `./gradlew testDebugUnitTest assembleDebug assembleDebugAndroidTest` —
  **BUILD SUCCESSFUL** (35 s after one fix: nullable `groupBy` value in
  `ExploreViewModel.presetGroups`).
  - Unit tests: AuthViewModelTest 13 + ExampleUnitTest 1 +
    MapperAndPresetTest 7 + ScoringTest 16 + ShareTextTest 2 =
    **39 tests, 0 failures/errors**.
  - APK: `app/build/outputs/apk/debug/app-debug.apk`, 11,329,689 bytes.
- `connectedDebugAndroidTest` on emulator-5554 (API 35): **5/5 pass**
  (ExampleInstrumented 1 + RoomCascadeTest 2 + RoomPhase2Test 2).
- Device walkthrough (headless emulator, ADB taps). Because live login
  needs the user's Supabase keys (§11), a **test-only seeded session**
  (`auth_session.xml`: non-expired `demo@bandingjalan.test`) was written
  via `run-as` purely to exercise the pages behind the gate — this is not
  a shipped bypass, and the seed was removed afterwards with
  `pm clear` (relaunch confirmed back at the Onboarding gate):
  - Dashboard: "Halo, demo", sync stub line, quick actions; after
    creating group UjiFA2 (Rp800.000) and deciding on Kota Bandung:
    active-trip card + recent decision "Kota Bandung / 2026-12-20 •
    UjiFA2 • Rp0" visible.
  - Explore: presets grouped by tag ("alam" first: Kota Bogor, Puncak,
    Lembang, …); "Tambah ke trip" → bottom sheet → "Tambahkan ke sini"
    → message "Kota Bogor ditambahkan ke UjiFA2."
  - History: entry "Kota Bandung / 2026-12-20 • UjiFA2 / Total Rp0";
    tap opens the group's Itinerary.
  - Itinerary + Share: "Pilihan tersimpan" stamp, weather block, and
    "Bagikan" opens the system chooser previewing the exact §7.1 text
    (missing distance honestly rendered as "—").
  - Profile: account card (demo@bandingjalan.test, "Email" chip,
    "Keluar"), Kota asal + Profil kendaraan editors, sync stub;
    "Keluar" clears the session and returns to Onboarding.

## Honest gaps (still blocked on people/keys, not code)

- **Live login** (FA-1c) and **cloud sync** (FA-3): need the user's
  Supabase setup (§11 — project, URL/anon key in `local.properties`,
  email confirmation disabled, demo account, SQL tables, RLS). Until
  then the gate shows "backend belum dikonfigurasi" and sync UI shows
  the not-active stub; nothing is faked.
- **KPI-5** (register → `pm clear` → login → data restored): needs live
  Supabase.
- **KPI-1** (<3 min, 3 human testers) and **KPI-4** (90 s stopwatch
  rehearsal): steps verified untimed via ADB; human runs still pending.
- **Newsreader body legibility** verdict (FA-1d): interim decision keeps
  the E3 serif body; reversing it is a one-token change if the on-device
  read feels heavy.

Next: FA-3 codeable core (Room v2 sync columns + migration + claim rule,
sync engine against a fake `RemoteDataSource` with LWW unit tests).
Live sync lands when the §11 keys/tables exist.
