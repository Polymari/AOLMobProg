# Design research notes — what good mobile apps do (consulted 2026-12-10)

> **2026-12-10 update:** a second, live-source research pass (visited
> pages + 22 screenshots, forums/communities included) lives in
> `mobile-design-research/` (README index, `01-sources.md`,
> `02-patterns-for-bandingjalan.md`). This file remains the rule-level
> reference (NN/G/M3/HIG extracts) that pass builds on.

Sources actually fetched this session are marked **fetched**; JS-only
official docs that returned titles only are marked **cited** (rules below
are the Material 3 system's published rules, applied from the design
system itself). Earlier-session travel-app research (Wanderlog /
Polarsteps / Hopper patterns, in `design/moodboards/`) is folded in at the
end. No third-party screenshots are copied into this repo — patterns are
described in words with links.

## 1. Nielsen Norman Group — Mobile User Experience (fetched, full text)
https://www.nngroup.com/articles/mobile-ux/

- **Small screen = opportunity cost.** Every element added pushes
  something else below the fold; mobile content is ~2× harder to use.
  Downplay chrome (nav/buttons) to protect content; high content-to-chrome
  ratio. → Our Dashboard must earn every card; quick actions compete with
  trip content.
- **Portable = interruptible.** Average mobile session ≈72 s. Design for
  interruption: save state continuously, make resume trivial, **gist
  before minutiae**, simplify tasks. → Our local-first Room design already
  saves everything; screens should lead with the one decision-relevant
  number (total vs budget), details subordinate.
- **Single window = self-sufficient.** Never force the user to leave the
  app (or rely on memory/paper) to complete a task. → Share sheet is the
  sanctioned exit; everything else (weather, distance, costs) stays inside.
- **Touchscreen typing is costly; targets must be large; undo matters.**
  → Prefer chips/pickers over typing where possible; destructive actions
  need confirmation or undo.
- **Variable connectivity.** Light pages, few round trips, graceful
  offline. → Local-first sync already does this; enrichment failures must
  degrade to "—" quietly (they do).

## 2. Nielsen Norman Group — Touch Targets on Touchscreens (fetched, full text)
https://www.nngroup.com/articles/touch-target-size/

- Minimum **1 cm × 1 cm** rendered target (Parhi et al. 2006); fingertip
  1.6–2 cm, thumb impact ≈2.5 cm. On Android this is the **48 dp minimum**
  (Material) — treat 48 dp as floor, not target.
- **Size first, spacing second**: small targets close together cause
  slips; widening helps only if the target is already big enough.
- **View–tap asymmetry**: readable ≠ tappable (tiny dots/chips/labels).
- **Primary CTAs deserve oversized targets** (Target app ≈2 cm); limiting
  elements per screen allows bigger, better-spaced targets.

## 3. Material Design 3 (cited — m3.material.io is JS-rendered)
https://m3.material.io/foundations · /components/cards/guidelines ·
https://developer.android.com/develop/ui/compose/designsystems/material3

- 8 dp spacing grid; 16 dp screen margins; 48 dp min touch targets;
  one primary action per screen region.
- Type scale roles (display/headline/title/body/label) — one family can
  carry multiple roles via weight/size, keep ≤2 families. (Our E3:
  Fraunces display roles + Newsreader body, already tokenized.)
- Cards: single elevation/container role, 12–16 dp radius for medium
  emphasis, content grouped with 16–24 dp internal padding; tappable
  cards need clear affordance (clickable surface ≠ text link look).
- Color roles over raw hex in components (primary/onPrimary, surface,
  onSurfaceVariant for secondary text, outline for hairlines) — our
  `Branding.kt` already maps E3 values onto these roles.
- Motion: purposeful, ≤300 ms screen transitions, honor reduced-motion
  (we do via `rememberReducedMotion`).

## 4. Apple Human Interface Guidelines (cited)
https://developer.apple.com/design/human-interface-guidelines/

- **Clarity** (legible text at every size, precise icons), **Deference**
  (UI recedes, content leads), **Depth** (transitions communicate
  hierarchy). Large type that scales; avoid dense walls of small text.
- Direct manipulation and immediate, visible feedback for every action.

## 5. Travel-app patterns (earlier research, details in moodboards)
- **Wanderlog**: one loud orange CTA per screen, crisp sans, muted
  secondaries, color-coded categories, sample-trip onboarding, visible
  progress tracker, plain-language clarity ("parents could use it").
- **Polarsteps**: calm journal/storytelling, route as narrative spine.
- **Hopper / boarding-pass pattern**: bold solid color blocks, ticket
  metaphors (perforation, dotted leaders) for itinerary artifacts.

## How this maps to BandingJalan (audit hypotheses for Round 1)
1. Dashboard: chrome (4 quick actions + sync line + summary cards) may
   crowd out content on first paint — check first-screen hierarchy in
   screenshots; consider one primary CTA ("Trip baru") dominant.
2. Touch: small text buttons/chips ("Tambah", "Tambah ke trip", crowd
   chips) — verify ≥48 dp heights and ≥8 dp gaps in the captures.
3. Legibility: Newsreader serif body at small sizes = view–tap/read
   asymmetry risk (FA-1d verdict still pending) — judge from
   candidate-detail screenshot text density.
4. Gist-first: Compare screen should lead with total + budget status
   (it does); Setup screen's long preset list may bury the primary
   "create/save" action below the fold.
5. Content–chrome ratio: Setup/Profile are form-heavy; ensure the
   primary action is visible without scrolling where feasible.
