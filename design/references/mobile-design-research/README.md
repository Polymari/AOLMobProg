# Mobile design research — Part 1 record (2026-12-10)

Scope: **research only** (user asked to split the redesign work; Part 1 =
find sources, visit them, capture + record them). No app code was changed
for this part. The redesign itself is a later part, informed by
`02-patterns-for-bandingjalan.md`.

## Method (honest limits)

- The `websearch` tool is quota-blocked (HTTP 402) — same failure as the
  previous session. Discovery therefore used (a) direct HTTP verification
  of candidate URLs with curl, and (b) **real browser visits** with the
  in-app Chromium browser, which is also what produced the screenshots.
- curl status and browser reality differ: Dribbble (curl 202), Behance,
  UX Archive, UX Stack Exchange, Product Hunt (curl 403 bot walls) all
  load fine in a real browser. Conversely `uxarchive.com` was not
  re-tested in-browser this round and is recorded as curl-only.
- Login walls encountered: Mobbin gates its 600k-screen library behind a
  free join; Pttrns asks for a free account ("now completely free");
  Reddit shows a "blocked by network security — please log in" banner
  to logged-out automation, but the feed itself was readable.
- Dead/unusable as fetched: `reallygoodux.com` (no response),
  `pageflows.com` (no curl response; paywalled UX-flow library — not
  browser-verified this round), `screenlane.com` (301 redirect, appears
  parked), `scrnshts.club` now redirects to `screensdesign.com`.
- Screenshots in `screenshots/` are small reference thumbnails of public
  pages, kept for internal critique with source URLs recorded below.
  They are not redistributed assets; patterns are described in words in
  `01-sources.md` / `02-patterns-for-bandingjalan.md`.

## Screenshot inventory (22, all captured + read back this session)

| # | File | Source (final URL after redirects) | What it evidences |
|---|------|------------------------------------|-------------------|
| 01 | `screenshots/01-screensdesign-store-screenshots.jpeg` | screensdesign.com/store-screenshots/ (via scrnshts.club) | Search over 2,972 apps' store screenshots, per-app revenue/dev data |
| 02 | `screenshots/02-pttrns-home.jpeg` | pttrns.com | Curated mobile pattern library, now free; hero shows a real empty-state pattern (illustration + headline + why) |
| 03 | `screenshots/03-mobbin-home.jpeg` | mobbin.com | "600,000 shipped screens" reference library (free-join wall) |
| 04 | `screenshots/04-dribbble-mobile-app-ui.jpeg` | dribbble.com/search/mobile%20app%20ui | Dribbble search results for "mobile app ui" |
| 05 | `screenshots/05-material3-foundations.jpeg` | m3.material.io/foundations | Material 3 foundations entry (dark JS shell) |
| 06 | `screenshots/06-refero-home.jpeg` | refero.design | Refero research/pattern library home (page types, company screens) |
| 07 | `screenshots/07-behance-mobile-app-ui.jpeg` | behance.net/search/projects?search=mobile%20app%20ui | Behance project tiles, e.g. "Brainly Mobile App Redesign" case study |
| 08 | `screenshots/08-reddit-ui-design.jpeg` | reddit.com/r/UI_Design/ | Live critique feed: "[AI] Feedback on 5 app icon directions…" with feedback-request flair (5 hr old) |
| 09 | `screenshots/09-designernews-home.jpeg` | designernews.co | Curated-link feed ("Reading" stories w/ comments) |
| 10 | `screenshots/10-apple-hig.jpeg` | developer.apple.com/design/human-interface-guidelines/ | Apple HIG landing ("Design principles") |
| 11 | `screenshots/11-dribbble-mobile-app-ui-scrolled.jpeg` | dribbble.com/search/mobile%20app%20ui | Scrolled shot tiles actually rendered |
| 12 | `screenshots/12-mobbin-home-scrolled.jpeg` | mobbin.com | Mobbin trust row (Google/Wise/Cursor) + "one search" pitch |
| 13 | `screenshots/13-nngroup-mobile-ux.jpeg` | nngroup.com/articles/mobile-ux/ | NN/G "Mobile User Experience" article body |
| 14 | `screenshots/14-android-design.jpeg` | developer.android.com/design | Android "Design a beautiful app" hub |
| 15 | `screenshots/15-collectui-home.jpeg` | collectui.com | CollectUI daily-design feed ("103 online", latest designs) |
| 16 | `screenshots/16-ux-collective-home.jpeg` | uxdesign.cc | UX Collective editor picks (timestamps hours old) |
| 17 | `screenshots/17-muzli-home.jpeg` | muz.li | Muzli inspiration grid |
| 18 | `screenshots/18-reddit-uxdesign.jpeg` | reddit.com/r/UXDesign/ | Working-professionals sub; live post 96 comments, 15 hr old |
| 19 | `screenshots/19-reddit-androiddev.jpeg` | reddit.com/r/androiddev/ | Android-dev sub; Dev Summit 2026 megathread, Kotlin career threads |
| 20 | `screenshots/20-ux-stackexchange.jpeg` | ux.stackexchange.com | Tagged UX Q&A (user-research, gui-design…), answers 1–2 days old |
| 21 | `screenshots/21-indiehackers-home.jpeg` | indiehackers.com | Builder feed (launch/growth discussion posts) |
| 22 | `screenshots/22-producthunt-home.jpeg` | producthunt.com | Ranked product launches with vote counts |

## Files in this folder

- `01-sources.md` — verified source directory (guidelines / galleries /
  communities), each with access status and a BandingJalan use-case.
- `02-patterns-for-bandingjalan.md` — what good looks like, extracted
  from the captures, mapped to our screens as Part-2 hypotheses.
- `../research-notes.md` — previous session's NN/G + M3 + HIG notes
  (still the rule-level reference; this folder adds live sources).
- `03-feature-references.md` — **Part 2 (added later same day):** every
  BandingJalan feature (FR-01…17, FA-FR-01…07) mapped to a verified
  reference with rule + borrow/avoid; screenshots 23–40 there.
- `04-round6-research.md` — **Part 4 (Round 6):** M3 Expressive (motion
  springs, hero-moment guardrail), NN/g good visual design + handmade
  trust-signal; hypotheses and what Round 6 actually shipped or deferred.
  Screenshots 41–44.

## Verification status summary (2026-12-10)

- Browser-visited + screenshotted: 22 pages (above).
- curl-200 only (live, not browsed this round): land-book.com,
  awwwards.com, godly.website, uijar.com, uidesigndaily.com, baymard.com.
- curl-blocked, browser-untested this round: uxarchive.com (403).
- Dead/redirected: reallygoodux.com (000), pageflows.com (000),
  screenlane.com (301), scrnshts.club (→ screensdesign.com).
