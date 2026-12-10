## Capability: app-theme

### Purpose
App-wide dark Material3 theme applied at the composition root.

### Requirement: Apply Custom Dark Color Scheme
The system MUST apply a custom dark Material3 `ColorScheme` and `Typography` at the composition root; no screen MUST fall back to stock `MaterialTheme` defaults or a light scheme.

#### Scenario: App launches under dark theme
- GIVEN the app is launched
- WHEN the library screen renders
- THEN every surface, text and control uses the custom dark color scheme

#### Scenario: Theme consistent across screens
- GIVEN the user navigates from list to edit screen
- WHEN the edit screen renders
- THEN it uses the same dark color scheme, not Compose defaults

### Requirement: Rating Band Colors
The theme MUST provide dedicated rating band colors, because the Material3 dark scheme has no success or info role (S5: red for low, blue for mid, green for good ratings). The dark values MUST be: low `#FFB4AB` (number, border, slider track and thumb); mid container `#3D70B2` with content `#FFFFFF`, mid line `#9ECAFF` (slider track, thumb, chip border); high `#8FD69A` (fill, slider track and thumb) with content `#00391A`. The unrated badge MUST use the scheme's `outline` for its dashed border and `onSurfaceVariant` for "—". Components MUST read these colors from the theme, not from literals. No light variant is added (the app is dark-only).

#### Scenario: Band colors from the theme
- GIVEN the app under its dark theme
- WHEN a badge for ratings 3, 6 and 9 renders
- THEN their colors are the low, mid and high theme tokens above

#### Scenario: Contrast
- GIVEN the dark background `#141218` and surface container `#211F26`
- WHEN the band tokens are checked
- THEN each text color meets at least 4.5:1 against its background and each non-text indicator at least 3:1, as in the design 02 contrast table
