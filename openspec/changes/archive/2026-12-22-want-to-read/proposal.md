# Proposal: Want to Read / Want to Watch

Issue: #19. Inputs: `exploration.md`, `odd/tasks/want-to-read.md` (S1–S16; L3 user form "issue-19-decisions v2": every recommended option plus back-to-wishlist = yes; L5–L8 user answers to the plan questions: S13–S16).

## Intent

"As a user, I want to mark items I plan to read or watch so that I keep a wishlist separate from finished items." (S1)

Security criterion (S2): "Given the status field, when an item is saved locally, then only the defined status values are accepted and stored; anything else is rejected before it reaches the database."

User decisions (verbatim, S3–S16):
1. Statuses (S3): "Dos: pendiente / terminado (recomendado: lo que pide el issue)".
2. Wishlist data (S4): "Sin fecha, sin nota ni reseña; las reglas de Firestore las rechazan (recomendado)".
3. Mark as finished (S5): "Se abre la edición con la fecha de hoy precargada para confirmar o cambiarla, y la nota (recomendado)".
4. Back to wishlist (S6): "Permitir que un ítem terminado vuelva a pendiente (se borran fecha, nota y reseña)": yes.
5. Placement (S7): "Pestañas Leídos / Pendientes dentro de cada sección: Libros y Películas (recomendado)".
6. Statistics (S8): "Excluyen los pendientes (recomendado: solo cuenta lo terminado)".
7. Search (S9): "Busca en la pestaña actual (recomendado)".
8. Shared lists (S10): "Solo se copian ítems terminados; los pendientes quedan personales (recomendado, alcance chico)".
9. Existing data (S11): "Sin campo status = terminado; no se migra nada (recomendado)".
10. Rules (S12): "Validar también en las reglas de Firestore (status in [...]), además de en la app (recomendado)": yes.
11. Book date picker (S13, L5): "En todos los formularios de libro terminado".
12. Texts (S14, L5): "Sí, así" ("Read" / "Want to read", "Watched" / "Want to watch", "Mark as read" / "Mark as watched").
13. Wishlist order (S15, L6, replacing the L5 answer "Por título A–Z"): "quiero cambiar la ultima decision por fecha de alt" → "Por fecha de alta": "Requiere guardar un campo nuevo (addedAt) y ampliar las reglas."
14. Wishlist direction (S16, L8): "Más antiguo primero (cola)": oldest added first.

Repo conventions: English UI copy, TalkBack labels, stable test tags mirrored in `e2e/src/pages/tags.ts`.

## Scope

### In Scope
- Domain (S2, S3, S4, S11): `EntryStatus { FINISHED, WISHLIST }`; books and movies carry a status; a wishlist entry has no date, no rating and an empty review (type invariant); the entry date is required only for finished entries. The save use cases take the status as the enum (an unknown status cannot be expressed) and reject a wishlist request with a date, a rating or a review, a finished request without a date, and any wishlist request on a shared-list form.
- Storage (S2, S4, S11): a stored `status` field with the values `"wishlist"` and `"finished"`; the app writes `status: "wishlist"` (without `review`, `rating` or the date) for wishlist items and writes finished items exactly as today (no `status`); a missing `status` reads as finished; an unknown value hides that one document. Wishlist items also store `addedAt`, a server timestamp set when the item enters the wishlist (S15); it is kept on edits, dropped when the item is marked finished, and set again when a finished item goes back to the wishlist. No migration.
- Firestore rules (S4, S10, S12): `status in ['wishlist', 'finished']` when present; a wishlist document must not carry the date, `rating` or `review`; a wishlist document must carry `addedAt` equal to the server time of the write, or unchanged on update (never a client-chosen time, S15); a finished document keeps today's requirements and may not carry `addedAt`; shared-list copies reject any wishlist status. Rules tests with allow and deny cases.
- Library tabs (S7, S9): "Read" / "Want to read" tabs in Books and "Watched" / "Want to watch" in Movies. The finished tab is today's library. The wishlist tab lists items by date added, oldest first, as a queue (S15, S16), with "Mark as read" / "Mark as watched" and "Remove", without the date-range, sort and minimum-rating controls. The search applies to the current tab only.
- Forms (S4, S5, S6): a status choice on the personal add/edit forms; the add form starts with the status of the tab it was opened from; the wishlist status hides the date, rating and comment; "Mark as read/watched" opens the edit form as finished with today's date prefilled, the rating and comment editable; switching a finished item to the wishlist warns and, on save, removes the date, rating and comment. The book form gains a "Date finished" picker (the movie picker, shared) because S5 requires confirming or changing the date and the book form has none today.
- Statistics (S8): count finished items only.
- Shared lists (S10): the copy picker offers finished items only; the list forms have no status choice and always save finished copies.
- Tags, TalkBack labels, e2e Page Objects and flows, README feature bullet.

### Out of Scope (non-goals)
- Any status other than the two: no "reading" / "watching", no "abandoned", no progress (S3).
- Shared or collaborative wishlists; wishlist items in shared lists; copying a wishlist item (S10).
- Migrating, backfilling or rewriting stored documents; writing `status: "finished"` onto existing documents (S11).
- Backend or sync work beyond the Firestore rules: no Cloud Functions change, no index change, no new collection, no server-side job.
- A wishlist sort or filter control, priorities, notes on wishlist items, reminders; showing the date added on the row (it only orders the tab, S15); keeping the date added on finished items or using it in statistics.
- Wishlist counts in the statistics (S8) or a wishlist statistics screen.
- Changes to `book-search` matching or labels (it is scope-agnostic; the scope is set by the library).

## Capabilities

### New Capabilities
None. Status is a property of the existing entry capabilities.

### Modified Capabilities
- `book-entry`: status on the form, date-finished picker, mark as read, back to want to read, save validation.
- `movie-entry`: status on the form, mark as watched, back to want to watch, save validation.
- `book-library`: Read / Want to read tabs; the Read tab is the existing library; the wishlist tab; search per tab.
- `movie-library`: Watched / Want to watch tabs, same rules.
- `library-statistics`: "Statistics Count All Entries of the Section" counts finished entries only.
- `shared-book-lists`: only finished entries are copied or created in lists.
- `cloud-book-sync`: the stored `status` field; missing status reads as finished; unknown status skipped; existing data unchanged.
- `firestore-security-rules`: status enum, wishlist shape, finished shape unchanged, list copies finished only.
- `e2e-testing`: tags and Page Objects for tabs, status and the new actions; the want-to-read flow.

`book-search` and `section-navigation` are unchanged (exploration §5, §9.4).

## Approach

Hexagonal layering is kept; the domain stays free of Android and data imports. The domain gains `EntryStatus`; `LoggedEntry` gains `status` and its `loggedOn` becomes nullable (null exactly for wishlist entries). `EntryRepository.observe` gains a `status` parameter that defaults to `FINISHED`, and `filterAndSort` keeps only the requested status (wishlist: date-added order, no date or rating filter), so statistics, the copy picker and list contents stay finished-only through the default. The mappers encode and decode `status` through one `EntryStatusField` object modelled on `ListKindField`, and map `addedAt` between Firestore `Timestamp` and `Instant` (the server-timestamp marker when the entry has none yet). The rules split each `valid*()` into a finished and a wishlist shape, the wishlist shape including `addedAt`. The library ViewModels carry the selected tab in `LibraryQuery`. Details and decisions in `design.md` (D1–D16).

## Affected Areas

| Area | Impact | Description |
|------|--------|-------------|
| `firebase/firestore.rules`, `firebase/tests/{helpers.js,wishlist.test.js}` | Modified / New | finished and wishlist shapes, list copies finished only |
| `A/domain/model/{EntryStatus,LoggedEntry,Book,Movie,BookQuery,YearCount}.kt` | New / Modified | status, nullable date, invariants, per-status filter and sort |
| `A/domain/port/EntryRepository.kt` and every `observe` implementation and fake | Modified | `status` parameter, default finished |
| `A/domain/usecase/{GetEntriesUseCase,SaveBookUseCase,SaveMovieUseCase}.kt` | Modified | status, validation, rejections |
| `A/data/firebase/{EntryStatusField,BookDto,BookMapper,MovieDto,MovieMapper}.kt` | New / Modified | stored field, legacy default, unknown skipped |
| `A/ui/library/*`, `A/ui/list/*`, `A/ui/movies/*` | Modified | tabs, wishlist rows, per-tab count and empty text |
| `A/ui/edit/*`, `A/ui/movieedit/*`, `A/ui/components/EntryDateField.kt` | Modified / New | status choice, shared date picker, mark as finished, back to wishlist |
| `A/ui/lists/ListDetailViewModel.kt`, `A/di/AppContainer.kt`, `A/MainActivity.kt` | Modified | copy guard, list forms without status, routes |
| `E/e2e/*`, `e2e/src/{pages,tests}/*`, `e2e/src/structure.test.ts`, `README.md` | Modified / New | fakes, tags, Page Objects, flows, docs |

## Risks

| Risk | Likelihood | Mitigation |
|------|------------|------------|
| **Rules change (security / data validation)**: a mistake could open an undeclared field, accept a wishlist copy in a shared list, or deny valid finished writes from installed apps | Med | Own high-risk slice; rules tests for every allow and deny case on personal and list paths, including legacy documents without `status` and non-vacuity (a relaxed copy must fail); independent review; deploy as a [USER] step with a console check |
| **Deploy ordering**: an app that writes `status: "wishlist"` against the old rules has the whole write denied (fire-and-forget, so the item silently never reaches the server) | Med | Rules slice merged and deployed to each Firebase project before any app build that can create a wishlist item is used there (tasks.md "Deploy ordering"); finished writes do not depend on the deploy |
| **Older app versions**: they do not show wishlist items (their mappers skip a document without a date/review); an older app cannot drop the status because it never loads the item | Low | Accepted (S11: no migration); documented in the README; the older build is replaced on update |
| Unknown future status values (a newer version) | Low | Hidden, never rewritten (D8), so no data loss |
| Nullable entry date ripples through sort, filters and statistics | Med | Domain slice with exhaustive pure tests; statistics and list callers are finished-only by default and pinned by tests |
| Book form gains a date picker (visible change on every finished book form) | Low | Confirmed by the user (S13, L5); same component and behavior as the movie picker (`movie-entry` "Choose Date Watched") |
| **`addedAt` rules (security / data validation)**: a loose check would let a client backdate or forge the order; a strict immutability check would deny an offline create-then-edit (the second write has no confirmed value) | Med | Server time only: create requires `request.time`, update allows unchanged or `request.time` (D6, D9); rules tests for both and for client timestamps; the adapter IT covers an offline create-then-edit; the field is owner-only ordering metadata |
| Pending writes: a just-added item has no `addedAt` locally until the server confirms it | Low | Read as `null` and sorted last as "just added", the end of the queue where the server time will put it anyway (D6); never skipped; its next save re-stamps it if still unconfirmed |
| 320x640 layout: tabs plus controls push the first row down | Med | Tabs fixed above the scrolling list (one 48 dp row); the existing "first row visible on a small phone" test re-run with tabs |
| Slices over budget | Low | 14 slices forecast at ~150–400 authored lines (slices 1, 2, 4 and 7 split into a/b for `addedAt`) |

## Rollback Plan

- App slices: revert their PRs in reverse order. Wishlist documents already written stay in Firestore; a build without the feature skips them (they lack the date), so nothing breaks; they reappear when the feature returns, or can be deleted in the console.
- Rules slice: revert and redeploy the previous rules only after every app build that can write a wishlist item has been reverted in that project; otherwise those writes are denied. Finished documents are valid under both rule versions.

## Dependencies

- Compose Material3 (`PrimaryTabRow`, `Tab`, `SegmentedButton`, `DatePicker`): already on the classpath. No new dependency.
- Firebase rules deploy ([USER]) to every project before the app slices that write wishlist items ship there.

## Success Criteria

- [ ] Books and Movies each show two tabs; the finished tab is today's library; the wishlist tab lists only wishlist items, oldest added first (a queue).
- [ ] A wishlist item stores no date, rating or comment; the app rejects such a save and the rules deny such a write; only `"wishlist"` and `"finished"` are ever stored as status.
- [ ] "Mark as read/watched" opens the edit form with today's date prefilled (changeable) and rating and comment editable; saving moves the item to the finished tab.
- [ ] A finished item can go back to the wishlist; its date, rating and comment are removed on save.
- [ ] Statistics count finished items only; the search searches the current tab only.
- [ ] Only finished items can be copied into shared lists, and list forms create finished copies only; the rules deny a wishlist copy.
- [ ] Documents without `status` show as finished, unchanged; nothing is migrated.
- [ ] A wishlist item stores `addedAt` set by the server; editing it keeps its position; marking it finished removes `addedAt`; moving it back stamps a new one; the rules deny a client-chosen `addedAt`.
- [ ] Rules tests, JVM tests, e2e flows pass; each slice PR stays within ~400 authored lines; manual check in dev passes.

## Open Questions

All closed by the user (L5, L6, L8):

1. **Book date picker** (D11): closed by S13 (L5), "En todos los formularios de libro terminado": the picker is on every finished book form (add, edit, mark as read).
2. **English copy** (D13): closed by S14 (L5), "Sí, así": "Read" / "Want to read", "Watched" / "Want to watch", "Mark as read" / "Mark as watched".
3. **Wishlist order** (D6): closed by S15 (L6), which replaced the L5 answer "Por título A–Z": the wishlist is ordered by date added, stored as a new `addedAt` field validated by the rules.

4. **Wishlist direction** (D6): closed by S16 (L8), "Más antiguo primero (cola)": oldest added first; an item moved back to the wishlist and an item not yet stamped by the server go to the end of the queue.
