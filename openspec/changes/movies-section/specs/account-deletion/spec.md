# Delta for Account Deletion

Issue #11 (S4 "Colección movies aparte", S6 "distintas listas, separadas"): the new personal `movies` collection and movie lists must be removed like books and book lists.

Note: the paused change `openspec/changes/metadata-proxy/` (#29) also modifies "Data and Account Removed" (rate-limit record). Whichever change archives second MUST merge both deltas instead of replacing one with the other.

## MODIFIED Requirements

### Requirement: Data and Account Removed

On confirmed deletion the system MUST delete all of the user's personal books, personal movies and user data, then the authentication account; afterwards no data of that user MUST remain readable.
(Previously: named only the personal books.)

#### Scenario: Full deletion
- GIVEN a user with personal books
- WHEN deletion completes
- THEN the books and the auth user no longer exist and signing in with the old credentials fails

#### Scenario: Movies deleted
- GIVEN a user with personal movies
- WHEN deletion completes
- THEN no document remains under `users/{uid}/movies`

#### Scenario: Return to sign-in
- GIVEN deletion completed
- WHEN the UI updates
- THEN the local cache is cleared and the sign-in screen is shown

### Requirement: Shared List Handling on Deletion

On deletion the system MUST remove the user from every list they belong to, of either kind, and MUST delete every invite code the user created. A list whose sole member is the deleted user MUST be deleted with its copies (books or movies), invite codes and member entries. In every other list, the lists and all copies, including copies the user added, MUST remain available to the remaining members, and those copies MUST hold no data identifying the deleted user.
(Previously: lists held only book copies.)

#### Scenario: Member of a list
- GIVEN the user and B are members of a list
- WHEN the user's account is deleted
- THEN B still sees the list and its books and the user is no longer a member

#### Scenario: Sole-member list deleted
- GIVEN the user is the only member of a list
- WHEN the user's account is deleted
- THEN the list, its copies, invite codes and member entries no longer exist

#### Scenario: Sole-member movie list deleted
- GIVEN the user is the only member of a movie list with movie copies
- WHEN the user's account is deleted
- THEN the list, its movie copies, invite codes and member entries no longer exist

#### Scenario: Movie list kept for others
- GIVEN the user and B are members of a movie list where the user added a movie
- WHEN the user's account is deleted
- THEN B still sees the list and that movie, and the movie contains no identifying data of the deleted user

#### Scenario: Copies added by the user remain
- GIVEN the user added a copy to a list that B also belongs to
- WHEN the user's account is deleted
- THEN B still sees that copy and it contains no identifying data of the deleted user

#### Scenario: User's invites deleted
- GIVEN the user created invite codes for lists that remain
- WHEN the user's account is deleted
- THEN those invite codes no longer exist
