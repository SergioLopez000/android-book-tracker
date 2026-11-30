#!/usr/bin/env bash
# Static checks for the gating rules-tests job and the npm Dependabot entry for /firebase.
# Reads .github/workflows/ci.yml and .github/dependabot.yml; needs no emulator or network.
set -euo pipefail

root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
ci="$root/.github/workflows/ci.yml"
dependabot="$root/.github/dependabot.yml"

failures=0
check() {
  local name="$1"
  shift
  if ! "$@" >/dev/null 2>&1; then
    echo "FAIL: $name"
    failures=$((failures + 1))
  fi
}

check_not() {
  local name="$1"
  shift
  if "$@" >/dev/null 2>&1; then
    echo "FAIL: $name"
    failures=$((failures + 1))
  fi
}

# Text predicates: has TEXT FIXED-STRING and has_re TEXT ERE (both quiet).
has() { grep -Fq -- "$2" <<<"$1"; }
has_re() { grep -Eq -- "$2" <<<"$1"; }

# Prints the body of a top-level job (two-space indent) from a workflow file.
job_body() {
  awk -v job="$2" '
    /^  [A-Za-z0-9_-]+:[[:space:]]*$/ { in_job = ($1 == job ":") }
    in_job { print }
  ' "$1"
}

# Prints the body of the step whose "- name:" line equals $3 inside job $2.
step_body() {
  job_body "$1" "$2" | awk -v step="$3" '
    /^      - / { in_step = ($0 == "      - name: " step) }
    in_step { print }
  '
}

# Prints one Dependabot update entry selected by its package-ecosystem and directory.
update_entry() {
  awk -v eco="$2" -v dir="$3" '
    function flush() { if (eco_ok && dir_ok) printf "%s", entry; entry = ""; eco_ok = 0; dir_ok = 0 }
    /^  - package-ecosystem:/ { flush(); eco_ok = ($3 == eco) }
    /^    directory:/ { dir_ok = ($2 == dir) }
    { entry = entry $0 "\n" }
    END { flush() }
  ' "$1"
}

rules="$(job_body "$ci" rules-tests)"
gate="$(job_body "$ci" ci-gate)"

# --- rules-tests job ---
check "rules-tests job exists" test -n "$rules"
check "rules-tests runs on ubuntu-24.04" has_re "$rules" '^    runs-on: ubuntu-24\.04$'
check_not "rules-tests has no needs" has_re "$rules" '^    needs:'
check_not "rules-tests has no job-level if (runs on every trigger)" has_re "$rules" '^    if:'
check "rules-tests permissions are contents: read only" \
  test "$(awk '/^    permissions:/{p=1;next} p&&/^      /{print;next} p{exit}' <<<"$rules")" = "      contents: read"
check_not "rules-tests uses no secrets" has "$rules" 'secrets.'
check "rules-tests node-version-file: .nvmrc" has "$rules" 'node-version-file: .nvmrc'
check "rules-tests npm cache keyed by the firebase lockfile" has "$rules" 'cache-dependency-path: firebase/package-lock.json'
check "rules-tests installs JDK 21 for the emulator" has "$rules" 'java-version: "21"'
check "rules-tests installs dependencies with npm ci" has "$rules" 'npm ci'
check "rules-tests runs the suite under the Firestore emulator" \
  has "$rules" 'emulators:exec --only firestore --project demo-libros "npm test"'
check "rules-tests runs from the firebase directory" has_re "$rules" 'working-directory: firebase$'

# --- ci-gate ---
gate_needs="$(grep -E '^    needs:' <<<"$gate" || true)"
check "ci-gate has a needs line" test -n "$gate_needs"
check "ci-gate needs rules-tests" has "$gate_needs" 'rules-tests'
check "ci-gate still needs unit-tests" has "$gate_needs" 'unit-tests'
check "ci-gate still needs secret-scan" has "$gate_needs" 'secret-scan'
check_not "ci-gate does not need e2e-tests" has "$gate_needs" 'e2e-tests'

# --- Dependabot npm /firebase ---
fb_entry="$(update_entry "$dependabot" npm /firebase)"
check "dependabot npm /firebase entry exists" test -n "$fb_entry"
check "dependabot npm /firebase weekly" has_re "$fb_entry" '^      interval: weekly$'
check "dependabot npm /firebase on monday" has_re "$fb_entry" '^      day: monday$'
check "dependabot npm /firebase targets dev" has_re "$fb_entry" '^    target-branch: dev$'
check "dependabot npm /firebase prefix build" has_re "$fb_entry" '^      prefix: build$'
check "dependabot npm /firebase include scope" has_re "$fb_entry" '^      include: scope$'
check "dependabot npm /firebase open-pull-requests-limit 5" has_re "$fb_entry" '^    open-pull-requests-limit: 5$'
check "dependabot npm /firebase groups firebase tooling" has_re "$fb_entry" '^      firebase:$'
check_not "dependabot npm /firebase entry does not leak the e2e entry" has "$fb_entry" 'directory: /e2e'

if [[ "$failures" -gt 0 ]]; then
  echo "$failures rules CI check(s) failed"
  exit 1
fi
echo "rules CI config checks passed"
