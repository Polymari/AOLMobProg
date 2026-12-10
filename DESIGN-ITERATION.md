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
