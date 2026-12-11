# Round 6 research — expressive craft, editorial hierarchy, handmade trust

Date: 2026-12-10. Scope: research feeding Design Round 6 (visual improvements
after the two research parts already in this folder). Screenshots 41–44.

## Method (honest limits)

- `websearch` is still quota-blocked (HTTP 402), so discovery used direct
  known URLs in the real in-app browser; each source below was opened and
  read in-browser. No search-engine queries were possible.
- Four new captures were added to `screenshots/` (41–44). On 43 and 44 the
  site's cookie-consent panel partially covers body text; titles and the
  relevant arguments remain readable. Nothing was fabricated to fill the
  covered area.
- NN/g's onboarding article URL returned 404 and was not replaced with a
  secondary write-up; no onboarding source is claimed for this round.

## Sources (verified this round)

### S1. Material 3 Expressive — "Start building with Material 3 Expressive"
URL: https://m3.material.io/blog/building-with-m3-expressive (May 13, 2025)
Capture: `screenshots/41-m3-expressive.jpeg`

- Backed by 46 studies / 18,000+ participants: expressive designs were
  preferred across ages and scored higher on playfulness, energy,
  creativity and friendliness; key UI elements were spotted up to 4× faster.
- Expressive building blocks: motion-physics springs (spatial and effect),
  emphasized typography, shape system (35 shapes, shape-morph), and 14 new
  or updated components.
- Seven tactics, and the authors' own guardrail that a product should have
  **only 1–2 hero moments**:
  1. variety of shapes to draw attention (with the warning that smaller
     shapes make actions look less important),
  2. rich nuanced colors — contrast surface tones to emphasize the main
     takeaway,
  3. typography that guides attention — weight/size/color/spacing create
     editorial moments,
  4. contest containment — group similar content; map the brightest surface
     to the most important content,
  5. fluid natural motion — springs, shape morph, micro-animations,
  6. component flexibility for context and large screens,
  7. combine tactics for hero moments — brief, delightful, unexpected.

### S2. M3 motion physics in Jetpack Compose
URL: https://m3.material.io/blog/m3-expressive-motion-theming (May 20, 2025)
Capture: `screenshots/42-m3-motion-physics.jpeg`

- Two motion schemes: **Expressive** (recommended; overshoots with bounce,
  reserved for hero/key interactions) and **Standard** (small bounce,
  utilitarian). Spatial springs move things; effect springs change color
  and opacity.
- The official APIs live in material3 1.4.0-alpha. This app is on stable
  material3 1.3.x, so the same character is **emulated with Compose
  `spring(...)` specs** instead of adding an alpha dependency.

### S3. NN/g — "Good Visual Design, Explained"
URL: https://www.nngroup.com/articles/good-visual-design/ (Kelley Gordon,
Nov 14, 2025)
Capture: `screenshots/43-nngroup-good-visual-design.jpeg`

- Align to a grid; keep a screen to about **three type sizes** so hierarchy
  reads instantly.
- Reading typography: shorter line lengths with slightly increased leading.
- Strategic **monochromatic palette** (shades of one hue plus white/cream)
  reads polished and accessible; keep a design to about two colors, avoid
  neon, use intentional imagery. "Designs don't look good by chance."

### S4. NN/g — "Handmade Designs: The New Trust Signal"
URL: https://www.nngroup.com/articles/handmade-designs/ (Megan Chan,
Apr 10, 2026)
Capture: `screenshots/44-nngroup-handmade-designs.jpeg`

- Against AI fatigue, audiences gravitate to handmade aesthetics: linocut,
  naive, risograph, watercolor, hand-lettering, wabi-sabi — uneven lines,
  organic shapes, visible texture, variable line weights.
- Handmade cues read as human and trustworthy; the voice of the copy is
  part of the aesthetic. Do not fully commit at once; stay authentic.

Also verified on the NN/g topic index (not separately captured): current
articles "Button States: Communicate Interaction" (Apr 2025) and
"Card View vs. List View" (Apr 2025) — candidates for a later round.

## Hypotheses for Round 6 (research → current gap → decision)

- **H1 — Motion should feel springy, not mechanical.** Our navigation and
  state transitions are all 300 ms tweens. Adopt: spatial spring for the
  lateral nav slide and a critically damped (no overshoot) effect spring
  for fades and the budget meter, using stable Compose springs (S2).
  Defer: MotionScheme theming itself (needs an alpha dependency).
- **H2 — The Dashboard lacks one editorial moment.** The greeting is a
  20 sp headline in a screen that otherwise reports data. Adopt: a single
  hero treatment — small terracotta eyebrow ("JURNAL AKHIR PEKAN"),
  Fraunces displaySmall greeting, and a hand-drawn terracotta rule
  underneath (S3 typographic hierarchy + S4 handmade accent, drawn in
  Canvas so it is authentic and asset-free). This becomes the app's one
  allowed hero moment on the hub; the itinerary keeps its existing stamp
  as the second.
- **H3 — The active trip is not the brightest thing on the hub.** Adopt
  S1 tactic 4: only the active-trip card gets `primaryContainer` as its
  surface (peach), while the group list below keeps the default tan card.
  Defer: a wider surface-tone remap until screenshots prove the need.
- **H4 — More shapes / shape-morph / 35-shape library.** Defer: density
  and novelty risk; the research itself caps hero moments at 1–2, and our
  E3 journal identity already has shape cues (stamp, ticket leader, pills).
- **H5 — Tighten every screen to three type sizes.** Partially adopt:
  document as an audit target for the next screenshot round; this round
  only touches the Dashboard hero and leaves data screens' type ramp
  unchanged to avoid regressions at 200% font scale.

## What Round 6 will ship (implementation provenance)

1. `Branding.kt` — spatial/effect spring constants (S1, S2).
2. `BandingJalanNav.kt` + `AppRoot.kt` — spring nav transitions; no tween
   on enter/exit; reduced-motion still honored by the OS animator scale.
3. `CompareItineraryScreens.kt` — budget meter springs to its value
   (effect spring; snaps when reduced motion is on).
4. `DashboardScreen.kt` — hero greeting + eyebrow + `JournalRule()`;
   active-trip card on `primaryContainer`.
5. `CommonUi.kt` — new `JournalRule()` composable (hand-drawn line, S4).

Evidence rule for this round: rebuild + all unit tests, then settled
screenshots of every screen into `screenshots/round-6/`; only claim what
the images show. Deferred items stay listed above, not silently dropped.
