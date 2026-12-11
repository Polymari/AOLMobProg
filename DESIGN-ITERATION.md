# Design iteration log — recursive screenshot loop

Method per round: capture all key screens (headless emulator,
`adb screencap`) into `design/screenshots/round-N/`, read them, fix the
top issues, rebuild, repeat. Baseline = `round-0-baseline/` (10 PNGs,
captured 2026-12-09 from the FA-2/FA-3 build). Research base:
`design/references/research-notes.md`.

Token system: E3 Travel Journal in `ui/theme/Branding.kt`
(Fraunces display / Newsreader body, terracotta #C96F4A, olive #7A7B52,
paper #FFFDF6). Any visual change should be a token/component change,
never per-screen literals where a shared component exists
(`ui/CommonUi.kt`).

## Round 0 — baseline audit (2026-12-10)

Screens read back as images: 01-dashboard, 05-itinerary, 10-login
(verified clean E3 styling). Known flags carried in:
- **01-dashboard**: capture caught a mid-animation frame (greeting
  overlaps sync line; quick-action buttons overlap during
  stagger/crossfade). Transient artifact vs real layout issue — Round 1
  must re-capture after animations settle and judge.
- **FA-1d still open**: Newsreader serif body legibility verdict pending
  user eyes; judge text density on 03-candidate-detail.
- 02-setup / 03-candidate-detail / 04-compare / 06-history /
  07-explore / 08-profile / 09-onboarding: content verified via UI dumps
  during capture; visual audit in Round 1 reading pass.

## Round 1 — results (2026-12-10)

Two real defects found by screenshot audit, both fixed at token/component
level and verified by settled re-capture:

1. **Lavender container leak (theme tokens).** `lightColorScheme` in
   `Branding.kt` never set the `surfaceContainer*` roles, so Material 3's
   baseline lavender-grey containers leaked into Cards (visible in baseline
   `04-compare.png`). Fixed by deriving every container role from E3 cream
   tokens (Lowest=Paper, Low=Surface, Container=#FBF3DE, High=SurfaceVariant,
   Highest=#EFE3C6, plus Dim/Bright/tertiary/error/inverse). Verified in
   `round-1/04-compare.png`: warm cream/tan cards, no lavender anywhere.
   Build green, 64 unit tests 0 failures.
2. **Dashboard overlap was real (component).** Settled re-capture proved the
   Round 0 frame was not transient: `StaggerItem` placed its content directly
   inside `AnimatedVisibility` (a Box), so sibling children stacked at
   top-start. Fixed by wrapping content in a `Column`. Verified in recaptured
   `round-1/01-dashboard.png`: greeting/sync separated, "Trip aktif" title
   visible, quick-action rows clean, both Ringkasan cards visible.

Captures: `round-1/01-dashboard.png`, `02-setup.png`, `04-compare.png`.

## Round 2 — results (2026-12-10)

Touch targets (NN/G ≥48dp per WCAG 2.5.8 / Android platform size) and the
Setup save action:

1. **Setup save is now sticky.** The `PrimaryButton` moved out of the LazyColumn
   into `Scaffold(bottomBar)` with a surface background + navigation-bar
   padding, so "Simpan perubahan" is always visible, never below the fold.
   Verified in `round-2/02-setup.png` (button pinned at bottom while the
   form scrolls above it).
2. **Back button 48dp.** `ScreenTopBar`'s text back button gained
   `Modifier.size(48.dp)` (CommonUi) — every screen's back target now meets
   the size floor.
3. **Crowd chips + row actions 48dp.** CandidateDetail crowd `FilterChip`s
   and the budget-row Edit/Hapus `OutlinedButton`s gained
   `Modifier.heightIn(min = 48.dp)`.
4. **Setup add actions 48dp.** Preset "Tambah" and "Tambah manual"
   `OutlinedButton`s gained `heightIn(min = 48.dp)`.

Captures: `round-2/02-setup.png`, `03-candidate-detail.png`,
`03b-candidate-detail-scrolled.png`. Build green (31s), 64 unit tests
0 failures.

Still open: FA-1d Newsreader legibility verdict (user's eyes), and any
flags from the next full settled re-audit of all ten screens.

## Round 3 — results (2026-12-10)

Full settled re-audit of all ten screens (fresh captures in
`design/screenshots/round-3/`), fix top flags, recapture, verify. All
Round 3 fixes verified by read-back:

1. **Borders visible (tokens).** `outline` #E9DFC8→#C4AF86 and
   `outlineVariant` #F0E7D2→#DFCFAC in `Branding.kt`. Buttons/fields now
   read on paper and tan cards everywhere (Explore ghost buttons, Profile
   "Keluar", chips).
2. **Dashboard duplicate CTA removed.** Extended FAB "Trip baru" deleted;
   single solid CTA + "Jelajahi" outlined. Riwayat/Profil/Lihat semua
   buttons now ≥48dp tall.
3. **Setup polish.** TagChips ≥48dp (comment now true), preset rows
   vertically centered, Bandingkan demoted to outlined (sticky save stays
   the one primary), delete-group button in error color, candidate card
   shows "Belum ada jarak & durasi" instead of "— • —".
4. **CandidateDetail grouping.** Summary + weather wrapped in InfoCards,
   crowd helper separated by spacer, place-category chips use shared
   TagChips flow (no more horizontal overflow artifact).
5. **Compare/Itinerary.** Progress bar hidden when total=0 (no stray
   track/dot), date field gains format supporting text, unrated activity
   fit reads "belum dinilai" (not "—"), Bagikan ≥48dp, itinerary weather
   in card.
6. **Explore cards restructured.** Name/admin left (weight), "Tambah ke
   trip" right, vertically centered, ≥48dp.
7. **Profile.** Fake "Email" AssistChip replaced with caption text; sync
   copy fixed ("Sinkronisasi aktif. Perubahan tersinkron…").
8. **Auth.** Onboarding gains BJ monogram motif; disabled Google button
   replaced with honest caption; login/register balance spacer; all
   text buttons ≥48dp.
9. **History.** Empty-state top padding increased (now shows saved
   decision card when present).

Build green (26–35s), 64 unit tests 0 failures. **Round 3 passes clean**
— no new flags from the settled re-audit beyond items 1–9 above (all
fixed and verified). Remaining open items are user-blocked, not design:
FA-1d Newsreader legibility verdict, Google OAuth client, KPI-1/KPI-4
human testing.

## Round 4 — results (2026-12-10)

Part-2 research borrows implemented (`03-feature-references.md`), then a
settled screenshot audit of every touched screen. Fixes verified by
read-back in `design/screenshots/round-4/`:

1. **FR-10 M3 date picker.** The typed `yyyy-MM-dd` field on Compare is
   gone: a full-width outlined button ("Tanggal rencana: <iso>" /
   "Pilih tanggal") opens `DatePickerDialog` (E3-styled, terracotta
   selected day). Stored value stays strict `yyyy-MM-dd` (manual UTC
   `SimpleDateFormat` conversions, minSdk-safe — no `java.time`).
   Verified end-to-end on device: pick → button shows picked date →
   "Simpan pilihan" saves (2026-12-10 decision landed in History).
2. **FR-04 mode-choice chips (Setup).** "Tambah destinasi" now starts
   with a 48dp FilterChip row — Cari API / Preset cepat / Manual — and
   shows exactly one section at a time (Roadtrippers pattern: choose the
   mode first, then fill its fields). All three sections re-verified
   (`02-setup.png`, `02b-setup-preset-mode.png`, `02c-setup-manual-mode.png`).
3. **FR-03/FA-FR-04 search anatomy.** Setup + Explore search fields are
   pill-shaped with a leading magnifier glyph and a 48dp trailing "×"
   clear action. `@02d-setup-search-typed.png`: focused pill, typed
   query, clear affordance visible.
4. **Explore no-results.** Friendly line with the query echoed
   ("Tidak ada hasil untuk \"Zzqqx\". Coba nama kota lain."). Audit
   caught it stacking with the generic red error — suppressed the
   generic `ErrorMessage` in that state; recapture `07d` shows one
   message only.
5. **History empty state.** New shared `BjMotif()` (BJ monogram in a
   ring, same as onboarding) + centered title/body replaces the lone
   top-left text block. Not visually verified this round — cloud data
   holds a decision so History is non-empty (`06-history.png`); the
   component is the Round-3-verified onboarding motif.
6. **Touch targets finished.** FR-16 dialog buttons (Setup + Explore),
   Explore sheet actions, and the date-picker Batal/Pilih buttons all
   gained `heightIn(min = 48.dp)`. Bagikan is now full-width.

Builds green (30–63s), 64 unit tests 0 failures both times. **Round 4
passes clean** — remaining notes are locale-dependent (date-picker
header follows device locale; emulator is en-US) or user-blocked
(FA-1d verdict, Google OAuth, KPI-1/KPI-4).

## Round 5 — results (2026-12-10)

Remaining Part-2 borrows implemented (03-feature-references.md), verified
by settled screenshots in `design/screenshots/round-5/` (17 captures;
05b duplicate removed) plus the live-view `round-4/live-dashboard2.png`:

1. **FR-11 sectioned itinerary.** Summary rows (Tanggal rencana /
   Wilayah / Jarak / Total / Status / Keramaian) now sit in a "Ringkasan"
   InfoCard; Tempat / Rincian budget / Cuaca tersimpan stay as sections
   below, Bagikan full-width. Places are numbered (`forEachIndexed`,
   "1. name" — Polarsteps/Wanderlog stop pattern) and weather-empty copy
   now guides to Perbarui cuaca. Honest note: numbering is implemented
   but **not visually exercised this round** — the KPI5Live test
   candidate has places=0 ("Belum ada tempat yang ditambahkan.").
2. **FR-10 fit coding.** New `budgetFitText`: "Belum ada estimasi"
   (total=Rp0, neutral), "Pas di budget", "Hemat Rp…", "Lewat Rp…" with
   secondary/error color — label + color, never color alone (Hopper
   pattern). Verified "Belum ada estimasi" in `04-compare.png`; share
   text uses the same labels (ShareTextTest pins only its own input).
3. **NNGroup error-message pass.** `ErrorMessage` prefixes "⚠"
   (icon + words, never color alone) in red — glyph verified rendering
   in `03c-budget-hint.png`. Candidate budget form: positivity guard
   (cost>0, qty>0) + inline hints shown only once typed ("Biaya harus
   lebih dari Rp0."), preserving input. Place-search empty copy includes
   the query; AuthException blank messages fall back to the friendly
   offline/HTTP mapping. Auth/setup inline field errors already near
   source (kept).
4. **M3 polish.** "✓" `leadingIcon` on selected FilterChips (TagChips,
   crowd chips, Setup mode chips) — verified in `02-setup.png` /
   `03b-crowd-selected.png`. Explore trip-picker sheet gained an explicit
   `BottomSheetDefaults.DragHandle` — verified in
   `07e-trip-picker-sheet.png`.
5. **History empty state verified.** Fresh account
   (register round5check1@test.com, no email-confirm block) → Riwayat
   shows `BjMotif` + "Belum ada keputusan" + body (`06-history-empty.png`).
   Verified only after clean `pm clear` + login, because local Room
   retains demo data across sign-out/account switch (offline-first by
   design); sign-out returns the gate to onboarding by design.

Build green (`testDebugUnitTest assembleDebug`, 64 unit tests).
**Round 5 passes clean** except the places-numbering visual check,
which needs a candidate with ≥1 place (next capture when data exists).
Still user-blocked: FA-1d verdict, Google OAuth, KPI-1/KPI-4.

## Round 6 — results (2026-12-10)

Research-led round: cleanup → sources → expressive pass. Evidence:
`design/references/mobile-design-research/04-round6-research.md`,
screenshots 41–44 in that folder, and `design/screenshots/round-6/`.

0. **Cleanup first.** 10 dead functions removed (3 repository helpers,
   6 unused/tombstone DAO methods superseded by group-level cascade,
   1 tombstone retention helper). `compileDebugKotlin --rerun-tasks`:
   zero warnings, zero deprecations; 0 real TODOs; strings.xml holds only
   app_name. Touched nothing on the sync path (all kept methods are
   exercised by SyncEngineTest / RoomCascadeTest / instrumented tests).
1. **M3 Expressive study (S1/S2).** Adopted: one editorial hero moment,
   spring-based spatial/effect motion, shape/text emphasis. Emulated
   (stable Compose 1.3.x has no MotionScheme API): `BrandMotion`
   SPATIAL/EFFECT damping+stiffness constants feed `spring()` specs in
   both NavHosts (slide = spatial spring, fade = effect spring) and the
   Compare budget meter (effect spring, snap when reduced-motion).
2. **Editorial hero (H1).** Dashboard greeting is now a journal masthead:
   "JURNAL AKHIR PEKAN" eyebrow (labelSmall, primary, 1.5sp tracking),
   `displaySmall` Fraunces greeting, and a hand-drawn `JournalRule()`
   (Canvas quadratic stroke, the ONE handmade accent per screens —
   NN/g handmade trust signal). Active trip card highlighted with
   primaryContainer; other group cards stay tan.
3. **Typography/containment.** Per NN/g "Good Visual Design": the hero
   uses exactly three sizes (label/display/bodySmall); content stays
   contained in cards, brightest surface maps to the most important
   content (active trip). No new colors added.
4. **Post-capture fixes.** Onboarding vertical balance (two 0.5f
   spacers instead of 24dp/1f) — verified centered in `09-onboarding.png`;
   Explore search "Cari" full-width; Profile origin "Cari"/"Batal" 48dp;
   JournalRule spacing 4dp. All verified.
5. **Captures** (`round-6/`): 01-dashboard (hero), 02-setup, 04-compare,
   04b-date-picker, 05-itinerary, 06-history (real decision), 07-explore,
   08-profile, 09-onboarding, 10-login. Read-back audit found no new
   defects; History empty state already verified in Round 5.

Build green (27s) after the final fixes, 64 unit tests 0 failures.
**Round 6 passes clean.** Deferred honestly: full M3 Expressive component
set (button groups, split buttons, FAB menu) — out of scope for this
screen set; shape-morph library needs material3 1.4+/alpha.
Still user-blocked: FA-1d verdict, Google OAuth, KPI-1/KPI-4.

## Round 7 — results (2026-12-10)

Stitch-prototype alignment round (user supplied 10 HTML pages: Onboarding,
Login & Register, Dashboard, Setup, Candidate Detail, Compare, Itinerary,
Explore, History, Profile). Goal: make the Android app match those pages
**visually**, with real data only — no fake amounts/names/dates from the
mock HTML. Verified by settled screenshots in `design/screenshots/round-7/`
(14 captures; 10 read back, rest dump-verified during capture).

1. **Token alignment (Branding.kt).** `E3Muted` → #635E55, `E3Error` →
   #8A1C11, `errorContainer` → #FFEDEA, `onErrorContainer` → error,
   `onPrimary` → #1F1B15 (dark-on-terracotta), new `E3TerracottaText`
   #964826 / `E3OliveText` #484925. Everything else already matched the
   prototypes (paper/surface/elevated/deep/ink/terracotta/olive/borders).
2. **Shared components (CommonUi.kt).** `ScreenTopBar` gained optional
   `eyebrow` + `trailing` (editorial eyebrow + Fraunces headline +
   hairline divider; old call sites unchanged when absent). New `FitPill`
   (✓ Hemat/Pas olive-soft, ! Lewat error-soft, • Belum ada estimasi
   neutral) and `CircularStamp` (double-ring rotated stamp). `BjMotif`
   gained `size`/`filled` params (filled = elevated circle).
3. **Auth.** Onboarding: "Langkah n dari 3" eyebrow, filled BJ motif,
   JournalRule under title, elongated active page dot (weighted spacers
   kept from Round 6). Login/Register: BANDINGJALAN eyebrow + JournalRule;
   password visibility toggle ("Lihat"/"Sembunyikan", 48dp) — verified
   toggling in capture; demo button now olive-soft. Google caption kept
   (OAuth client still user-blocked).
4. **Dashboard.** Top bar trailing sync pill ("Tersinkron"/"Mode
   offline", real sync state — no invented timestamps); recent decisions
   gain a SIAP circular stamp; quick actions are now a 2×2 tile grid
   (Trip baru filled, Jelajahi/Riwayat/Profil outlined, 56dp, exact
   labels kept for verified flows).
5. **Setup.** Eyebrow "PENGATURAN TRIP"; delete-group demoted from a
   full-width outlined button to a quiet centered red text button
   (prototype pattern, same label/action).
6. **Candidate Detail.** Eyebrow = real admin1 (e.g. JAWA BARAT); weather
   is now a 4-column day grid (date/temp/precip/code) from the same real
   Open-Meteo snapshots — verified in `03-candidate-detail.png`.
7. **Compare / Itinerary.** Eyebrows ("PILIH PEMENANG" / "RINGKASAN
   PILIHAN"); candidate header carries a FitPill; "Pilih ini" is filled
   only for within-budget rows, outlined otherwise (prototype emphasis);
   Itinerary stamp is now the circular TERPILIH stamp.
8. **Explore / Profile / History.** Explore eyebrow + no-results upgraded
   to a BjMotif InfoCard (verified). Profile: real initials avatar
   (from email prefix) + "Akun aktif" caption, quiet centered red
   "Keluar" (prototype pattern). History: "ARSIP PERJALANAN" eyebrow +
   "n catatan" trailing count, first card highlighted, SIAP stamp,
   terracotta date line, prototype empty-state copy.

Honest notes: no prototype mock data was copied into the app (single
`plannedDate`, user-entered costs only); numbered itinerary places still
not visually exercised (test candidate places=0, unchanged from Round 5);
Profile deliberately has no eyebrow (matches prototype); FA-1d
Newsreader verdict still pending — prototype label sans (Plus Jakarta
Sans) is not bundled, labels stay Newsreader.

Build green (43s after two import fixes), 64 unit tests 0 failures.
**Round 7 passes clean.** Still user-blocked: FA-1d verdict, Google
OAuth, KPI-1/KPI-4, push on request.

## Round 8 — results (2026-12-11)

Pure visual-refinement pass — no new features, no behavior/data changes,
no fake data. Triggered by the user judging the Round 7 Dashboard frame
"horrid" on specific visible defects. Verified by settled screenshots in
`design/screenshots/round-8/` (01-dashboard, 02-setup, 08-profile),
read back after recapture.

1. **Spacing rhythm.** `SectionTitle` padding top 16→20dp / bottom
   8→10dp; `InfoCard` content padding 12→16dp and vertical padding
   4→6dp; Dashboard hero gained a 12dp spacer before the eyebrow so the
   top-bar hairline no longer crowds it; JournalRule padding 4→6dp;
   sync line promoted `bodySmall`→`bodyMedium`; dashboard bottom
   spacer 24→32dp.
2. **Stamp proportion.** `CircularStamp` gained a `size` parameter
   (default 88dp, inner ring 0.86×size, `labelLarge` below 80dp).
   Dashboard/History "SIAP" now render at 72dp so they no longer
   dominate their cards; Itinerary "TERPILIH" deliberately stays 88dp
   as the one hero stamp.
3. **Quick-action tiles read as tiles.** All four Dashboard shortcuts
   (Trip baru / Jelajahi / Riwayat / Profil, labels and 56dp height
   unchanged) now use `RoundedCornerShape(14.dp)` matching the card
   radius instead of generic pills.
4. **Card affordance.** `GroupCard` content padding 12→16dp, tags gain
   2dp top padding, and a trailing "›" chevron (visual only) marks the
   cards as tappable. Decision/Ringkasan cards also moved to 16dp
   content padding.
5. **Profile ghost-pill fix (audit flag).** Disabled "Cari" (origin
   search), "Ganti kota asal", "Simpan profil kendaraan", and
   "Sinkronkan sekarang" buttons were wrap-content ghost pills with
   faint borders; all are now full-width (origin "Cari" uses `weight(1f)`
   so it shares the row with "Batal" when present). Disabled appearance
   is now consistent with the rest of the action style — verified in
   recaptured `08-profile.png`.

Honest notes: captures this round are Dashboard/Setup/Profile only —
the changed shared components (`SectionTitle`, `InfoCard`,
`CircularStamp`, tile shape) are exercised by all three, but screens
not recaptured (Compare/Itinerary/Explore/Auth/History) rely on the
Round 7 captures plus these component-level changes. Build green
(`testDebugUnitTest assembleDebug`, 23s, 64 unit tests 0 failures).
**Round 8 passes clean.** Still user-blocked: FA-1d verdict, Google
OAuth, KPI-1/KPI-4, push on request.

## Round 9 — results (2026-12-11)

Option A full settled re-audit of every screen (user-directed: take the
time, quality first; Rounds 4–8 pushed first as `dde28f9` "Overhaul UI
design"). 16 settled captures in `design/screenshots/round-9/`, all read
back and audited. Pure visual refinement — no behavior/data changes, no
fake data, labels preserved for verified flows.

1. **Candidate Detail ghost-pill class (main flag).** "Muat ulang jarak &
   cuaca", "Cari koordinat", "Segarkan cuaca", "Cari tempat bernama",
   "Urungkan pilihan Nominatim", "Tambah tempat" were wrap-content
   outline pills; all now `fillMaxWidth().heightIn(min = 48.dp)`. Budget
   row: main button `weight(1f)` + 48dp, "Batal edit" 48dp. Verified in
   recaptured `03-candidate-detail.png` / `03b-candidate-scrolled.png`.
2. **Weather grid rhythm.** Day dates shortened from ISO ("2026-12-09")
   to id-ID day+month ("9 Des") via `shortWeatherDate()` (parse with
   US-locale formatter, format `d MMM` in-ID, fallback to raw string);
   "Diperbarui …" line gained 8dp top padding so it no longer crowds
   the first column. Verified in `03-candidate-detail.png`.
3. **Compare header crowding.** Group line ("KPI5Live • 4 orang • budget
   Rp800.000") gained 6dp top padding under the top-bar hairline;
   "Lihat itinerary" in the saved-decision card is now full-width 48dp.
   Verified in `04-compare.png`. FitPill + outlined "Pilih ini" for the
   no-estimate row held from Round 7.
4. **Itinerary stamp.** Title row gained 8dp top padding and TERPILIH
   dropped 88→80dp so it stops crowding the hairline. Audit caught a
   regression: at 80dp "TERPILIH" wrapped ("TERPILI / H") because the
   titleSmall label exceeded the 0.86× inner ring. `CircularStamp` now
   uses labelLarge below 88dp and single-line no-wrap text — verified
   one-line in recaptured `05-itinerary.png`.
5. **History card balance.** "Total …" moved inside the text column
   (under the terracotta date line) instead of sitting full-width below
   the SIAP stamp row — fuller text block, stamp stays anchored.
   Verified in `06-history.png`.

Clean as-is (no changes): Dashboard (Round 8 state holds — 14dp tiles,
chevron, hero spacer, ✓ Tersinkron pill), Setup ("PENGATURAN TRIP"
eyebrow, quiet red delete-group, ✓ mode chip, sticky save), Explore
(eyebrow, pill search, BjMotif empty card, sheet drag handle), Profile
(initials avatar, full-width actions), Onboarding ("Langkah 1 dari 3",
elongated dot, balanced voids), Login ("Lihat" toggle, olive-soft demo).

Honest notes: numbered itinerary places (implemented Round 5) still not
visually exercised — test candidate has places=0. Date-picker header/day
names render in English under the emulator's en-US locale; on an id-ID
device they localize (not an app defect). Google caption retained
(OAuth client still user-blocked). Build green (27s), 64 unit tests
0 failures. **Round 9 passes clean.** Still user-blocked: FA-1d
verdict, Google OAuth, KPI-1/KPI-4, push on request.
