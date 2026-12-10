# Source directory — where good mobile design references live (verified 2026-12-10)

Status key: **browsed** = visited in real browser + screenshot in
`screenshots/`; **curl-200** = HTTP-verified live, not browsed this round;
**blocked** = curl bot-wall but loads in browser (note where tested);
**dead** = no usable response. `websearch` was quota-blocked (402), so
this list comes from direct verification, not search snippets.

## A. Primary guidelines (the rulebooks)

| Source | URL | Status | Access | Use for BandingJalan |
|---|---|---|---|---|
| Nielsen Norman Group — Mobile User Experience | nngroup.com/articles/mobile-ux/ | browsed (13) | free | Gist-first, content-over-chrome rules; already extracted in `../research-notes.md` §1 |
| Nielsen Norman Group — Touch Targets | nngroup.com/articles/touch-target-size/ | fetched prior session (`../research-notes.md` §2) | free | 48dp floor; size-before-spacing |
| Material Design 3 — Foundations | m3.material.io/foundations | browsed (05) | free (JS shell; rules in prior notes §3) | Type roles, spacing grid, color roles behind `Branding.kt` |
| Android Developers — Design | developer.android.com/design | browsed (14) | free | "Design a beautiful app" hub: Compose design systems, Figma kits — most directly applicable to our stack |
| Apple Human Interface Guidelines | developer.apple.com/design/human-interface-guidelines/ | browsed (10) | free | Clarity/Deference/Depth principles; cross-check our journal aesthetic against platform expectations |
| Baymard Institute blog | baymard.com/blog | curl-200 | free | Large-scale usability research (mostly e-commerce; selective use) |

## B. Galleries & pattern libraries (the examples)

Two different species — don't confuse them:

- **Shipped-screen libraries** (real apps, real flows — usability evidence):
  - **Mobbin** — mobbin.com — browsed (03, 12). "Over 600,000 shipped
    screens." Free join gates browsing. Best-in-class for "how does a
    real travel app's compare/home screen actually look."
  - **Pttrns** — pttrns.com — browsed (02). Curated mobile patterns by
    type (empty states, onboarding…), now completely free with account.
    Hero itself demonstrates a textbook empty state.
  - **ScreensDesign** — screensdesign.com/store-screenshots/ — browsed
    (01). 2,972 apps' App Store screenshots + revenue/dev metadata.
    Good for first-impression/onboarding references. (scrnshts.club
    redirects here.)
  - **Refero** — refero.design — browsed (06). UI/UX research library
    organized by page type from named companies' real products.
- **Shot galleries** (designer mockups — visual-direction evidence, weaker
  usability evidence):
  - **Dribbble** — dribbble.com/search/mobile%20app%20ui — browsed
    (04, 11). Endless mobile-UI shots; use for palette/type courage,
    not for flow correctness.
  - **Behance** — behance.net/search/projects?search=mobile%20app%20ui
    — browsed (07). Full case studies (e.g. Brainly redesign tile seen
    live) — rationale text included, better than bare Dribbble shots.
  - **CollectUI** — collectui.com — browsed (15). Daily design feed,
    component-level shots ("103 online" when captured).
  - **Muzli** — muz.li — browsed (17). Broad inspiration aggregator.
- **curl-200, not browsed this round** (live, recorded for completeness):
  land-book.com, awwwards.com, godly.website, uijar.com,
  uidesigndaily.com — mostly web-design galleries; lower priority for
  mobile-app work.
- **Dead/unusable**: reallygoodux.com (no response), pageflows.com
  (no curl response; paywalled flow library — retest in browser if ever
  needed), screenlane.com (301/parked), uxarchive.com (curl 403,
  browser-untested this round).

## C. Communities & forums (where designers actually critique work)

| Community | URL | Status | Evidence seen live | Use for BandingJalan |
|---|---|---|---|---|
| r/UI_Design | reddit.com/r/UI_Design/ | browsed (08) | Feedback-request flaired post "Feedback on 5 app icon directions" 5 hr old; network-security banner logged-out but feed readable | **Post our screenshots for visual critique** — this is exactly its pattern |
| r/UXDesign | reddit.com/r/UXDesign/ | browsed (18) | Working-professionals sub; post with 96 comments, 15 hr old; career/howto cards | Flow/UX critique from practitioners; portfolio-style reviews |
| r/androiddev | reddit.com/r/androiddev/ | browsed (19) | Dev Summit 2026 megathread; Kotlin career posts 2 hr old | Compose/Material-3 implementation questions ("how did you build X") |
| UX Stack Exchange | ux.stackexchange.com | browsed (20) | Tagged Q&A (user-research, gui-design, interaction-design), answered 1–2 days ago | Specific, searchable design questions with durable answers |
| Designer News | designernews.co | browsed (09) | Curated links feed, "Reading" stories with comment counts | Reading what's being discussed; link discovery |
| Indie Hackers | indiehackers.com | browsed (21) | Active builder feed (launch-day/retention posts) | Launch feedback framing; KPI-1 tester recruitment adjacent |
| Product Hunt | producthunt.com | browsed (22) | Ranked launches w/ vote counts (299/285/271 seen) | Showcase pattern study; eventual launch channel |
| UX Collective | uxdesign.cc | browsed (16) | Editor picks hours-old (articles, not a forum) | Long-form UX writing; `../research-notes.md` sources some rules here |

Notes: Discord/Slack design communities were not verified this round
(invites are typically login-walled; recorded as link-only next time if
needed). Reddit posting requires an account — BandingJalan itself has
none; that's a user-side step if we want critique posts.
