# Delta for Metadata Proxy

## ADDED Requirements

### Requirement: Authenticated Callable Contract
The system MUST expose a single server-side callable named `searchBookMetadata`, deployed in region `europe-southwest1`, that searches book metadata on behalf of the app. The callable MUST reject any request that carries no signed-in user identity, and MUST NOT perform any provider call or rate-limit accounting for such a request. A rejection for missing identity MUST use the controlled `unauthenticated` error code, distinct from provider and rate-limit errors.

#### Scenario: Signed-in user is served
- GIVEN a request with a signed-in user identity, a valid App Check token and valid input
- WHEN the callable runs
- THEN it returns mapped search results

#### Scenario: Unauthenticated request rejected
- GIVEN a request with no signed-in user identity
- WHEN the callable runs
- THEN it rejects with the `unauthenticated` error AND no provider request is made

#### Scenario: Callable name and region
- GIVEN the deployed functions
- WHEN the callable definition is inspected
- THEN the callable is named `searchBookMetadata` and its region is `europe-southwest1`

### Requirement: App Check Enforcement
The callable MUST enforce App Check: a request without a valid App Check token MUST be rejected before any provider request is made. The platform rejects the request before the handler runs, and the client observes the same `unauthenticated` error code as for a missing user identity. The enforcement MUST NOT be skippable by a client-supplied flag or parameter.

#### Scenario: Missing App Check token
- GIVEN a signed-in user whose request carries no App Check token
- WHEN the callable runs
- THEN it rejects with the `unauthenticated` error AND no provider request is made AND no rate-limit accounting occurs

#### Scenario: Invalid App Check token
- GIVEN a signed-in user whose request carries an invalid or expired App Check token
- WHEN the callable runs
- THEN it rejects with the `unauthenticated` error AND no provider request is made AND no rate-limit accounting occurs

#### Scenario: Enforcement not skippable
- GIVEN a request carrying a client-supplied flag or parameter that claims to skip App Check
- WHEN the callable runs without a valid App Check token
- THEN it is still rejected

### Requirement: Per-User Rate Limit
The callable MUST limit the number of accepted requests per signed-in user within a rolling or fixed time window. The window length and the maximum request count MUST be configurable limits, satisfied by named constants in code; this specification fixes no numeric values. A request over the limit MUST be rejected with the `resource-exhausted` error before any provider request is made. One user exceeding the limit MUST NOT reduce the allowance of any other user. The per-user rate-limit state MUST live in the Firestore document `metadataRateLimits/{uid}` and MUST be written only by the server through the Admin SDK; clients have no access to it (see `firestore-security-rules`).

#### Scenario: Within the limit
- GIVEN a user who has made fewer requests than the configured maximum in the current window
- WHEN the user calls the callable
- THEN the request is served

#### Scenario: Over the limit
- GIVEN a user who has already made the configured maximum number of requests in the current window
- WHEN the user calls the callable again
- THEN it rejects with the `resource-exhausted` error AND no provider request is made

#### Scenario: Limits are named constants
- GIVEN the window length and the maximum request count
- WHEN the callable source is inspected
- THEN each is defined as a named constant rather than an inline literal, and changing a constant changes the applied limit without changing the callable's behavior contract

#### Scenario: State stored per user
- GIVEN an accepted request from user A
- WHEN the rate-limit accounting is persisted
- THEN it is written to `metadataRateLimits/{uid}` for A through the Admin SDK and no other user's record changes

#### Scenario: Users are independent
- GIVEN user A is over the limit and user B is not
- WHEN user B calls the callable
- THEN user B's request is served

### Requirement: Input Validation
The callable MUST validate the search input before any provider request. The query MUST be a string, MUST be trimmed of surrounding whitespace, and MUST have a length within configured lower and upper bounds after trimming. A request that violates validation MUST be rejected with the `invalid-argument` error. The callable MUST NOT accept a URL, host, path, endpoint or arbitrary provider parameter from the client, and MUST ignore or reject unknown fields.

#### Scenario: Query is trimmed
- GIVEN the query "  dune  "
- WHEN the callable validates it
- THEN the provider is queried with "dune"

#### Scenario: Empty or too-short query
- GIVEN a query that is empty or whitespace-only after trimming, or shorter than the lower bound
- WHEN the callable runs
- THEN it rejects with the `invalid-argument` error AND no provider request is made

#### Scenario: Too-long query
- GIVEN a query longer than the upper bound
- WHEN the callable runs
- THEN it rejects with the `invalid-argument` error AND no provider request is made

#### Scenario: Non-string query
- GIVEN a request whose query is missing or not a string
- WHEN the callable runs
- THEN it rejects with the `invalid-argument` error

#### Scenario: Client-supplied URL rejected
- GIVEN a request that includes a URL, host or provider parameter chosen by the client
- WHEN the callable runs
- THEN the client-supplied value is never used to build the provider request

### Requirement: Provider Allowlist
The callable MUST call only the Google Books Volumes search endpoint. The provider request, including its endpoint and every query parameter, MUST be built on the server from validated input. No other host, endpoint or HTTP method MUST be reachable through the callable.

#### Scenario: Only the Volumes endpoint is called
- GIVEN any accepted request
- WHEN the callable calls the provider
- THEN the only outbound request is a search against the Google Books Volumes endpoint with server-built parameters

#### Scenario: Special characters in the query
- GIVEN a query containing characters meaningful in URLs (such as `&`, `?`, `#` or `/`)
- WHEN the provider request is built
- THEN the characters are encoded as query data AND cannot alter the endpoint or add parameters

### Requirement: Secret Handling
The provider API key MUST be read from Secret Manager at runtime and MUST NOT be present in the repository, the app, a client request or a client response. The key MUST NOT be written to any log, including error logs and request-failure details. A provider error MUST NOT surface the provider request URL or key to the client.

#### Scenario: Key absent from responses
- GIVEN any successful or failed call
- WHEN the response returned to the client is inspected
- THEN it contains neither the key nor a provider URL carrying it

#### Scenario: Key absent from logs
- GIVEN a provider failure that is logged
- WHEN the log output is inspected
- THEN it does not contain the key value

#### Scenario: Key missing at runtime
- GIVEN the secret is unavailable when the callable runs
- WHEN a valid request is made
- THEN the callable rejects with the `unavailable` error (an empty or missing key counts as unavailable) AND does not disclose why

### Requirement: Response Mapping
The callable MUST return only the fields the app needs for a search result: title, author and cover URL, plus the fields required to identify a result for selection. It MUST NOT forward the raw provider payload. A provider item that lacks a title MUST be omitted from the results, and missing optional fields MUST be absent from the returned item (not null, not empty placeholders) rather than failing the call. A provider response with no items MUST yield an empty result list, not an error.

#### Scenario: Provider items mapped
- GIVEN the provider returns volumes with title, authors and image links
- WHEN the callable maps them
- THEN each result carries title, author and cover URL only, with no raw provider fields

#### Scenario: Optional fields missing
- GIVEN a provider volume with a title but no authors and no cover
- WHEN it is mapped
- THEN it is returned with those fields absent AND the call succeeds

#### Scenario: Item without title omitted
- GIVEN the provider returns two volumes and one lacks a title
- WHEN the callable maps them
- THEN only the volume with a title is returned AND the call succeeds

#### Scenario: Zero items
- GIVEN the provider returns no items
- WHEN the callable maps the response
- THEN it returns an empty result list and no error

### Requirement: Controlled Error Codes
The callable MUST map every failure to exactly one of a closed set of five controlled error codes:
- `unauthenticated`: no signed-in user, or App Check rejected (the platform rejects App Check before the handler, so both share this code);
- `invalid-argument`: input validation failed;
- `resource-exhausted`: the user is rate limited;
- `unavailable`: provider failure (network error, timeout, non-success status or unparseable payload) or the server key missing or empty at runtime;
- `internal`: any unexpected failure.

An unexpected internal failure MUST map to `internal` and MUST NOT leak internal detail, stack traces or the key to the client.

#### Scenario: Provider non-success status
- GIVEN the provider responds with a non-success status
- WHEN the callable handles it
- THEN it rejects with the `unavailable` error

#### Scenario: Provider timeout or network error
- GIVEN the provider request times out or cannot connect
- WHEN the callable handles it
- THEN it rejects with the `unavailable` error

#### Scenario: Unparseable provider payload
- GIVEN the provider returns a body that cannot be parsed
- WHEN the callable handles it
- THEN it rejects with the `unavailable` error

#### Scenario: Unexpected failure
- GIVEN an unexpected internal exception
- WHEN the callable rejects
- THEN the client receives the `internal` error without stack trace or internal message

#### Scenario: Closed code set
- GIVEN any failure path of the callable
- WHEN the error code returned to the client is inspected
- THEN it is one of `unauthenticated`, `invalid-argument`, `resource-exhausted`, `unavailable` or `internal`
