# Rating Scale Specification

## Purpose

Display and input of the optional 1–10 book rating: a band badge (color, shape and fill by band, number always written), an unrated state, a stepped slider with a large readout and a "Clear" action, and their accessibility text. Replaces `star-rating` (S4: "Replaces the `StarRating` component"). Chosen design: `design/rating-scale/02-insignia-por-tramo.html`. All copy is English (S7: "en ingles").

## Requirements

### Requirement: Rating Band Badge
The system MUST render a book's rating as a badge whose color, shape and fill encode its band, with the number always written (S5): 1–4 red outline, 5–7 blue fill, 8–10 green solid pill ("rojo para notas bajas y verdes para notas buenas"; mid band "azul"). The badge MUST show the number followed by "/10". Color MUST NOT be the only signal: each band also has its own shape and fill. Bands MUST have no names anywhere in the UI or in accessibility text (S6: "sin nombres"). The badge MUST be used in the book list rows and the shared-list detail rows.

#### Scenario: Low band
- GIVEN a book rated 3
- WHEN its row is displayed
- THEN the badge shows "3" and "/10" in the low-band red, as an outline with no fill

#### Scenario: Mid band
- GIVEN a book rated 6
- WHEN its row is displayed
- THEN the badge shows "6" and "/10" on a blue filled rounded square

#### Scenario: High band
- GIVEN a book rated 10
- WHEN its row is displayed
- THEN the badge shows "10" and "/10" on a green solid pill

#### Scenario: Band boundaries
- GIVEN books rated 1, 4, 5, 7, 8 and 10
- WHEN their rows are displayed
- THEN 1 and 4 use the low band, 5 and 7 the mid band, and 8 and 10 the high band

#### Scenario: Same badge in a shared list
- GIVEN a shared list containing a book rated 6
- WHEN the list detail is displayed
- THEN the row shows the same mid-band badge as the book list

### Requirement: Unrated Display
A book without a rating MUST show a neutral dashed badge containing "—", never a band color (L7).

#### Scenario: Unrated row
- GIVEN a book with no rating
- WHEN its row is displayed in the book list or a shared list
- THEN a neutral dashed badge with "—" is shown and no band color is used

### Requirement: Rating Accessibility Text
The badge MUST expose a single accessibility description: "Rating N of 10" for a rated book (S6: TalkBack "Rating 7 of 10") and "Not rated" for an unrated book (L7). No band name MUST be announced.

#### Scenario: Rated announcement
- GIVEN a book rated 7
- WHEN TalkBack focuses its badge
- THEN it announces "Rating 7 of 10" and nothing else about the band

#### Scenario: Unrated announcement
- GIVEN a book with no rating
- WHEN TalkBack focuses its badge
- THEN it announces "Not rated"

### Requirement: Stepped Slider Input
The edit screen MUST set the rating with a stepped slider from 1 to 10 in steps of 1 and a large readout of the value, with the decorative range labels "1–4", "5–7" and "8–10" under the track in their band colors (hidden from TalkBack); the list screen MUST NOT show a band legend (user decision, 2026-12-09) (S2: "a numeric selector (stepped slider 1–10 with a large readout) sets the value and TalkBack announces \"7 of 10\""). The slider MUST announce its value as "N of 10". The readout MUST show the number followed by "/10" in the badge style of its band and MUST NOT be announced separately from the slider. Every value the slider produces MUST be an integer 1..10.

#### Scenario: Set a value
- GIVEN the edit screen
- WHEN the user moves the slider to 7
- THEN the form value is 7 AND the readout shows "7" and "/10" in the mid band AND TalkBack announces "7 of 10"

#### Scenario: Bounds
- GIVEN the slider
- WHEN the user moves it to either end
- THEN the value is 1 or 10, and no value outside 1..10 or between steps can be produced

#### Scenario: Readout follows the band
- GIVEN the slider is at 4
- WHEN the user moves it to 8
- THEN the readout changes from the low-band style to the high-band style

### Requirement: Empty Rating and Clear
A new book's rating MUST start empty and the book MUST be savable without a rating (S8: "que arranque vacia y se pueda guardar vacia"). When empty, the readout MUST show "—" and "/10" with the text "Not rated", the slider MUST show no thumb and no fill, and it MUST announce "Not rated". The first tap or drag on the slider MUST set a value. When a rating is set, a "Clear" action (accessibility label "Clear rating") MUST be shown; it MUST empty the rating (L7) and return focus to the slider. An existing book opens with its stored rating, or empty if it has none.

#### Scenario: New book starts empty
- GIVEN the user opens the add-book screen
- WHEN it renders
- THEN the readout shows "—" and "Not rated", the slider has no thumb, and TalkBack announces "Not rated"

#### Scenario: First tap from empty
- GIVEN an empty rating
- WHEN the user taps the slider at the stop for 3
- THEN the rating becomes 3

#### Scenario: Clear empties the rating
- GIVEN the rating is 7
- WHEN the user activates "Clear"
- THEN the rating is empty, the readout shows "—" and "Not rated", "Clear" is hidden, and focus is on the slider

#### Scenario: Save without a rating
- GIVEN an empty rating and a valid title
- WHEN the user saves
- THEN the book is saved without a rating and no rating error is shown

#### Scenario: Unrated book opens empty
- GIVEN a stored book with no rating
- WHEN the user opens it for editing
- THEN the rating control is empty
