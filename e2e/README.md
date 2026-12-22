# Libros Leidos end-to-end suite

Appium (UiAutomator2) and WebdriverIO tests that drive the e2e APK on an Android emulator through Page Objects. Test data is synthetic and the suite needs no network.

## Setup

1. Use the pinned Node version: `nvm install && nvm use` (reads `/.nvmrc`, currently 24.22.3).
2. Install the exact locked dependencies: `cd e2e && npm ci`. The Appium driver is a local dependency; `wdio.conf.ts` sets `APPIUM_HOME` so Appium finds it. Nothing is downloaded at run time.
3. Build the e2e APK from the repository root: `./gradlew :app:assembleE2e`. The `e2e` build type exposes the test tags as resource ids and replaces authentication and book storage with in-memory services, so the app starts signed in as a synthetic user and needs no network.
4. Start an emulator (or connect a device) with `ANDROID_HOME` set, for example `emulator -avd <name> -no-window -no-audio`.

## Run

```
cd e2e
npm run e2e          # happy path, cancel flow, library search flow, movie section flow, statistics flow and want to read flow
npm run test:unit    # fast node:test suites (pins, config, tags, structure, evidence)
npm run typecheck    # tsc --noEmit
```

`E2E_APK_PATH=/path/to/app.apk npm run e2e` installs that APK instead of `app/build/outputs/apk/e2e/app-e2e.apk`. The app data is cleared before every test. To prove the suite works offline, run `adb shell cmd connectivity airplane-mode enable` first.

Results go to `e2e/allure-results` (JSON). A screenshot is attached only to failed tests. Render them with Allure 2.46.2: `allure generate e2e/allure-results -o e2e/allure-report --clean`.

## Layout

- `src/pages`: Page Objects and `tags.ts`, the mirror of the Kotlin test tags. Selectors live only here and in `src/support`.
- `src/tests`: specs (`*.e2e.ts`), written against Page Objects only.
- `src/support`, `src/data`: config, failure evidence and synthetic fixtures.

## Notes

- The rating is set with one coordinate tap on the single `book_edit_rating_slider` node, at the stop computed from its bounds (`left + inset + (width - 2 * inset) * (n - 1) / 9`, inset = half the 24 dp thumb). The readout is hidden from accessibility (the slider announces "n of 10"), so the page object checks that `book_edit_rating_clear_button` appeared and the exact value is asserted on the list badge ("Rating n of 10" / "Not rated", tag `book_list_rating_badge_<id>`). `clearRating()` taps the clear action.
- Pre-commit: lefthook runs `tsc --noEmit` when staged files match `e2e/**/*.ts`. If it reports missing dependencies, run `cd e2e && npm ci`.
