# Proposal: Rating Scale 1–10

Issue: #9. Inputs: `exploration.md`, `odd/tasks/rating-scale.md` (S1–S9, L7 defaults), chosen design `design/rating-scale/02-insignia-por-tramo.html`.

## Intent

"As a reader, I want to rate from 1 to 10 so that all ratings share one scale." (S1). The half-star `StarRating` (0.5..5, required) is replaced (S4) by an optional integer rating 1–10, shown as a badge colored and shaped by band, set with a stepped slider, and filtered by a minimum rating on the 1–10 scale (S3). "que arranque vacia y se pueda guardar vacia" (S8): a new book starts unrated and can be saved unrated.

## Scope

### In Scope
- Domain: `Rating` becomes an integer 1..10; `Book.rating` becomes optional; the save use case drops `MISSING_RATING` and rejects values outside 1..10.
- Query: minimum-rating filter on the 1–10 scale with the options All (default), 5+ and 8+; unrated books are hidden by 5+ and 8+ (L7). Sort by rating: highest first, unrated last, ties by date finished (L7, design 02 sort note).
- Storage contract: Firestore `rating` is an integer 1..10 or absent; the mapper writes a `Long`, omits the field when unrated, and reads absent or null as unrated.
- Firestore rules: `rating` optional; if present an int 1..10. Rules tests updated.
- UI: `RatingBadge` (list rows, shared-list detail rows) and `RatingSlider` with a large readout and "Clear" (edit screen); band colors added to `ui/theme`; min-rating chips on the book list; English copy (S7); TalkBack "Rating 7 of 10" / "Not rated", slider "7 of 10" (S2, S6).
- `StarRating` and its tests removed. E2e page objects, tags and fixtures moved to the slider and badge. README and `e2e/README.md` updated.

### Out of Scope
- Movies (#11), public ratings (#12), localization (#27), a light theme (the app is dark-only; the artboard's light column is hypothetical).
- A sort control on the list screen (none is rendered today; see Open Questions).
- Any data migration (S9).

## Capabilities

### New Capabilities
- `rating-scale`: display (band badge, unrated state) and input (stepped slider, readout, Clear) of the 1–10 rating, with accessibility semantics.

### Modified Capabilities
- `book-entry`: rating optional; integer 1..10 validation replaces half-star validation and "Require Rating on Save".
- `book-library`: list rows show the badge; min-rating filter All/5+/8+ with unrated handling; rating sort with unrated last.
- `cloud-book-sync`: stored `rating` contract (integer or absent); client-side filter and sort scenarios on the new scale.
- `firestore-security-rules`: book validation accepts an absent rating or an int 1..10.
- `shared-book-lists`: a copy keeps the source rating, including no rating.
- `app-theme`: band color tokens.
- `e2e-testing`: slider, readout, Clear and badge tags replace the half-star targets; the happy path rates and clears.

### Removed Capabilities
- `star-rating`: both requirements removed; superseded by `rating-scale`. A REMOVED + ADDED pair is used instead of MODIFIED because the capability name, its purpose ("half-star-precision rendering") and every scenario are obsolete; keeping `star-rating` would leave a misnamed capability.

## Approach

Hexagonal layering is unchanged: `Rating` and the query stay pure Kotlin in `domain/model` (no Android or Compose), the `BookRepository` port in `domain/port` changes only its `minRating` parameter type, and the Firestore adapter in `data/firebase` owns the `Long`/absent mapping. UI components live in `ui/components` and take `Int?`, so they can land before the domain change. Rules and app change in the same slice and deploy together.

The issue's acceptance criterion "existing 3.5 → 7/10" and its "Room migration" note are **superseded per S9**: "no real data exists yet, so no data migration is needed; ... (Room was removed)". Leftover half-star documents in the dev project are skipped by the reader (design D4).

## Affected Areas

| Area | Impact | Description |
|------|--------|-------------|
| `main/domain/model/{Rating,Book,BookQuery}.kt`, new `MinRatingFilter.kt` | Modified/New | Int rating 1..10, optional; filter and sort |
| `main/domain/usecase/{SaveBook,GetBooks}UseCase.kt`, `main/domain/port/BookRepository.kt` | Modified | Optional rating, `minRating: Int?` |
| `main/data/firebase/{BookDto,BookMapper,FirestoreBookRepository,UidScopedBookRepository}.kt`, `app/src/e2e/.../InMemoryBookRepository.kt` | Modified | `Long?` rating, omit when unrated |
| `firebase/firestore.rules`, `firebase/tests/{helpers,validation.test,listBooks.test}.js` | Modified | Optional int 1..10 |
| `main/ui/components/{RatingBadge,RatingSlider}.kt` (new), `StarRating.kt` (deleted) | New/Removed | Display and input |
| `main/ui/theme/Color.kt` (+ small `RatingColors` holder) | Modified | Band tokens |
| `main/ui/{list,lists,edit}/*` | Modified | Wiring, filter chips, tags, copy |
| `e2e/src/{pages,data,tests}/*`, `e2e/README.md`, `README.md` | Modified | Tags, fixtures, docs |

## Risks

| Risk | Likelihood | Mitigation |
|------|------------|------------|
| Rules and app out of step: old rules reject 7, new rules reject 3.5 and any write from an old APK | High if deployed apart | Same slice (PR2); deploy the rules right after PR2 merges ([USER] step); old installs are dev-only (L2: "Nadie todavía, sin datos reales") |
| Stored-field contract change (`Double` required → `Long` optional) | Med | Mapper and rules tests pin both sides; full-document `set` removes a cleared rating |
| Security regression in `validBook()` (rules = security item) | Low | Allow and deny cases for absent, 1, 10, 0, 11, 7.5, "7", null on personal books and list copies |
| Leftover dev documents with half-star ratings disappear from the list | Low | No real data (S9); documented; dev data can be removed from the console |
| Material3 `Slider` has no native "empty" state; tap on the current value may not fire `onValueChange` | Med | Custom thumb/track slots and a RED Robolectric test of the first tap from empty (design D7) |
| E2e coordinate tap on the slider lands on the wrong stop | Med | Tap computed from the single slider node bounds and checked against the readout text (design D10) |

## Rollback Plan

Revert the slice PRs in reverse order. If PR2 is reverted after the rules were deployed, redeploy the previous `firebase/firestore.rules` from `dev` in the same step; dev data written with integer ratings will then be skipped by the old reader (no real data, S9).

## Dependencies

- Maintainer access to deploy Firestore rules (`README.md:158`). No new libraries: Material3 `Slider` and `FilterChip` are already in the Compose BOM.

## Success Criteria

- [ ] A rating is an integer 1–10 or absent everywhere (domain, Firestore, rules); 0, 11, 7.5 and "7" are rejected by the rules (tested).
- [ ] A new book opens unrated and saves unrated; "Clear" empties a rating.
- [ ] List and shared-list rows show the band badge with the number written, "—" when unrated; TalkBack reads "Rating 7 of 10" / "Not rated"; the slider announces "7 of 10".
- [ ] The list offers All/5+/8+; 5+ and 8+ hide unrated books; sort by rating puts unrated last.
- [ ] `StarRating` is gone from code, tests, e2e and README. Each slice PR stays under 800 changed lines. Manual check in dev passes.

## Open Questions

1. Design 02 shows a band legend ("1–4 · 5–7 · 8–10 · — not rated") on the list and band labels under the slider. Not in S1–S9/L7. Include it (decorative, no semantics) or leave it out? Specs do not require it.
2. Resolved (user, 2026-12-09): include the count line ("5 books", "3 of 5 books rated 5+") as a polite live region, in slice 3 (BL Filter by Minimum Rating, scenario Count line).
3. No sort control is rendered today, so "sort by rating" is reachable only through the ViewModel. Add a sort control in this change or keep it out of scope (current proposal)?
4. `book-library` says sorts are "ascending or descending" but `BookSort` has only descending orders. This change defines rating sort as highest first only; confirm the ascending wording can stay as is (untouched) for date.
