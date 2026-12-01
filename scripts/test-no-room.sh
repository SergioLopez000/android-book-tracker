#!/usr/bin/env bash
# Guard: the app has no Room and no KSP. Fails when a Kotlin or Gradle file
# references androidx.room or ksp, when the version catalog still declares
# them, or when the data/local directories or the Room schema export remain.
# Sources only: no Gradle run, no emulator, no network.
set -euo pipefail

root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

failures=0
fail() {
  echo "FAIL: $1"
  failures=$((failures + 1))
}

# Prints the files under app/src and the Gradle scripts that mention Room or KSP.
code_hits() {
  grep -rIilE --include='*.kt' --include='*.kts' 'androidx\.room|\bksp\b' \
    "$root/app/src" "$root/build.gradle.kts" "$root/settings.gradle.kts" \
    "$root/app/build.gradle.kts" 2>/dev/null || true
}

hits="$(code_hits)"
[[ -z "$hits" ]] || fail "Room or KSP referenced in code: ${hits//$'\n'/, }"

if grep -qiE 'androidx\.room|\broom\b|\bksp\b|devtools\.ksp' "$root/gradle/libs.versions.toml"; then
  fail "libs.versions.toml still declares Room or KSP"
fi

for dir in "$root/app/src/main/java/com/librosleidos/data/local" \
  "$root/app/src/test/java/com/librosleidos/data/local" "$root/app/schemas"; do
  [[ ! -e "$dir" ]] || fail "directory still exists: ${dir#"$root"/}"
done

if [[ "$failures" -gt 0 ]]; then
  echo "$failures no-room check(s) failed"
  exit 1
fi
echo "no-room checks passed"
