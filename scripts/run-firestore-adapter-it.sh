#!/usr/bin/env bash
# Runs the emulator integration tests (every *EmulatorIT: the book, shared-list and
# invite adapters) against the Firebase emulators and the real rules.
# The tests are skipped without the emulator hosts, so the default
# `./gradlew :app:testDebugUnitTest` never needs an emulator. Needs `npm ci` in
# firebase/ and a JDK 21 for firebase-tools; Gradle keeps running on the current JAVA_HOME.
#
#   EMULATOR_JAVA_HOME=/path/to/jdk-21 bash scripts/run-firestore-adapter-it.sh
set -euo pipefail

root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
emulator_java_home="${EMULATOR_JAVA_HOME:?set EMULATOR_JAVA_HOME to a JDK 21 home}"
gradle_java_home="${JAVA_HOME:-}"

cd "$root"
# The single quotes are literal: the inner command runs in its own shell.
# shellcheck disable=SC2016
JAVA_HOME="$emulator_java_home" firebase/node_modules/.bin/firebase emulators:exec \
  --only firestore,auth --project demo-libros \
  "${gradle_java_home:+JAVA_HOME='$gradle_java_home' }./gradlew :app:cleanTestDebugUnitTest :app:testDebugUnitTest --tests '*EmulatorIT' --no-build-cache"
