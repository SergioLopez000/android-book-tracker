# Delta for Movie Library

Issue #13. S6: "Given a review, when it is displayed, then it is rendered as plain text (no HTML/Markdown interpretation, no auto-linked URLs that open without confirmation)."; S15 (guard test: "una URL en una reseña no es clickeable").

## ADDED Requirements

### Requirement: Movie Review Shown as Plain Text

The review shown in a Watched row ("List Movies") MUST be rendered as plain text exactly as stored: HTML tags, Markdown marks and URLs MUST be shown as typed and MUST NOT be interpreted, styled or turned into links (S6). A URL inside a review MUST NOT be clickable on its own and MUST NOT open a browser or any other app; tapping it MUST do what tapping anywhere else on the row does (open the movie's edit form). A guard test MUST pin this (S15).

#### Scenario: URL is not a link
- GIVEN a watched movie with the review "See https://example.com and <b>bold</b> **star**"
- WHEN the Watched tab is shown
- THEN the row shows exactly "See https://example.com and <b>bold</b> **star**", the text carries no link, and it has no click action of its own

#### Scenario: Tapping the URL opens the edit form
- GIVEN that row
- WHEN the user taps the URL in the review
- THEN the movie's edit form is requested and no other app or browser is started
