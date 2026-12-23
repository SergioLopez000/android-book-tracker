## Capability: book-metadata-lookup

### Purpose
Search Open Library, falling back to Google Books, to autofill entry fields; degrade gracefully to manual entry.

### Requirement: Search Open Library First
The system MUST query Open Library as the primary metadata source for a title search. Open Library MUST be queried directly from the app, not through the metadata proxy, and MUST NOT require a signed-in user.
(Previously: did not state that Open Library is direct and independent of sign-in.)

#### Scenario: Open Library returns matches
- GIVEN the user searches a title with network available
- WHEN Open Library returns one or more results
- THEN those results are shown for selection and Google Books is not queried

#### Scenario: Open Library works while signed out
- GIVEN no user is signed in
- WHEN the user searches a title
- THEN Open Library is queried directly and its results are shown

### Requirement: Fallback to Google Books
The system MUST query Google Books when Open Library returns no results or fails. The Google Books query MUST go through the authenticated metadata-proxy callable and MUST be attempted only when a user is signed in. The app MUST NOT contain a Google Books API key and MUST NOT call the Google Books provider directly.
(Previously: queried Google Books directly with no sign-in condition.)

#### Scenario: Open Library empty, Google Books has match
- GIVEN Open Library returns zero results for a search AND a user is signed in
- WHEN the fallback triggers
- THEN the callable is invoked AND its Google Books results are shown for selection

#### Scenario: Open Library fails, fallback used
- GIVEN Open Library fails AND a user is signed in
- WHEN the fallback triggers
- THEN the callable is invoked AND its results are shown for selection

#### Scenario: Signed out skips the fallback
- GIVEN Open Library returns zero results AND no user is signed in
- WHEN the fallback would trigger
- THEN the callable is not invoked AND the search ends with no results without error

#### Scenario: No provider key in the app
- GIVEN the release build of the app
- WHEN its contents are inspected for a Google Books API key
- THEN none is present

### Requirement: Autofill Editable Fields
The system MUST map a selected result's title, author and cover URL into the form without locking them.

#### Scenario: Selection prefills form
- GIVEN the user picks a search result
- WHEN the form loads
- THEN title/author/cover are prefilled and the user can still edit any field before saving

### Requirement: Graceful Degradation
The system MUST fall back to manual entry, never blocking the form, when lookup fails or has no match. A failure of the metadata-proxy callable (provider failure, rate limit, invalid input, App Check rejection, unauthenticated rejection, timeout, or device offline) MUST be treated as an empty fallback result, MUST NOT crash the app, and MUST NOT block manual entry.
(Previously: covered only Open Library and direct Google Books failures.)

#### Scenario: No results from either source
- GIVEN both Open Library and Google Books return zero results
- WHEN the search completes
- THEN a "no matches" message is shown AND the manual entry form remains usable

#### Scenario: Network failure during lookup
- GIVEN the device loses connectivity mid-search
- WHEN the search request fails
- THEN an error message is shown AND the user can proceed with manual entry without the app blocking or crashing

#### Scenario: Callable failure degrades to empty
- GIVEN Open Library returned no results AND the callable fails with any controlled error
- WHEN the search completes
- THEN the fallback yields no results AND the manual entry form remains usable without a crash

#### Scenario: App Check rejection degrades to empty
- GIVEN Open Library returned no results AND the callable rejects the request for App Check
- WHEN the search completes
- THEN the fallback yields no results AND the manual entry form remains usable

#### Scenario: Offline fallback
- GIVEN Open Library fails because the device is offline
- WHEN the fallback is attempted and the callable cannot be reached
- THEN the search ends without crashing AND manual entry remains usable
