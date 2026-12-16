# Delta for Metadata Proxy

## ADDED Requirements

### Requirement: Authenticated Callable Contract
The system MUST expose a server-side callable named `searchBookMetadata`, deployed in region `europe-southwest1`, that searches book metadata on behalf of the app, and a second callable `searchMovieMetadata` (see "Movie Search Callable"). Every requirement of this capability applies to both callables unless it names one of them. The callable MUST reject any request that carries no signed-in user identity, and MUST NOT perform any provider call or rate-limit accounting for such a request. A rejection for missing identity MUST use the controlled `unauthenticated` error code, distinct from provider and rate-limit errors.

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
`searchBookMetadata` MUST call only the Google Books Volumes search endpoint. The provider request, including its endpoint and every query parameter, MUST be built on the server from validated input. No other host, endpoint or HTTP method MUST be reachable through the callable.

#### Scenario: Only the Volumes endpoint is called
- GIVEN any accepted request
- WHEN the callable calls the provider
- THEN the only outbound request is a search against the Google Books Volumes endpoint with server-built parameters

#### Scenario: Special characters in the query
- GIVEN a query containing characters meaningful in URLs (such as `&`, `?`, `#` or `/`)
- WHEN the provider request is built
- THEN the characters are encoded as query data AND cannot alter the endpoint or add parameters

### Requirement: Secret Handling
Each provider credential (the Google Books key for `searchBookMetadata`, the TMDB read-access token for `searchMovieMetadata`) MUST be read from Secret Manager at runtime, MUST be bound only to its own callable, and MUST NOT be present in the repository, the app, a client request or a client response. The key MUST NOT be written to any log, including error logs and request-failure details. A provider error MUST NOT surface the provider request URL or key to the client.

#### Scenario: Key absent from responses
- GIVEN any successful or failed call
- WHEN the response returned to the client is inspected
- THEN it contains neither the key nor a provider URL carrying it

#### Scenario: Key absent from logs
- GIVEN a provider failure that is logged
- WHEN the log output is inspected
- THEN it does not contain the key value

#### Scenario: Credentials bound per callable
- GIVEN the deployed callables
- WHEN their secret bindings are inspected
- THEN `searchBookMetadata` binds only the Google Books key AND `searchMovieMetadata` binds only the TMDB token

#### Scenario: Key missing at runtime
- GIVEN the secret is unavailable when the callable runs
- WHEN a valid request is made
- THEN the callable rejects with the `unavailable` error (an empty or missing key counts as unavailable) AND does not disclose why

### Requirement: Response Mapping
`searchBookMetadata` MUST return only the fields the app needs for a search result: title, author and cover URL, plus the fields required to identify a result for selection. It MUST NOT forward the raw provider payload. A provider item that lacks a title MUST be omitted from the results, and missing optional fields MUST be absent from the returned item (not null, not empty placeholders) rather than failing the call. A provider response with no items MUST yield an empty result list, not an error.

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

### Requirement: Movie Search Callable
The system MUST expose a server-side callable named `searchMovieMetadata`, deployed in region `europe-southwest1`, that searches movie metadata on TMDB on behalf of the app. It MUST take the same request shape and validation as `searchBookMetadata` (`{ query }` only), MUST check the signed-in user, App Check, input and the rate limit in that order before any provider request, and MUST map every failure to the same closed set of five error codes. It MUST read the TMDB read-access token from Secret Manager and send it only in an `Authorization` header, never in a URL.

#### Scenario: Signed-in user is served
- GIVEN a signed-in user with a valid App Check token and the query "alien"
- WHEN `searchMovieMetadata` runs
- THEN it returns mapped movie results

#### Scenario: Unauthenticated request rejected
- GIVEN a request with no signed-in user identity
- WHEN `searchMovieMetadata` runs
- THEN it rejects with the `unauthenticated` error AND no TMDB request is made AND no rate-limit accounting occurs

#### Scenario: Missing App Check token
- GIVEN a signed-in user whose request carries no valid App Check token
- WHEN `searchMovieMetadata` runs
- THEN it rejects with the `unauthenticated` error AND no TMDB request is made

#### Scenario: Token missing at runtime
- GIVEN the TMDB secret is unavailable or empty
- WHEN a valid request is made
- THEN it rejects with the `unavailable` error without disclosing why

#### Scenario: Token never in a URL
- GIVEN any call to TMDB made by the callable
- WHEN the outbound request is inspected
- THEN the token is in the `Authorization` header only AND no URL, log line or client response contains it

### Requirement: TMDB Provider Allowlist
`searchMovieMetadata` MUST call only `https://api.themoviedb.org/3/search/movie` and `https://api.themoviedb.org/3/movie/{id}/credits` over HTTPS with the GET method. Every URL, parameter and header MUST be built on the server from validated input; the `{id}` MUST be a positive integer taken from a TMDB search result and validated before use. No other host, path or method MUST be reachable. The query MUST be encoded as data.

#### Scenario: Only the two TMDB endpoints are called
- GIVEN any accepted request
- WHEN the callable calls the provider
- THEN every outbound request is an HTTPS GET to `api.themoviedb.org` on the search or credits path above

#### Scenario: Special characters in the query
- GIVEN a query containing `&`, `?`, `#` or `/`
- WHEN the search URL is built
- THEN the characters are encoded as query data AND the host, path and parameter names are unchanged

#### Scenario: Hostile id from the provider
- GIVEN a search result whose `id` is not a positive integer (for example a string with a slash or `..`)
- WHEN the callable would fetch its credits
- THEN no credits request is made for it AND the result is returned without a director

### Requirement: TMDB Response Mapping
`searchMovieMetadata` MUST return at most 5 items, each carrying only `title`, and, when available, `year`, `director` and `posterUrl`, and MUST NOT forward raw TMDB fields. An item without a title MUST be omitted. `year` MUST be an integer from the first four digits of `release_date` and be omitted when it is missing, malformed or outside 1888 to the current year. `director` MUST be the name of the first crew member whose job is `Director`, taken from the credits of that movie, and MUST be omitted when absent or when its credits request failed (a credits failure MUST NOT fail the search). `posterUrl` MUST be built on the server as `https://image.tmdb.org/t/p/w185` plus the provider `poster_path`, only when that path matches `/` followed by letters, digits, `_` or `-` and a `.jpg` or `.png` extension; otherwise it MUST be omitted. Titles and director names MUST be truncated to 300 characters. Missing optional fields MUST be absent, not null. Provider data MUST be treated as untrusted input.

#### Scenario: Results mapped
- GIVEN TMDB returns a movie with title, release date, poster path and a credits list with a director
- WHEN the callable maps it
- THEN the item has title, year, director and a `posterUrl` starting with `https://image.tmdb.org/t/p/w185/` and no raw TMDB fields

#### Scenario: Optional fields missing
- GIVEN a movie with a title but no release date, no poster and no director
- WHEN it is mapped
- THEN the item has only `title` AND the call succeeds

#### Scenario: Credits failure tolerated
- GIVEN the credits request for one result fails or times out
- WHEN the callable maps the results
- THEN that item is returned without `director` AND the other items and the call succeed

#### Scenario: Hostile poster path
- GIVEN a `poster_path` such as `//evil.example/x.jpg`, `http://evil.example/x.jpg` or one containing `..` or a query
- WHEN it is mapped
- THEN `posterUrl` is omitted

#### Scenario: Cap and zero results
- GIVEN TMDB returns 20 results, or none
- WHEN the callable maps them
- THEN at most 5 items are returned, or an empty list without error

#### Scenario: Provider failure
- GIVEN TMDB answers the search with a non-success status, times out, or returns an unparseable body
- WHEN the callable handles it
- THEN it rejects with the `unavailable` error

### Requirement: Shared Per-User Rate Limit
Both callables MUST consume the same per-user allowance: one record `metadataRateLimits/{uid}` and the same named constants, so that using both callables cannot exceed the single limit. A request rejected before accounting (unauthenticated, invalid input) MUST NOT consume allowance.

#### Scenario: Allowance is shared
- GIVEN a user who used the whole allowance through `searchBookMetadata`
- WHEN the same user calls `searchMovieMetadata` in the same window
- THEN it rejects with the `resource-exhausted` error AND no TMDB request is made

#### Scenario: Rejected requests cost nothing
- GIVEN a user with allowance left who sends an invalid query to `searchMovieMetadata`
- WHEN the callable rejects it with `invalid-argument`
- THEN the user's remaining allowance is unchanged
