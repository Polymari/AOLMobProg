# 03 — Per-feature references

Part 2 of the design research: every BandingJalan feature mapped to a
verified online reference. Unlike Part 1 (sources directory), each section
below names **our current treatment**, the **reference** (URL + saved
screenshot number in `screenshots/`), the **distilled rule**, and what to
**borrow / avoid** in a later design pass. Nothing here is implemented yet —
this is the reference shelf for the next iteration rounds.

Method note: the websearch tool was quota-blocked (HTTP 402) in both
sessions, and DuckDuckGo returns a bot captcha, so every URL below was
visited directly in the in-app browser; screenshots 23–40 were captured
2026-12-10 and copied into `screenshots/`. Two full-text guideline reads
(NNGroup error messages, Google sign-in branding) were fetched as text.
TripIt (`tripit.com`) returned **Access Denied** and is recorded as dead —
no shot saved.

---

## 1. Onboarding — FA-FR-02

- **Current:** 3-page pager, BJ monogram motif added Round 3 (was a ~50%
  vertical void), dots + Lewati skip.
- **References:** Pttrns homepage hero itself demos an *empty-state* phone
  with illustration + headline + one-line explainer
  (`screenshots/35-pttrns-home.jpeg`, pttrns.com); M3 typography
  "Editorial treatments" section (`33-m3-typography-overview.jpeg`,
  m3.material.io/styles/typography/overview) is the closest official
  cousin to our E3 journal voice.
- **Rule:** onboarding = one idea per page, illustration/motif anchored to
  the text block, never text floating in a void.
- **Borrow:** keep the monogram anchor; consider a small route-line motif
  (Polarsteps-style dashed path, shot 36) tying the 3 pages together.
  **Avoid:** feature-tour carousels with stock photos — off-brand for E3.

## 2. Auth: login / register / demo / Google — FR-03, spec §6.1

- **Current:** email+password form, one-tap demo, Google shown as a
  centered caption ("Google sign-in belum dikonfigurasi") until the OAuth
  client exists.
- **Reference (full text fetched):** Google Sign-in Branding Guidelines,
  developers.google.com/identity/branding-guidelines — use the
  SDK-rendered/pre-approved button; Light theme = white fill, `#747775`
  1px stroke, `#1F1F1F` Google Sans Medium 14/20; standard-color **G only**
  (never monochrome, never on a colored background, preserve aspect
  ratio); CTA text "Sign in with Google"; **equal prominence** with other
  providers; never bare "G"/"Google" without button boundary + action
  text.
- **Also:** M3 buttons guidelines (`30-m3-buttons-guidelines.jpeg`) for
  hierarchy — one filled primary per screen.
- **Rule:** third-party sign-in buttons are *brand assets*, not themeable
  components. Our E3 styling must yield to Google's spec.
- **Borrow:** when OAuth lands, ship the official button unchanged.
  **Avoid:** a terracotta custom "Google" button — spec violation.

## 3. Dashboard hub — FR-01

- **Current:** greeting + sync chip, active-trip card, quick actions,
  origin/vehicle status cards, trip-group list. Round 1 fixed a real
  overlap bug; Round 3 removed a duplicate FAB CTA.
- **References:** M3 cards — Usage/Anatomy/"Cards in a collection"
  (`23-m3-cards-guidelines.jpeg`): one card per item, consistent anatomy
  across a collection; Polarsteps trip card (`36-polarsteps.jpeg`) shows
  destination + date range + nights stepper as the hub summary unit;
  Hopper (`38-hopper.jpeg`) for at-a-glance encoded info.
- **Rule:** hub cards are a *collection* — same anatomy every time; the
  single most important action is one filled button, everything else
  steps down.
- **Borrow:** Polarsteps-style "Trip starts / destination / dates" line on
  the active-trip card. **Avoid:** duplicate CTAs (fixed Round 3) and
  cards-within-cards.

## 4. Trip-group setup + validation — FR-02

- **Current:** inline per-field errors under each field, sticky bottom
  save bar (Round 2), destructive delete moved to error-colored outline
  (Round 3).
- **Reference (full text fetched):** NNGroup *Error-Message Guidelines*
  (Neusesser & Sunwall, 2023): error **close to its source**; redundant
  indicators (text + icon + border/high-contrast — never color or
  animation alone; ~350M people have color-vision deficiency); match
  severity (label for minor, modal only for severe); don't error
  prematurely (erroring on empty-on-blur is hostile); plain language, no
  blame words ("invalid/illegal/incorrect"), constructive remedy,
  positive tone; preserve user input for correction. M3 text fields
  (`25-m3-text-fields-guidelines.jpeg`) for label/supporting/error slots.
  Baymard checkout research (URL verified via baymard.com/blog listing:
  `baymard.com/research-articles/current-state-of-checkout-ux`) — form
  field pitfalls at scale.
- **Rule:** validate on submit/blur-after-touch, error sits under the
  field, message says what to do next, input is never wiped.
- **Borrow:** we already match most of this; audit copy for blame words
  ("wajib diisi" is fine; avoid "invalid"). **Avoid:** top-of-screen
  error banners and disabled-save-until-valid patterns.

## 5. Destination search — FR-03 (Setup), FA-FR-04 (Explore)

- **Reference:** M3 search guidelines (`31-m3-search-guidelines.jpeg`):
  search bar with leading back arrow + trailing clear (×); result rows =
  leading icon/avatar, primary text, secondary text, trailing meta.
- **Rule:** the search field is a *bar* (circular container), results are
  rows with primary+secondary text, and clear/back affordances are always
  present.
- **Borrow:** trailing × to clear query; secondary line = admin region
  (already), trailing meta could carry distance once known. **Avoid:**
  rectangular text field + separate "Cari" button (our current pattern —
  acceptable, but M3 bar is the upgrade path).

## 6. Candidate creation, 3 modes — FR-04

- **Reference:** Roadtrippers (`37-roadtrippers.jpeg`) opens with **two
  radio option cards** — "Plan with autopilot" / "Plan on your own" —
  each with a one-line description, *then* the Starting Point/Destination
  fields and one big Go button.
- **Rule:** when creation has modes, let the user **choose the mode
  first** (cards with descriptions), then show only that mode's fields.
- **Borrow:** mode-choice cards for API search / preset / manual — this
  would also fix the Setup screen's long scroll (search + presets +
  manual all stacked today). **Avoid:** their auto-generated itinerary —
  our no-fake-data rule forbids invented stops/costs.

## 7. Enrichment: distance + weather — FR-05

- **Reference:** Polarsteps (`36-polarsteps.jpeg`): numbered stops on a
  route line over a map; Wanderlog (`40-wanderlog.jpeg`): list/map split
  with pinned places. M3 progress indicators (`28-...jpeg`) for the
  loading state while OSRM/weather fetch.
- **Rule:** enrichment results should read as *route facts* (distance,
  duration) tied to the candidate, with loading shown inline, not a
  blocking spinner screen.
- **Borrow:** numbered-stop language for the itinerary (see §12);
  inline progress for fetch. **Avoid:** a map view for now — no map API
  in scope; text route facts only.

## 8. Budget lines + fuel estimate — FR-06, FR-07

- **Reference:** Hopper (`38-hopper.jpeg`): price calendar with dates
  color-coded green→red by tier *plus* $-amount chips — color is never
  the only carrier. M3 text fields (`25-...jpeg`) for Rp inputs.
- **Rule:** budget-fit information is always **number + label**, color is
  a redundant accent (NNGroup §4). Rupiah inputs need thousand separators
  and a currency hint.
- **Borrow:** tier color+label coding for Compare fit states.
  **Avoid:** Hopper-style price *prediction* — FR-07 estimates fuel from
  real distance × user-entered consumption/price only.

## 9. Places in a destination — FR-08a/b

- **Reference:** Wanderlog (`40-wanderlog.jpeg`) sections its planner
  (Flights / Hotels and lodging) with per-item cards and a **status
  line** ("Updating live status"). M3 chips (`24-m3-chips-guidelines.jpeg`):
  filter chips grouped under category headers (Amenities / Neighborhoods).
- **Rule:** place category = filter-chip group; each place row carries
  name + a status/context line; named-place lookup (Nominatim) results
  are picked explicitly, never auto-added.
- **Borrow:** section headers per place state (saved / suggested).
  **Avoid:** auto-enriching places we haven't verified against Nominatim.

## 10. Tags + crowd estimate — FR-09

- **Reference:** M3 chips (`24-...jpeg`) — filter chips with **check
  icons**, grouped by category; M3 buttons (`30-...jpeg`) "Toggle buttons"
  section is the alternative pattern for single-choice (crowd 1–5).
- **Rule:** multi-select = filter chips w/ check; single-select rating =
  segmented/toggle group; selected state never conveyed by color alone
  (check icon carries it).
- **Borrow:** check icons already come free with FilterChip; consider
  toggle-button row for crowd with labels ("Rendah…Ramai") instead of
  bare numbers. **Avoid:** chip rows that overflow horizontally
  (Round 3 bug) — wrap via TagChips flow.

## 11. Compare + pick winner + date — FR-10

- **Current:** per-candidate budget bar (hidden at total=0 after Round 3),
  distance, activity fit %, crowd; "Pilih ini" per card; typed
  yyyy-MM-dd date with supporting text.
- **References:** M3 progress indicators (`28-...jpeg`, expressive wavy
  linear) for the budget bar; Hopper (`38-...jpeg`) for fit coding;
  M3 date pickers (`27-m3-date-pickers-guidelines.jpeg`): docked picker /
  modal picker / modal date *input* — our typed field is the "input"
  mode, valid but the weakest affordance.
- **Rule:** bars always pair with the numeric value; dates users must
  type need a format hint touching the field (supporting text, added
  Round 3).
- **Borrow:** docked/modal Material date picker as the FR-10 upgrade
  (removes format errors entirely). **Avoid:** a composite score —
  spec forbids auto-winner; keep criteria separate, human decides.

## 12. Itinerary + share — FR-11, FA-FR-07

- **References:** Wanderlog (`40-wanderlog.jpeg`): sectioned cards with
  confirmation meta + status chips + Share pill; Polarsteps
  (`36-polarsteps.jpeg`): numbered route stops + per-stop nights stepper
  (− 1 nights +); M3 bottom sheets (`29-m3-bottom-sheets-guidelines.jpeg`)
  share-sheet example has explicit Share/Add/Trash action row.
- **Rule:** itinerary = ordered sections the user built; every item shows
  its meta (what/when/status); sharing is a first-class action.
- **Borrow:** numbered-stop order lines (ticket-leader dots already
  rhyme with this); status text on weather ("diperbarui …"). **Avoid:**
  auto-arranging stops by "optimal route" — we don't compute that.

## 13. Offline / error / empty / loading states — FR-12

- **References:** NNGroup error guidelines (full text, §4 above) for
  offline/network copy; Pttrns empty-state exemplar (`35-pttrns-home.jpeg`:
  illustration + headline + one-line how); M3 progress
  (`28-...jpeg`) for loading.
- **Rule:** empty state teaches the next action; error states name the
  remedy and preserve input; offline is a *state*, not a failure —
  core flows never block on network.
- **Borrow:** illustrated empty states for History/Explore (still text-
  only today). **Avoid:** modal error dialogs for routine network
  failures — toast/inline only (NNGroup severity matching).

## 14. Edit/delete cascade, duplicates, manual upgrade — FR-13, FR-15, FR-16

- **Reference:** M3 dialogs (`26-m3-dialogs-guidelines.jpeg`): basic
  dialog with choice list + Cancel/Ok; NNGroup "safeguard likely
  mistakes" (forgotten-attachment pattern).
- **Rule:** destructive or ambiguous actions get a modal that names the
  consequence and offers safe exits; warnings fire *before* the mistake
  completes (duplicate-name check on add, ours FR-16 ✓).
- **Borrow:** consequence-naming copy in delete dialogs ("…dan semua
  destinasi di dalamnya akan dihapus"). **Avoid:** undo-toast-only
  deletion for group cascades — too easy to miss.

## 15. Weather refresh — FR-17

- **Reference:** Wanderlog status line (`40-wanderlog.jpeg`): "● Updating
  live status" inline on the card, no spinner takeover.
- **Rule:** refresh = inline status text + timestamp; stale data is
  labeled, never silently replaced.
- **Borrow:** our "diperbarui …" caption pattern ✓. **Avoid:** blocking
  full-screen loading for a refresh.

## 16. Explore page + trip picker sheet — FA-FR-04

- **Current:** search + tag-grouped presets; "Tambah ke trip" opens a
  bottom-sheet trip picker.
- **References:** M3 bottom sheets (`29-...jpeg`): standard vs modal,
  drag handle, scrim; M3 search (`31-...jpeg`) rows; Dribbble travel-app
  flows (`39-dribbble-travel-app-ui.jpeg`, e.g. SM Rubel "Plan your trip"
  3-screen flow) — inspiration only, mockups not shipped UI (Part 1 rule).
- **Rule:** modal sheet for picking one destination container; handle +
  scrim signal dismissibility; selection confirms with list update, not
  a page navigation.
- **Borrow:** drag-handle affordance check on our sheet. **Avoid:**
  full-screen picker pages for a one-tap choice.

## 17. History (decisions) — FA-FR-05

- **Reference:** M3 cards in a collection (`23-...jpeg`); Pttrns
  empty-state (`35-...jpeg`).
- **Rule:** decision history = uniform cards (destination, date, trip);
  empty state explains what will appear here and the action that creates
  the first entry.
- **Borrow:** "Pilihan pertamamu akan muncul di sini" empty copy +
  illustration slot. **Avoid:** timeline/graph visualizations — the
  journal metaphor is a ledger, not analytics.

## 18. Profile: account, origin/vehicle editors, sync, sign-out — FA-FR-06

- **Current:** account card (email caption, Round 3), origin + vehicle
  editors, "Sinkronkan sekarang", sign-out (border fixed Round 3).
- **References:** M3 text fields (`25-...jpeg`) for editors; M3 dialogs
  (`26-...jpeg`) for sign-out confirmation; NNGroup tone rules for sync
  copy (positive, plain, no jargon).
- **Rule:** settings screens are forms + status; account identity is a
  label/value pair (not a chip-button — Round 3 fix); status copy states
  what is true now.
- **Borrow:** keep sync copy factual ("tersimpan di akunmu"). **Avoid:**
  fake sync-success states — standing app rule: never show synced unless the
  engine confirmed (FA-3).

## 19. Cross-cutting

- **Motion** — M3 motion overview (`32-m3-motion-overview.jpeg`):
  spring-based expressive motion schemes. Ours: fixed 300 ms tweens
  (`BrandMotion`). *Borrow:* springs for sheet/pager physics later.
  *Avoid:* gratuitous animation on data changes.
- **Typography** — M3 typography (`33-...jpeg`): type-scale tokens +
  editorial treatments. Ours: Fraunces display / Newsreader body
  (FA-1d keep-vs-sans verdict still pending the user's eyes).
- **Accessibility** — Android Compose a11y (`34-android-compose-accessibility.jpeg`):
  API defaults, semantics, traversal order, scalable content. Ours: ≥48dp
  targets (Rounds 2–3), NFR-06 200% font scale + 4.5:1 contrast.
  *Rule:* semantics first; custom components must state role/value.
- **Navigation chrome** — M3 search shot (`31-...jpeg`) leading back
  arrow: our `<` glyph in a 48dp box (Round 3 headlineSmall) is the
  journal-styled equivalent; keep the 48dp guarantee.
- **Tokens** — container roles from `Branding.kt` (Round 1 fix) follow
  M3 color-role architecture with E3 values; strongest validation that
  the token approach is right.

---

## Shot index (Part 2 additions)

| # | File | Source |
|---|------|--------|
| 23 | m3-cards-guidelines | m3.material.io/components/cards/guidelines |
| 24 | m3-chips-guidelines | m3.material.io/components/chips/guidelines |
| 25 | m3-text-fields-guidelines | m3.material.io/components/text-fields/guidelines |
| 26 | m3-dialogs-guidelines | m3.material.io/components/dialogs/guidelines |
| 27 | m3-date-pickers-guidelines | m3.material.io/components/date-pickers/guidelines |
| 28 | m3-progress-indicators-guidelines | m3.material.io/components/progress-indicators/guidelines |
| 29 | m3-bottom-sheets-guidelines | m3.material.io/components/bottom-sheets/guidelines |
| 30 | m3-buttons-guidelines | m3.material.io/components/buttons/guidelines |
| 31 | m3-search-guidelines | m3.material.io/components/search/guidelines |
| 32 | m3-motion-overview | m3.material.io/styles/motion/overview |
| 33 | m3-typography-overview | m3.material.io/styles/typography/overview |
| 34 | android-compose-accessibility | developer.android.com/develop/ui/compose/accessibility |
| 35 | pttrns-home | pttrns.com (now fully free; /patterns/search redirects home) |
| 36 | polarsteps | polarsteps.com |
| 37 | roadtrippers | roadtrippers.com |
| 38 | hopper | hopper.com |
| 39 | dribbble-travel-app-ui | dribbble.com/search/travel-app-ui |
| 40 | wanderlog | wanderlog.com |

Dead/blocked: tripit.com Access Denied (no shot); Baymard article cited
by verified URL only; NNGroup error guidelines + Google branding
guidelines read as full text (see `../research-notes.md`).
