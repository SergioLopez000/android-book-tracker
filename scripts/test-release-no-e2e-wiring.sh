#!/usr/bin/env bash
# Proves the e2e in-memory wiring (E2eApp, InMemory* services) exists only in the
# e2e build type: not in shared, debug or release sources, not in the debug or
# release compiled classes, and not in their merged manifests. The e2e variant is
# the positive control so the searches cannot pass vacuously. Needs the Android
# SDK and Gradle; no emulator and no network beyond the Gradle cache.
set -euo pipefail

root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
pattern="E2eApp|InMemoryAuthGateway|InMemoryBookRepository"
kotlinc_out="$root/app/build/intermediates/built_in_kotlinc"
manifests="$root/app/build/intermediates/merged_manifest"

failures=0
fail() {
  echo "FAIL: $1"
  failures=$((failures + 1))
}

# Prints the files under the given paths whose content matches the wiring pattern.
hits_in() {
  grep -rlE --include='*.kt' --include='*.java' --include='*.class' --include='*.xml' \
    "$pattern" "$@" 2>/dev/null || true
}

# --- Sources: the wiring lives only in app/src/e2e ---
for dir in "$root/app/src/main" "$root/app/src/debug" "$root/app/src/release"; do
  if [[ -d "$dir" ]]; then
    hits="$(hits_in "$dir")"
    if [[ -n "$hits" ]]; then
      fail "e2e wiring referenced outside app/src/e2e: ${hits//$'\n'/, }"
    fi
  fi
done

# --- Build the variants (assembleRelease proves the release APK still builds) ---
(cd "$root" && ./gradlew --quiet :app:assembleRelease :app:compileDebugKotlin :app:processDebugMainManifest \
  :app:compileE2eKotlin :app:processE2eMainManifest)

# --- Bytecode and merged manifests of release and debug carry no wiring ---
for variant in release debug; do
  title="$(tr '[:lower:]' '[:upper:]' <<<"${variant:0:1}")${variant:1}"
  classes="$kotlinc_out/$variant/compile${title}Kotlin/classes"
  manifest="$manifests/$variant/process${title}MainManifest/AndroidManifest.xml"
  for path in "$classes" "$manifest"; do
    if [[ ! -e "$path" ]]; then
      echo "FAIL: build output not found: $path"
      exit 1
    fi
  done
  hits="$(hits_in "$classes" "$manifest")"
  if [[ -n "$hits" ]]; then
    fail "$variant references the e2e wiring: ${hits//$'\n'/, }"
  fi
done

# --- Positive control: the e2e variant must carry the wiring ---
e2e_classes="$kotlinc_out/e2e/compileE2eKotlin/classes"
e2e_manifest="$manifests/e2e/processE2eMainManifest/AndroidManifest.xml"
if ! grep -q 'com.librosleidos.E2eApp' "$e2e_manifest" 2>/dev/null; then
  fail "positive control: the e2e manifest does not declare E2eApp"
fi
if [[ -z "$(hits_in "$e2e_classes")" ]]; then
  fail "positive control: the e2e classes do not contain the wiring"
fi

# --- App Check: only debug-like variants may carry the debug provider (spec FSR App Check Enforcement) ---
appcheck_debug="DebugAppCheckProviderFactory"
if grep -rlq "$appcheck_debug" "$kotlinc_out/release/compileReleaseKotlin/classes" 2>/dev/null; then
  fail "release registers the App Check debug provider"
fi
for variant in debug e2e; do
  title="$(tr '[:lower:]' '[:upper:]' <<<"${variant:0:1}")${variant:1}"
  if ! grep -rlq "$appcheck_debug" "$kotlinc_out/$variant/compile${title}Kotlin/classes" 2>/dev/null; then
    fail "positive control: $variant does not register the App Check debug provider"
  fi
done
if ! grep -rlq "PlayIntegrityAppCheckProviderFactory" "$kotlinc_out/release/compileReleaseKotlin/classes" 2>/dev/null; then
  fail "release does not register the Play Integrity App Check provider"
fi

# --- The release manifest declares the real application class ---
if ! grep -q 'com.librosleidos.LibrosLeidosApp' "$manifests/release/processReleaseMainManifest/AndroidManifest.xml"; then
  fail "release manifest does not declare LibrosLeidosApp"
fi

if [[ "$failures" -gt 0 ]]; then
  echo "$failures release e2e-wiring check(s) failed"
  exit 1
fi
echo "release e2e-wiring checks passed"
