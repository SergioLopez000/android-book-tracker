# Delta for Cloud Book Sync

Issue #13. S7: "Given reviews are private user content, when the app logs or reports crashes, then review text is never included."; S15 (guard test: "una reseña nunca aparece en logs"). The app has no crash-reporting SDK; its only log output is the storage adapter's (`Log.w` on a rejected write and on an ended listener).

## ADDED Requirements

### Requirement: Review Text Kept Out of Logs

The app MUST NOT write review text to the Android log or to any crash or error report (S7). When a write or delete of a book or movie is rejected (personal entries and list copies alike), the log entry MUST identify the entry by its id and MAY include the error, and MUST NOT include the review or the stored entry. Rejecting a save in the app (for example a review that is too long) MUST NOT log the review. A guard test MUST capture the real log output of every write-failure path (the book repository, the movie repository and the generic entry repository's own default logging, on personal and list collections, for saves and deletes) with the distinctive review "PRIVATE-REVIEW-7f3a https://example.com/secret", and MUST fail if a log entry contains either of its fragments "PRIVATE-REVIEW-7f3a" or "example.com/secret" (S15).

#### Scenario: Rejected write logged without the review
- GIVEN a book with the review "PRIVATE-REVIEW-7f3a https://example.com/secret" whose write the server rejects with "PERMISSION_DENIED: Missing or insufficient permissions."
- WHEN the rejection is logged
- THEN the log contains the book id and neither "PRIVATE-REVIEW-7f3a" nor "example.com/secret"

#### Scenario: Every write-failure path guarded
- GIVEN rejected saves and deletes, each with that review, through the book repository and the movie repository on personal and list collections, and through the generic entry repository with its own default logging
- WHEN the log output is captured
- THEN each path wrote a log entry with its entry id and none contains "PRIVATE-REVIEW-7f3a" or "example.com/secret"

#### Scenario: App-side rejection not logged
- GIVEN a save rejected because the review is longer than 5000 characters
- WHEN the log output is captured
- THEN no entry contains "PRIVATE-REVIEW-7f3a" or "example.com/secret"
