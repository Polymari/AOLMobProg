# BandingJalan — Full App FA-1 (Brand shell + auth gate) Record

Brand direction locked to **E3 "Travel Journal"** (FullApp spec §9,
2026-12-09): paper `#FFFDF6`, surface `#FFF9EC`, ink `#2E2A23`,
muted `#7A7261`, terracotta `#C96F4A`, olive `#7A7B52`, line `#E9DFC8`;
Fraunces 600 display, Newsreader body. Fonts are bundled static TTFs from
Google Fonts (SIL OFL): `res/font/fraunces_semibold.ttf`,
`fraunces_bold.ttf`, `newsreader_regular/medium/semibold/italic.ttf`.

## Slices

- [x] **FA-1a — Brand tokens + reskin.** `ui/theme/Branding.kt` (E3 color
  scheme, Fraunces/Newsreader typography, 14dp/pill shapes);
  `Theme.BandingJalan` now always applies the brand scheme (dynamic color
  OFF, light only — D-FA1). `testDebugUnitTest assembleDebug`
  BUILD SUCCESSFUL (27 s). Device visual check pending user look.
- [x] **FA-1b — Motion (§7.2).** NavHost fade + 24dp slide 300 ms
  FastOutSlowIn (app + auth graphs); auth↔app AnimatedContent crossfade;
  count-up totals (`AnimatedRupiah`, 600 ms) + animated budget meters on
  Compare; all animations snap to static under reduced-motion
  (`rememberReducedMotion`). Dashboard stagger lands with FA-2.
- [~] **FA-1c — Auth gate (code done; live pending user setup).**
  Onboarding (3 pages, skippable to gate only), Login/Register
  (email+password, Indonesian inline errors, demo-account one-tap
  button), session restore at cold start → start graph (Splash→Auth→App,
  no login flash), sign-out (interim "Keluar" on Home; moves to Profile in
  FA-2). **Deviation recorded:** `AuthRepository` is backed by a thin
  Retrofit REST client (`data/auth/SupabaseAuthApi.kt`) against the same
  Supabase Auth endpoints instead of adding the supabase-kt SDK — identical
  wire behavior, no new dependency risk; interface allows an SDK swap in
  FA-3. `FakeAuthRepository` mirrors the same error kinds/messages for
  tests. `AuthViewModelTest` (13 tests) green.
  **Still blocked on user setup (spec §11):** Supabase project URL + anon
  key → `local.properties` → BuildConfig; "Confirm email" disabled (D-FA3);
  demo account created. Until keys exist the gate shows the honest
  "backend belum dikonfigurasi" state — no fake session is ever created.
- [x] **FA-1d — Signature pass.** Itinerary ticket with dotted leaders
  (`TicketLeaderRow`) item→price, rotated "Pilihan tersimpan" stamp
  (`Stamp`), olive "Sesuai" status + meter, terracotta/error "Melebihi".
  **Legibility decision (interim, pending user device verdict):** keep
  Newsreader serif body per the E3 board; reversible in one edit via
  `Branding.kt` tokens if the on-device look reads poorly at small sizes.
- [x] **FA-1e — BJ monogram icon.** Generated 512×512 PNGs (script in temp
  `makeicon.ps1`): terracotta field, cream Fraunces "BJ", olive dot
  (`res/drawable-nodpi/ic_launcher.png` + round variant); old purple vector
  removed.

Build evidence (2026-12-09): `testDebugUnitTest assembleDebug
assembleDebugAndroidTest` BUILD SUCCESSFUL (47 s); unit suites
AuthViewModelTest 13 + Example 1 + MapperAndPreset 7 + Scoring 16 =
**37 tests, 0 failures**; APK 10.53 MB.

## FA-1 exit gate (spec §10)

- [ ] Register → force-stop → relaunch lands in app (session persisted)
  — pending user Supabase keys (§11); VM routing covered by unit tests
- [ ] Sign-out → gate; demo-account one-tap sign-in — pending keys;
  not-configured gate behavior covered by unit tests + device check
- [x] Existing suites green (37 unit incl. 13 new AuthViewModel tests);
  instrumented **5/5 pass on emulator** (`connectedDebugAndroidTest`)
- [x] Device gate check (2026-12-09): cold launch → Splash → Onboarding
  page 1; Lewati → Login with "backend belum dikonfigurasi" banner;
  demo tap → honest not-configured message; Register → Daftar with empty
  fields → "Email wajib diisi." No fake session anywhere.
- [ ] KPI-2 re-check after reskin (offline itinerary unchanged) —
  gate-blocked until a session exists; Room data itself untouched by FA-1

FA-2 (Dashboard/Explore/History/Profile/Share) and FA-3 (sync + Google,
KPI-5) follow per spec §2. Nothing in Phases 0–2 was removed; Room schema
v1 is untouched by FA-1a.
