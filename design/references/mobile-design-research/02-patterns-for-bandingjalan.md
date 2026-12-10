# What good looks like — patterns mapped to BandingJalan (Part 2 input)

Derived 2026-12-10 from the 22 captures in `screenshots/` plus the
prior rule-level notes in `../research-notes.md`. This is the handoff
doc for the redesign part: each pattern names the evidence and the
BandingJalan hypothesis it suggests. Hypotheses are **not yet applied**
— validate/fix in screenshot rounds when Part 2 starts.

## 1. Prefer shipped screens over shot galleries

Evidence: Mobbin markets "600,000 shipped screens" (03/12), Refero
organizes by page type from named companies (06), ScreensDesign indexes
2,972 real apps with store metadata (01), Pttrns curates patterns (02).
Dribbble/Behance (04/07/11) show mockups — attractive, often unusable.

→ For Part 2 references, pull travel/compare/home screens from
Mobbin/Pttrns first; use Dribbble/Behance only for palette/type courage.
Our moodboard round already leaned gallery-first; invert that priority.

## 2. Gist first, chrome last (NN/G mobile-ux, 13 + prior notes §1)

Mobile sessions average ~72 s and screens are ~2× harder to use:
lead every screen with the one decision-relevant gist, subordinate
detail, downplay navigation chrome.

→ Dashboard hypothesis: the trip card + its budget gist should dominate
first paint; quick actions/sync lines are chrome. Compare already leads
with total-vs-budget (keep). Setup/Profile are form-heavy — one visible
primary action each (sticky save fixed Round 2; Profile's primary
action hierarchy still to audit in Part 2).

## 3. Empty states are designed moments (Pttrns hero, 02)

Pttrns' own hero example (a banking app's "Transactions" empty state)
is: a spot illustration, a plain headline ("Complete transactions as
they arrive"), and one explanatory sentence. No buttons competing, no
raw text block.

→ Our History empty state (Round 3: padded text, now a saved-decision
read is fine when non-empty) and first-run Dashboard/Explore states
should get the same treatment: BJ-monogram motif exists (Round 3
onboarding), extend to empty states with headline + one line + one CTA.

## 4. Hierarchy by type + space, not by boxing everything

Evidence: guideline hubs (10, 14) and shipped screens in the libraries
lead with large display type and whitespace; cards are used to group
related facts, not as the page background. Muzli/CollectUI feeds (15,
17) are shot-galleries — pretty, but their own sites still use plain
type-led layouts.

→ Strongest Part-2 hypothesis for "it still looks horrible": we may
have over-carded — tan InfoCards for every group on paper/tan
backgrounds washed hierarchy out in Round 0–2 captures (the lavender
leak fix in Round 1 made cards warm, but every block still wearing the
same tan container flattens emphasis). Part 2 should test: fewer cards,
stronger type scale steps (display vs body), hairline dividers, and
reserving the tan container for truly grouped data (weather, totals).

## 5. One loud primary action per screen region

Prior travel research (Wanderlog: one orange CTA) + M3 guidance
(`../research-notes.md` §3) + Round 3's own fix (removed the duplicate
Dashboard FAB, demoted Setup's "Bandingkan" to outlined).

→ Keep one solid terracotta action visible per screen; everything else
outlined/ghost. Audit remaining doubles in Part 2 (e.g. Profile
editors, CandidateDetail's stacked actions).

## 6. Motion and feedback are part of the look (Apple HIG, 10)

Clarity/Deference/Depth: transitions should communicate hierarchy,
every tap needs immediate visible feedback. Our 300 ms transitions +
AnimatedRupiah + stamp (FA-1b) already aim here.

→ Part 2 audit: compare/decision moments (pick → itinerary stamp) are
the emotional peak; make sure motion lands there, nowhere gimmicky.

## 7. Use the communities as the critique loop (08, 18–22)

r/UI_Design runs exactly the "feedback on my screens" format our
screenshot rounds use internally (08); r/UXDesign drew 96 comments on a
live post (18); UX SE answers tagged questions within ~1–2 days (20);
r/androiddev is the Compose-implementation venue (19).

→ Optional Part-2 step (needs a user Reddit account): post Round-N
screenshots to r/UI_Design with the feedback flair pattern, and take
implementation questions (M3 in Compose, card/elevation choices) to
r/androiddev / UX SE. Internal screenshot loop stays primary.

## Part-2 starter checklist (from the above, unvalidated)

1. Pull 6–10 real travel-app home/compare/itinerary screens from
   Mobbin/Pttrns; pin beside our Round-3 captures before editing.
2. De-card pass: tan container only for grouped data; elsewhere type +
   spacing + hairlines carry hierarchy.
3. Type-scale audit: bigger display steps on Dashboard/Compare gist
   lines; verify Newsreader legibility at small sizes (FA-1d verdict).
4. Empty states: motif + headline + one line + one CTA (History,
   first-run Dashboard/Explore).
5. One-solid-CTA audit per screen; ghost/outlined secondaries.
6. Re-run the screenshot loop (settled captures, read back) — the
   loop that caught Rounds 1–3 defects remains the verification.
