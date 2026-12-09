# Delta for Account Deletion

## MODIFIED Requirements

### Requirement: Data and Account Removed
On confirmed deletion the system MUST delete all of the user's personal books and user data, then the authentication account; afterwards no data of that user MUST remain readable. Once the authentication account is deleted, a server-side function triggered by the Firebase Auth user deletion MUST delete the user's metadata rate-limit record `metadataRateLimits/{uid}`. A time-to-live policy on that document MUST act as a backstop if the trigger does not run. Deleting a record that does not exist MUST NOT be an error.
(Previously: did not cover the server-held metadata rate-limit record.)

#### Scenario: Full deletion
- GIVEN a user with personal books
- WHEN deletion completes
- THEN the books and the auth user no longer exist and signing in with the old credentials fails

#### Scenario: Return to sign-in
- GIVEN deletion completed
- WHEN the UI updates
- THEN the local cache is cleared and the sign-in screen is shown

#### Scenario: Rate-limit record removed
- GIVEN a user who used the metadata search and has a `metadataRateLimits/{uid}` record
- WHEN the authentication account is deleted
- THEN the server-side function removes `metadataRateLimits/{uid}`

#### Scenario: No record to remove
- GIVEN a user who never used the metadata search and has no rate-limit record
- WHEN the authentication account is deleted
- THEN the function completes without error

#### Scenario: Backstop expiry
- GIVEN the trigger did not remove the record
- WHEN the time-to-live on the document elapses
- THEN the record is removed automatically
