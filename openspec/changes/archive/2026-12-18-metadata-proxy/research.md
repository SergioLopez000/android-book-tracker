# Research: metadata-proxy

- schema: gentle-ai.sdd-research/v1
- revision: 2
- outcome: done
- admission: public official vendor documentation (web search and fetch) plus read-only inspection of locally installed packages and the public npm registry. No private URLs; no project or personal identifiers in queries.
- accessed_at: 2026-12-09 for every source

Revision 1 (research collector) returned `partial`. Revision 2 (orchestrator) closed the Node 24 conflict and the test-SDK peer range with local package evidence (S16, S12) and keeps the remaining gaps as explicit uncertainty, outside the claims.

## Questions

1. Node.js runtimes supported by Cloud Functions for Firebase (2nd gen); can `engines.node` be 24?
2. Current `firebase-functions` and `firebase-admin` versions; defining an `onCall` callable in JS and its options.
3. App Check with callables: missing or invalid tokens, replay protection, Android debug provider.
4. Secret Manager with Functions: `defineSecret`, runtime exposure, local emulator values.
5. Billing: Blaze requirement and free quotas.
6. Testing: Functions emulator, `firebase-functions-test`, App Check in the emulator.
7. Android client: callable from Kotlin with BoM 35.2.0, errors, emulator.
8. Google Books Volumes search without a key; key restrictions.
9. Open Library usage policy and proxying from cloud IPs.
10. Per-user rate-limit patterns and cleanup.

## Sources

| ID | Class | Title | Publisher | URL | Excerpt |
| --- | --- | --- | --- | --- | --- |
| S1 | official docs | Manage functions | Firebase | https://firebase.google.com/docs/functions/manage-functions?gen=2nd | Runtime set by `engines.node` in `functions/package.json` or `runtime` in `firebase.json` (which takes precedence); the fetched page lists Node 22, 20 and 18 (deprecated). |
| S2 | official docs | Runtime support | Google Cloud | https://docs.cloud.google.com/functions/docs/runtime-support | `nodejs24`: deprecation 2028-04-30, decommission 2028-10-31. Node 22 decommission 2027-10-31; Node 20 decommission 2026-10-30. |
| S3 | official docs | App Check for Cloud Functions | Firebase | https://firebase.google.com/docs/app-check/cloud-functions | "Once you enable enforcement, all unverified requests will be rejected." Replay protection "adds a network round trip to token verification" and is beta, Node.js SDK only; the client must use limited-use tokens. |
| S4 | official docs | Configure your environment | Firebase | https://firebase.google.com/docs/functions/config-env | `defineSecret` stores values in Cloud Secret Manager; bind with the `secrets` option; read with `.value()` only in functions that bound it; redeploy after changes; `.secret.local` for local overrides; free tier 6 active versions and 10,000 access operations per month. |
| S5 | official docs | Callable functions | Firebase | https://firebase.google.com/docs/functions/callable?gen=2nd | `onCall` and `HttpsError` from `firebase-functions/https`; Kotlin `getHttpsCallable(...)`; a non-default region needs `getInstance(app, region)`; client errors expose code, message and details (`FirebaseFunctionsException`). |
| S6 | official reference | CallableOptions | Firebase | https://firebase.google.com/docs/reference/functions/2nd-gen/node/firebase-functions.https.callableoptions | `enforceAppCheck: true` rejects invalid tokens with 401; `consumeAppCheckToken` defaults to false, sets `request.app.alreadyConsumed` and adds a network call. |
| S7 | official docs | Unit testing | Firebase | https://firebase.google.com/docs/functions/unit-testing | `firebase-functions-test` offline mode gives "siloed and offline unit tests with no side effects"; `onCall` handlers are tested with `test.wrap`. |
| S8 | official docs | Local emulator / Connect to the Functions emulator | Firebase | https://firebase.google.com/docs/functions/local-emulator ; https://firebase.google.com/docs/emulator-suite/connect_functions | Android `useEmulator("10.0.2.2", 5001)`; cleartext HTTP blocked on API 28+ without a network security config; the emulator tries production secrets via application default credentials unless `.secret.local` overrides them. |
| S9 | official docs | Firebase pricing | Firebase | https://firebase.google.com/pricing | Cloud Functions not available on Spark (Blaze only); 2M invocations and 400K GB-seconds free per month; App Check no-cost, subject to attestation-provider quotas. |
| S10 | official docs | Android release notes | Firebase | https://firebase.google.com/support/release-notes/android | KTX libraries removed from the BoM in v34.0.0; use main modules. BoM 35.x maps to `firebase-functions` 23.0.0 (page read in part). |
| S11 | official docs | App Check debug provider (Android) | Firebase | https://firebase.google.com/docs/app-check/android/debug-provider | Debug provider in debug builds only; token printed to logcat and registered under App Check > Manage debug tokens. |
| S12 | registry metadata | npm registry: firebase-functions, firebase-admin, firebase-functions-test | npm | https://registry.npmjs.org/firebase-functions/latest | `firebase-functions` 7.4.0 (engines node >= 18, peer `firebase-admin` ^11.10 to ^14); `firebase-admin` 14.6.0 (engines node >= 22); `firebase-functions-test` 3.5.0 (peer `firebase-admin` up to ^13, `jest` >= 28). Re-checked locally with `npm view` on 2026-12-09. |
| S13 | official docs | Books API: Using the API | Google | https://developers.google.com/books/docs/v1/using | "Requests to the Books API for public data must be accompanied by an identifier, which can be an API key or an access token." Search needs no user authentication; keys support restrictions. |
| S14 | official docs | Open Library APIs | Internet Archive | https://openlibrary.org/developers/api | Unidentified clients 1 request/s; identified (User-Agent with contact) 3 requests/s; "Please do not use our APIs to bulk download metadata"; cache responses; avoid spreading requests across many IPs. |
| S15 | official docs | Firestore TTL policies | Firebase | https://firebase.google.com/docs/firestore/ttl | "Data is typically deleted within 24 hours after its expiration date."; expired docs remain queryable until deleted; billed as deletes. |
| S16 | local package source | firebase-tools 15.37.0 supported runtimes | Firebase (firebase-tools) | firebase/node_modules/firebase-tools/lib/deploy/functions/runtimes/supported/types.js | `nodejs24: { friendly: "Node.js 24", status: "GA", deprecationDate: "2028-04-30", decommissionDate: "2028-10-31" }`; `nodejs26` is beta. |

## Claims

- C1 (Q1): Node 24 (`nodejs24`) is a GA Cloud Functions runtime in firebase-tools 15.37.0, the version this repo already uses, and is supported until 2028-10-31. [S2, S16]
- C2 (Q1): The runtime is selected by `engines.node` in `functions/package.json` or by `runtime` in `firebase.json`, which takes precedence. [S1]
- C3 (Q1): Node 20 was decommissioned on 2026-10-30 and Node 22 is decommissioned on 2027-10-31. [S2]
- C4 (Q2): The current SDKs are `firebase-functions` 7.4.0 and `firebase-admin` 14.6.0 (Node >= 22). [S12]
- C5 (Q2): 2nd-gen callables are defined with `onCall` from `firebase-functions/https` and fail with `HttpsError`. [S5]
- C6 (Q3): With `enforceAppCheck: true`, requests with missing or invalid App Check tokens are rejected. [S3, S6]
- C7 (Q3): `consumeAppCheckToken` adds replay protection at the cost of a network round trip, is beta and Node-only, and requires limited-use tokens on the client. [S3, S6]
- C8 (Q3): The Android debug provider is for debug builds; its token is read from logcat and registered in the console. [S11]
- C9 (Q4): Secrets are declared with `defineSecret`, bound with the `secrets` option and read with `.value()`; changes need a redeploy. The emulator reads local values from `.secret.local`. [S4, S8]
- C10 (Q5): Cloud Functions requires the Blaze plan; 2M invocations and 400K GB-seconds per month are free. Secret Manager's free tier is 6 active versions and 10,000 access operations per month. [S4, S9]
- C11 (Q6): `onCall` handlers can be unit-tested offline with `firebase-functions-test` (`test.wrap`). [S7]
- C12 (Q6): `firebase-functions-test` 3.5.0 declares peer `firebase-admin` only up to ^13 and requires `jest` >= 28, so it does not fit `firebase-admin` 14 or the repo's `node --test` convention without a version pin or a different test seam. [S12]
- C13 (Q7): With BoM 35.2.0 the app uses the main `firebase-functions` artifact (23.0.0); KTX artifacts are gone. A non-default region needs `getInstance(app, region)`; errors arrive as `FirebaseFunctionsException` with code, message and details. [S5, S10]
- C14 (Q7): The Android emulator reaches the Functions emulator at `10.0.2.2:5001`, which needs a cleartext allowance on API 28+. [S8]
- C15 (Q8): Google Books Volumes search requires an API key or an access token, but no user authentication. Keys support restrictions. [S13]
- C16 (Q9): Open Library allows 1 request/s unidentified and 3 requests/s with a contact User-Agent, expects caching and forbids bulk download. [S14]
- C17 (Q10): Firestore TTL policies delete expired documents within about 24 hours, billed as deletes, so they suit rate-limit document cleanup but cannot enforce the window by themselves. [S15]

## Contradictions, uncertainty and freshness

- Node 24: the Firebase manage-functions page (S1) still lists only Node 22/20/18, while the Cloud runtime table (S2) and the installed firebase-tools (S16) list Node 24 as GA. S16 is the code that deploys, so it is treated as authoritative; S1 is likely stale.
- Freshness: all pages were fetched on 2026-12-09; the Android release notes (S10) were read only in part.
- Fetch summaries came from a small model; excerpts are paraphrase-level except the quoted lines.

## Gaps (no claims made)

- Whether the Functions emulator enforces App Check (not documented on the fetched pages). Working assumption for design: it does not, so enforcement must be tested at the handler level.
- Google Books quotas with a key, and whether IP restriction is practical for Cloud Functions egress.
- Whether Open Library accepts proxying from cloud egress IPs; S14 only asks clients not to spread requests across many IPs.
- No official per-user rate-limit guide for callables; Firestore transaction and per-document write limits were seen only in search snippets.
- `HttpsOptions` details (`maxInstances`, `minInstances`, `region`, `timeoutSeconds`) and the full `FirebaseFunctionsException` code list were not fetched.

## Product choices (non-authoritative)

- Runtime: Node 24 (matches `.nvmrc`, GA, longest support) vs Node 22.
- `consumeAppCheckToken` on or off.
- Whether the proxy sends a contact User-Agent to Open Library (needed for 3 requests/s, and the function's shared egress makes the budget global, not per device).
- Rate-limit window and limit per user; server-side caching now or later, given that Open Library expects caching.
- Test seam: pin `firebase-admin` 13 to use `firebase-functions-test`, or test the handler logic directly with `node --test` and injected `request.auth` / `request.app`.
