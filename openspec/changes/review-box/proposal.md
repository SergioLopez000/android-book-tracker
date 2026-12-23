# Proposal: Improved Review Box

Issue: #13. Inputs: `exploration.md`, `odd/tasks/review-box.md` (S1–S15; L3 user form "issue-13-decisions v2": every recommended option, notes empty).

## Intent

"As a user, I want a short review box per book or movie so that I remember what I thought." (S1)

Acceptance (issue #13):
- S2: "Given the edit screen, when I type a review, then the field is multi-line, labeled "Review", with a character limit and counter."
- S3: "Given the limit is reached, when I keep typing, then input stops and the counter shows the limit."
- S4: "A review field already exists (`BookEditScreen`, label "Comment"); this improves it and reuses it for movies"
- S5 (security, reworded by the user): the original "the backend enforces the same limit and rejects longer text with 400 (the UI limit is not trusted)" becomes, by the user's choice "Reescribir el criterio así y no agregar UI nueva: con la validación en la app no debería pasar (recomendado)": the Firestore rules deny longer text with `permission-denied`; no new UI.
- S6: "Given a review, when it is displayed, then it is rendered as plain text (no HTML/Markdown interpretation, no auto-linked URLs that open without confirmation)."
- S7: "Given reviews are private user content, when the app logs or reports crashes, then review text is never included."

User decisions (verbatim, S8–S15):
1. Limit (S8): "5000, el que ya tienen las reglas (recomendado: no cambia reglas ni datos existentes)".
2. Domain check (S9): "Sí (recomendado: el límite de la UI no es confiable)" (`REVIEW_TOO_LONG` in the save use cases).
3. Counting (S10): "Por caracteres reales, un emoji = 1 (recomendado; lo verifico contra el emulador para que coincida con las reglas)".
4. Counter (S11): "Siempre visible, "123 / 5000" debajo del campo (recomendado)".
5. At the limit (S12): "Se corta en el límite (recomendado: "input stops")".
6. Wording (S13): "En la etiqueta, los avisos, los mensajes de error y las specs; los tags de test quedan igual (recomendado)".
7. Size (S14): "Mínimo 3 líneas, crece hasta 8 y después scrollea, ancho completo en los dos formularios (recomendado)".
8. Guard tests (S15): "Agregar tests de guarda: una URL en una reseña no es clickeable, y una reseña nunca aparece en logs (recomendado)".

Repo conventions: English UI copy, TalkBack labels, stable test tags mirrored in `e2e/src/pages/tags.ts`.

## Scope

### In Scope
- **Shared review field** (S2, S4, S11, S12, S14): one composable in `A/ui/components/` used by the book and movie forms (personal and shared-list forms alike): label "Review", at least 3 lines, grows to 8 and then scrolls, full width, the counter "N / 5000" always visible below it. Typing or pasting past 5000 characters keeps only what fits: input stops at the limit and the counter shows "5000 / 5000".
- **Counting** (S10): one unit everywhere, Unicode code points (an emoji such as "😀" counts 1), used by the counter, the input limit and the domain check, after an emulator test shows that the Firestore rules count the same way.
- **Domain check** (S9): `SaveBookUseCase` and `SaveMovieUseCase` reject a review longer than 5000 characters with `REVIEW_TOO_LONG`, nothing persisted, on every form that saves through them (personal and shared-list); the form shows "Review must be at most 5000 characters." under the field.
- **Rules agreement** (S5, S8, S10): the existing rules limit (`review.size() <= 5000`) stays unchanged; rules tests add non-ASCII cases (emoji at the limit allowed, one more denied) on the personal and list paths, and the `firestore-security-rules` spec states the unit and the `permission-denied` outcome.
- **Wording** (S13): "Comment" / "comment" becomes "Review" / "review" in the field label, the two status warnings, the two wishlist error messages and the specs; the test tags `book_edit_review_field` and `movie_edit_review_field` stay.
- **Guard tests** (S6, S7, S15): a review containing a URL is shown in the Read and Watched rows as plain, non-clickable text; review text never appears in the app's log output on the write-failure paths.
- New tags (counter, review error), mirrored in e2e; one e2e check of the counter; README feature bullet.

### Out of Scope (non-goals)
- Changing the limit, the Firestore rules, the stored fields or existing documents (S8); a migration.
- Any new UI for a write the rules deny (S5): no message, retry or banner.
- Rich text, Markdown, HTML, links, mentions or formatting in reviews (S6 asks for plain text).
- Counting grapheme clusters (rules cannot) or a different unit per screen.
- Showing reviews in places that do not show them today (wishlist rows, shared-list detail rows).
- Renaming code identifiers (`review`, `REVIEW_FIELD`), test tags or stored field names (S13 keeps tags; `review` is already the code name).
- A crash-reporting SDK or a logging framework (none exists; S7 is pinned by tests, not by new tooling).
- Backend work beyond rules tests: no Cloud Function, index or deploy.

## Capabilities

### New Capabilities
None.

### Modified Capabilities
- `book-entry`: the shared review field on the book form, the review length check, the wording "review".
- `movie-entry`: the same for the movie form; accessibility and tag list updated.
- `book-library` / `movie-library`: the review shown in a row is plain text.
- `cloud-book-sync`: review text kept out of the logs of the storage adapter.
- `firestore-security-rules`: the review limit's unit and outcome stated (wording; rules unchanged), non-ASCII tests.
- `shared-book-lists`: wording of one scenario ("review").
- `e2e-testing`: review tags mirrored and a counter check; wording of one scenario.

## Approach

Hexagonal layering is kept. The domain gets `A/domain/model/ReviewText.kt` (`MAX_LENGTH = 5000` and `lengthOf(text)`, code points, plain JVM), used by both save use cases for `REVIEW_TOO_LONG`. The UI gets `A/ui/components/ReviewField.kt` (field, counter, input fitting) with per-form tags, modelled on `EntryDateField`; both forms replace their `OutlinedTextField` with it. The input fitting is a pure function that keeps only the part of an insertion that fits, never splitting a surrogate pair. The rules are untouched; their tests gain the emoji cases first, because the unit they show decides the app's counting. Details in `design.md` (D1–D11).

## Affected Areas

| Area | Impact | Description |
|------|--------|-------------|
| `firebase/tests/reviewLength.test.js` | New | code-point cases on the four entry paths (rules unchanged) |
| `A/domain/model/ReviewText.kt`, `A/domain/usecase/{SaveBookUseCase,SaveMovieUseCase}.kt` | New / Modified | limit, unit, `REVIEW_TOO_LONG` |
| `A/ui/edit/{BookEditViewModel,BookEditUiState,BookEditScreen,BookEditTags}.kt`, `A/ui/movieedit/{MovieEditViewModel,MovieEditUiState,MovieEditScreen,MovieEditTags}.kt` | Modified | field use, `REVIEW` error field and message, wording |
| `A/ui/components/{ReviewField,ReviewFieldTags,ReviewInput}.kt` | New | shared field, counter, input fitting |
| `T/ui/list/*`, `T/ui/movies/*`, `T/data/firebase/*` | New tests | plain-text and log guards |
| `e2e/src/pages/{tags.ts,tags.test.ts,bookEdit.page.ts,movieEdit.page.ts}`, `e2e/src/tests/reviewBox.e2e.ts`, `e2e/README.md`, `README.md` | Modified / New | tags, counter check, docs |

## Risks

| Risk | Likelihood | Mitigation |
|------|------------|------------|
| **App and rules count differently** (S10): if `string.size()` is not code points, a review of 5000 emoji passes the app and is silently denied by the rules (fire-and-forget write, only logged) | Med | Slice 1 measures the rules on the emulator before any app code; if they differ the plan stops and the user decides (design D2, open question 1); the rules tests then pin the unit |
| Compound emoji (flags, skin tones, ZWJ sequences) count more than 1 and can be cut inside at the limit | Med | Documented (D2, D3); the cut never splits a code point, so the stored text is always valid; open question 2 |
| Input fitting fights the keyboard (IME composition at the limit, cursor after a cut paste) | Med | Pure function with exhaustive JVM tests; the field keeps its own `TextFieldValue` so the cursor lands after the kept text; manual check with Gboard in the QA step |
| A taller field (3 lines) moves "Save" further down on 320x640 | Low | The form already scrolls; e2e Page Objects reveal before tapping; the e2e suite runs in the e2e slice |
| Log guard gives false confidence | Low | Design D9 states what it proves (the app's own log messages on every write-failure path) and what it cannot (SDK exception texts, future call sites outside these paths) |

## Rollback Plan

Revert the slice PRs in reverse order. No stored data, rules or deployed backend change, so a rollback has no data effect; reviews saved with the new field are ordinary reviews of at most 5000 characters, valid for every build.

## Dependencies

None new. Material3 `OutlinedTextField` (`minLines`, `maxLines`, `supportingText`), Robolectric `ShadowLog` and `@firebase/rules-unit-testing` are already on the classpath.

## Success Criteria

- [ ] Both forms show one shared multi-line "Review" field (3 to 8 lines, then scroll, full width) with "N / 5000" always visible below it.
- [ ] At 5000 characters (code points), typing anywhere leaves the review unchanged; typing or pasting text that does not fit keeps all existing text and inserts only the part of the new text that fits, at the insertion point (design D3, never a cut of the whole text to its first 5000); the counter shows "5000 / 5000"; no surrogate pair is split.
- [ ] The save use cases reject a longer review with `REVIEW_TOO_LONG`, nothing persisted, on personal and shared-list forms; the form shows "Review must be at most 5000 characters.".
- [ ] Rules tests prove the rules accept 5000 and deny 5001 code points including emoji on all four paths, with no rules change.
- [ ] No user-facing "Comment"/"comment" remains in the forms, warnings, error messages or specs; the `*_review_field` tags are unchanged.
- [ ] Guard tests: a URL in a review is plain, non-clickable row text; review text is absent from the logs of every write-failure path.
- [ ] JVM, rules and e2e suites pass; each slice PR stays within ~400 authored lines.

## Open Questions

1. **Counting unit of the rules** (D2): decided by the slice 1 emulator test. If `string.size()` counts code points, nothing to decide. If it counts UTF-16 units or bytes, the plan stops and the user chooses between the options listed in design D2 (each breaks either S8 or S10 as worded).
2. **Compound emoji** (D2, D3): a flag, a skin-tone emoji or a ZWJ family counts 2 to 7, and the cut at the limit can split one into its parts. Recommended: accept (the rules cannot count what a person sees as one emoji). The user may confirm or ask otherwise.
