# Delta for Firestore Security Rules

## ADDED Requirements

### Requirement: Metadata Rate Limit Records Are Server-Only
`firestore.rules` MUST deny every client read and write (get, list, create, update and delete) on `metadataRateLimits/{uid}`, including for the signed-in user whose uid is the document id. The records are written only by the server through the Admin SDK, which is not subject to the rules. The default-deny rule MUST NOT be weakened for any other path by this requirement.

#### Scenario: Owner cannot read
- GIVEN a signed-in user A and a document `metadataRateLimits/A`
- WHEN A reads that document
- THEN the request is denied

#### Scenario: Owner cannot write
- GIVEN a signed-in user A
- WHEN A creates, updates or deletes `metadataRateLimits/A`
- THEN each request is denied

#### Scenario: Other user denied
- GIVEN a signed-in user B and a document `metadataRateLimits/A`
- WHEN B reads or writes it
- THEN both are denied

#### Scenario: Unauthenticated denied
- GIVEN an unauthenticated client
- WHEN it reads or writes `metadataRateLimits/A`
- THEN the request is denied

#### Scenario: Listing the collection denied
- GIVEN a signed-in user
- WHEN it queries the `metadataRateLimits` collection
- THEN the query is denied

## MODIFIED Requirements

### Requirement: Emulator Rules Tests
The repository MUST contain a rules test suite run against the Firebase emulator that asserts at least one allow and one deny case for every requirement above except App Check, and it MUST run with no production credentials. A requirement that by definition permits no client access (deny-only), such as Metadata Rate Limit Records Are Server-Only, MUST be exempt from the allow case and MUST be covered by deny cases only, including the owner case. It runs in the CI job `rules-tests`.
(Previously: every requirement except App Check required both an allow and a deny case.)

#### Scenario: Suite passes
- GIVEN the emulator is started
- WHEN the suite runs
- THEN it exits 0

#### Scenario: Weakened rule fails
- GIVEN a rule is relaxed to allow non-members
- WHEN the suite runs
- THEN it exits non-zero

#### Scenario: Deny-only requirement covered by deny cases
- GIVEN the suite for `metadataRateLimits/{uid}`
- WHEN its cases are inspected
- THEN it contains deny cases for owner read, owner write, other-user access and unauthenticated access, and no allow case is required

#### Scenario: Relaxed rate-limit rule fails
- GIVEN a rule is relaxed to let the owner read or write `metadataRateLimits/{uid}`
- WHEN the suite runs
- THEN it exits non-zero
