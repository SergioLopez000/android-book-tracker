#!/usr/bin/env bash
# Static contract checks for the gating functions-tests and apk-key-check jobs, the ci-gate
# composition, the permitted jobs and tooling of ci.yml, the lefthook wiring of this script and of
# the provider-key self-test, and the npm Dependabot entry for /functions.
# Self-testing: every rule has a compliant fixture and a violating fixture, then the same rules
# run against the real repository files. Needs no emulator, network or secrets.
set -euo pipefail

root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

has() { grep -Fq -- "$2" <<<"$1"; }
has_re() { grep -Eq -- "$2" <<<"$1"; }

# Prints the body of a top-level job (two-space indent) from a workflow file.
job_body() {
  awk -v job="$2" '
    /^  [A-Za-z0-9_-]+:[[:space:]]*$/ { in_job = ($1 == job ":") }
    in_job { print }
  ' "$1"
}

# Prints the workflow trigger block (the top-level "on:" key up to the next top-level key).
trigger_body() {
  awk '/^on:/ { t = 1; print; next } /^[A-Za-z]/ { t = 0 } t { print }' "$1"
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

# Prints the names of the jobs under the top-level "jobs:" key, one per line.
job_names() {
  awk '/^jobs:/ { j = 1; next } /^[^[:space:]#]/ { j = 0 }
    j && /^  [A-Za-z0-9_-]+:[[:space:]]*$/ { sub(/^  /, ""); sub(/:.*/, ""); print }' "$1"
}

# Prints the needs list of a job body ("needs: [a, b]") as sorted names, one per line.
needs_list() {
  grep -E '^    needs:' <<<"$1" | sed -E 's/^    needs:[[:space:]]*\[?//; s/\].*//' | tr ',' '\n' | tr -d ' ' \
    | grep -v '^$' | sort || true
}

# Drops YAML comment lines so rules about steps never match prose.
no_comments() { grep -Ev '^[[:space:]]*#' <<<"$1" || true; }

GATING_JOBS="apk-key-check functions-tests rules-tests secret-scan unit-tests"
PERMITTED_JOBS="apk-key-check ci-gate e2e-tests functions-tests report rules-tests secret-scan unit-tests"

# Prints one line per violated rule; prints nothing when the files comply.
evaluate() {
  local ci="$1" dependabot="$2" lefthook="$3"
  local fn ak gate gate_needs triggers entry perms ak_perms job others
  fn="$(job_body "$ci" functions-tests)"
  ak="$(job_body "$ci" apk-key-check)"
  gate="$(job_body "$ci" ci-gate)"
  triggers="$(trigger_body "$ci")"
  gate_needs="$(grep -E '^    needs:' <<<"$gate" || true)"
  perms="$(awk '/^    permissions:/{p=1;next} p&&/^      /{print;next} p{exit}' <<<"$fn")"

  [ -n "$fn" ] || { echo "functions-tests job exists"; return; }
  has_re "$fn" '^    runs-on: ubuntu-24\.04$' || echo "functions-tests runs on ubuntu-24.04"
  ! has_re "$fn" '^    needs:' || echo "functions-tests has no needs"
  [ "$perms" = "      contents: read" ] || echo "functions-tests permissions are contents: read only"
  ! has "$fn" 'secrets.' || echo "functions-tests uses no secrets"
  ! has_re "$triggers" 'paths(-ignore)?:' || echo "workflow triggers have no path filters"
  has "$fn" 'node-version-file: functions/.nvmrc' || echo "functions-tests uses node-version-file: functions/.nvmrc"
  has "$fn" 'cache-dependency-path: functions/package-lock.json' || echo "functions-tests caches by the functions lockfile"
  has "$fn" 'npm ci --ignore-scripts' || echo "functions-tests installs with npm ci --ignore-scripts"
  has "$fn" 'npm test' || echo "functions-tests runs npm test"
  has "$fn" 'run: node_modules/.bin/firebase emulators:exec --only firestore --project demo-libros "npm run test:emulator"' \
    || echo "functions-tests runs the emulator tests with the functions firebase-tools"
  has_re "$fn" 'java-version: "21"$' || echo "functions-tests sets up JDK 21"
  has_re "$fn" 'working-directory: functions$' || echo "functions-tests runs from the functions directory"
  has "$gate_needs" 'functions-tests' || echo "ci-gate needs functions-tests"
  has "$gate_needs" 'unit-tests' || echo "ci-gate still needs unit-tests"
  has "$gate_needs" 'secret-scan' || echo "ci-gate still needs secret-scan"
  has "$gate_needs" 'rules-tests' || echo "ci-gate still needs rules-tests"
  ! has "$gate_needs" 'e2e-tests' || echo "ci-gate does not need e2e-tests"
  ! grep -Fq 'test-functions-ci-config' "$ci" || echo "ci.yml does not run the functions config script"

  if [ -z "$ak" ]; then
    echo "apk-key-check job exists"
  else
    ak_perms="$(awk '/^    permissions:/{p=1;next} p&&/^      /{print;next} p{exit}' <<<"$ak")"
    has_re "$ak" '^    runs-on: ubuntu-24\.04$' || echo "apk-key-check runs on ubuntu-24.04"
    ! has_re "$ak" '^    needs:' || echo "apk-key-check has no needs"
    ! has_re "$ak" '^    if:' || echo "apk-key-check has no if"
    [ "$ak_perms" = "      contents: read" ] || echo "apk-key-check permissions are contents: read only"
    ! has "$ak" 'secrets.' || echo "apk-key-check uses no secrets"
    has_re "$ak" 'java-version: "17"$' || echo "apk-key-check sets up JDK 17"
    has "$ak" 'uses: gradle/actions/setup-gradle@' || echo "apk-key-check uses setup-gradle"
    has_re "$ak" 'run: scripts/test-release-no-provider-key\.sh$' || echo "apk-key-check runs the provider-key script"
  fi
  has "$gate_needs" 'apk-key-check' || echo "ci-gate needs apk-key-check"
  [ "$(needs_list "$gate" | tr '\n' ' ')" = "$GATING_JOBS " ] \
    || echo "ci-gate needs exactly unit-tests, secret-scan, rules-tests, functions-tests and apk-key-check"
  { has_re "$gate" '^    if: always\(\)$' && has "$gate" 'select(.value.result != "success")'; } \
    || echo "ci-gate runs always and fails on any unsuccessful gating job"

  for job in $(job_names "$ci"); do
    has_re " $PERMITTED_JOBS " " $job " || echo "ci.yml defines only the permitted jobs"
  done
  ! has_re "$(no_comments "$(cat "$ci")")" \
    '[Ss]onar|[Tt]rivy|detekt|spotless|ktlint|lintDebug|lintRelease|:lint|actionlint|shellcheck|check-commit-msg|(^|[^A-Za-z])tsc([^A-Za-z]|$)' \
    || echo "ci.yml runs no forbidden tooling"
  others=""
  for job in $(job_names "$ci"); do
    [ "$job" = secret-scan ] || others="$others$(job_body "$ci" "$job")"$'\n'
  done
  ! has "$(no_comments "$others")" 'gitleaks' || echo "only secret-scan runs gitleaks"

  has "$(cat "$lefthook")" 'scripts/test-functions-ci-config.sh' || echo "lefthook runs the functions config script"
  has "$(cat "$lefthook")" '.github/dependabot.yml' || echo "lefthook glob covers dependabot.yml"
  has "$(cat "$lefthook")" 'run: bash scripts/test-release-no-provider-key.sh --self-test' \
    || echo "lefthook runs the provider-key self-test"
  { has "$(cat "$lefthook")" 'functions/package.json' && has "$(cat "$lefthook")" 'functions/.nvmrc'; } \
    || echo "lefthook glob covers the functions runtime pins"

  entry="$(update_entry "$dependabot" npm /functions)"
  [ -n "$entry" ] || { echo "dependabot npm /functions entry exists"; return; }
  has_re "$entry" '^      interval: weekly$' || echo "dependabot npm /functions weekly"
  has_re "$entry" '^      day: monday$' || echo "dependabot npm /functions on monday"
  has_re "$entry" '^    target-branch: dev$' || echo "dependabot npm /functions targets dev"
  has_re "$entry" '^      prefix: build$' || echo "dependabot npm /functions prefix build"
  has_re "$entry" '^      include: scope$' || echo "dependabot npm /functions include scope"
  has_re "$entry" '^    open-pull-requests-limit: 5$' || echo "dependabot npm /functions bounded limit"
  has_re "$entry" '^      firebase:$' || echo "dependabot npm /functions group firebase"
  { has "$entry" 'firebase-functions' && has "$entry" 'firebase-admin' && has "$entry" 'firebase-tools'; } \
    || echo "dependabot npm /functions group covers functions, admin and tools"
  [ -n "$(update_entry "$dependabot" gradle /)" ] || echo "dependabot gradle / still covered"
  [ -n "$(update_entry "$dependabot" npm /e2e)" ] || echo "dependabot npm /e2e still covered"
  [ -n "$(update_entry "$dependabot" npm /firebase)" ] || echo "dependabot npm /firebase still covered"
}

# Prints one line per violated runtime rule for the functions codebase. The Auth onDelete trigger
# is 1st gen, which has no nodejs24 runtime, and the runtime is chosen per codebase, so the whole
# codebase deploys on nodejs22 and CI tests it on the same major.
evaluate_runtime() {
  local pkg="$1" nvmrc="$2" engines pin
  engines="$(node -e 'const p=require(process.argv[1]); process.stdout.write(String((p.engines||{}).node||""))' "$pkg")"
  pin="$(tr -d '[:space:]' <"$nvmrc")"
  [ "$engines" = "22" ] || echo "functions engines.node is 22"
  has_re "$pin" '^22\.[0-9]+\.[0-9]+$' || echo "functions/.nvmrc pins an exact Node 22 version"
}

# --- Fixtures ---
# shellcheck disable=SC2016  # the workflow expressions and the jq filter must stay literal
CI_PASS='name: CI
on:
  pull_request:
  push:
    branches: [dev]
jobs:
  functions-tests:
    name: functions-tests
    permissions:
      contents: read
    runs-on: ubuntu-24.04
    steps:
      - uses: actions/setup-java@v6
        with:
          distribution: temurin
          java-version: "21"
      - uses: actions/setup-node@v7
        with:
          node-version-file: functions/.nvmrc
          cache: npm
          cache-dependency-path: functions/package-lock.json
      - name: Install
        working-directory: functions
        run: npm ci --ignore-scripts
      - name: Test
        working-directory: functions
        run: npm test
      - name: Emulator tests
        working-directory: functions
        run: node_modules/.bin/firebase emulators:exec --only firestore --project demo-libros "npm run test:emulator"
  apk-key-check:
    name: apk-key-check
    permissions:
      contents: read
    runs-on: ubuntu-24.04
    steps:
      - uses: actions/checkout@v7
      - uses: actions/setup-java@v6
        with:
          distribution: temurin
          java-version: "17"
      - uses: gradle/actions/setup-gradle@v6
      - name: Prove the release APK carries no provider key
        run: scripts/test-release-no-provider-key.sh
  ci-gate:
    name: ci-gate
    needs: [unit-tests, secret-scan, rules-tests, functions-tests, apk-key-check]
    if: always()
    runs-on: ubuntu-24.04
    steps:
      - run: echo gate
      - env:
          NEEDS: ${{ toJSON(needs) }}
        run: |
          bad="$(jq -r '"'"'to_entries[] | select(.value.result != "success") | .key'"'"' <<<"$NEEDS")"
          [ -z "$bad" ]
'

DEPENDABOT_PASS='version: 2
updates:
  - package-ecosystem: gradle
    directory: /
  - package-ecosystem: npm
    directory: /e2e
  - package-ecosystem: npm
    directory: /firebase
  - package-ecosystem: npm
    directory: /functions
    target-branch: dev
    schedule:
      interval: weekly
      day: monday
    open-pull-requests-limit: 5
    commit-message:
      prefix: build
      include: scope
    groups:
      firebase:
        patterns: ["firebase-functions", "firebase-admin", "firebase-tools"]
'

LEFTHOOK_PASS='pre-commit:
  jobs:
    - name: functions-ci-config
      glob: "{.github/workflows/ci.yml,.github/dependabot.yml,functions/package.json,functions/.nvmrc,scripts/test-functions-ci-config.sh}"
      run: bash scripts/test-functions-ci-config.sh
    - name: release-no-provider-key
      glob: "scripts/test-release-no-provider-key.sh"
      run: bash scripts/test-release-no-provider-key.sh --self-test
'

tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
failures=0

run_case() { # run_case NAME EXPECTED CI DEPENDABOT LEFTHOOK  (EXPECTED: pass or a rule name)
  local name="$1" expected="$2"
  printf '%s' "$3" >"$tmp/ci.yml"
  printf '%s' "$4" >"$tmp/dependabot.yml"
  printf '%s' "$5" >"$tmp/lefthook.yml"
  local out
  out="$(evaluate "$tmp/ci.yml" "$tmp/dependabot.yml" "$tmp/lefthook.yml")"
  if [ "$expected" = pass ]; then
    [ -z "$out" ] || { echo "FAIL: $name (unexpected: $out)"; failures=$((failures + 1)); }
  else
    grep -Fxq -- "$expected" <<<"$out" || { echo "FAIL: $name (expected violation: $expected)"; failures=$((failures + 1)); }
  fi
}

# replace TEXT FROM TO: every occurrence (assignment context keeps bash 3.2 quoting correct).
replace() {
  local text="$1" from="$2" to="$3" out
  out=${text//"$from"/$to}
  printf '%s' "$out"
}

# violate_ci RULE FROM TO: the compliant workflow with one edit must report RULE.
violate_ci() { run_case "fixture: $1" "$1" "$(replace "$CI_PASS" "$2" "$3")" "$DEPENDABOT_PASS" "$LEFTHOOK_PASS"; }
violate_dependabot() { run_case "fixture: $1" "$1" "$CI_PASS" "$(replace "$DEPENDABOT_PASS" "$2" "$3")" "$LEFTHOOK_PASS"; }

run_case "fixture: compliant files pass" pass "$CI_PASS" "$DEPENDABOT_PASS" "$LEFTHOOK_PASS"

violate_ci "functions-tests job exists" "  functions-tests:" "  other-tests:"
violate_ci "functions-tests runs on ubuntu-24.04" "    runs-on: ubuntu-24.04
    steps:
      - uses: actions/setup-java" "    runs-on: ubuntu-latest
    steps:
      - uses: actions/setup-java"
violate_ci "functions-tests has no needs" "    permissions:
      contents: read
    runs-on: ubuntu-24.04
    steps:
      - uses: actions/setup-java" "    needs: [unit-tests]
    permissions:
      contents: read
    runs-on: ubuntu-24.04
    steps:
      - uses: actions/setup-java"
violate_ci "functions-tests permissions are contents: read only" "      contents: read
    runs-on: ubuntu-24.04
    steps:
      - uses: actions/setup-java" "      contents: write
    runs-on: ubuntu-24.04
    steps:
      - uses: actions/setup-java"
# shellcheck disable=SC2016  # the secrets expression must stay literal in the fixture
violate_ci "functions-tests uses no secrets" "run: npm test" 'run: npm test --token ${{ secrets.X }}'
violate_ci "workflow triggers have no path filters" "  pull_request:" "  pull_request:
    paths: [functions/**]"
violate_ci "functions-tests uses node-version-file: functions/.nvmrc" "node-version-file: functions/.nvmrc" "node-version-file: .nvmrc"
violate_ci "functions-tests caches by the functions lockfile" "functions/package-lock.json" "package-lock.json"
violate_ci "functions-tests installs with npm ci --ignore-scripts" "npm ci --ignore-scripts" "npm ci"
violate_ci "functions-tests runs npm test" "run: npm test" "run: npm run lint"
violate_ci "functions-tests runs from the functions directory" "working-directory: functions" "working-directory: ."
violate_ci "functions-tests runs the emulator tests with the functions firebase-tools" \
  'run: node_modules/.bin/firebase emulators:exec' 'run: npx firebase emulators:exec'
violate_ci "functions-tests runs the emulator tests with the functions firebase-tools" \
  '"npm run test:emulator"' '"npm test"'
violate_ci "functions-tests runs the emulator tests with the functions firebase-tools" \
  '--project demo-libros' '--project libros-prod'
violate_ci "functions-tests sets up JDK 21" 'java-version: "21"' 'java-version: "17"'
violate_ci "ci-gate needs functions-tests" ", functions-tests," ","
violate_ci "ci-gate still needs unit-tests" "[unit-tests, " "["
violate_ci "ci-gate still needs secret-scan" "secret-scan, " ""
violate_ci "ci-gate still needs rules-tests" "rules-tests, " ""
violate_ci "ci-gate does not need e2e-tests" "[unit-tests," "[e2e-tests, unit-tests,"
violate_ci "ci.yml does not run the functions config script" "run: echo gate" "run: bash scripts/test-functions-ci-config.sh"

violate_ci "apk-key-check job exists" "  apk-key-check:" "  apk-check:"
violate_ci "apk-key-check runs on ubuntu-24.04" "    runs-on: ubuntu-24.04
    steps:
      - uses: actions/checkout@v7" "    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v7"
violate_ci "apk-key-check has no needs" "    name: apk-key-check" "    name: apk-key-check
    needs: [unit-tests]"
violate_ci "apk-key-check has no if" "    name: apk-key-check" "    name: apk-key-check
    if: github.event_name == 'push'"
violate_ci "apk-key-check permissions are contents: read only" "      contents: read
    runs-on: ubuntu-24.04
    steps:
      - uses: actions/checkout@v7" "      contents: read
      pull-requests: write
    runs-on: ubuntu-24.04
    steps:
      - uses: actions/checkout@v7"
# shellcheck disable=SC2016  # the secrets expression must stay literal in the fixture
violate_ci "apk-key-check uses no secrets" "run: scripts/test-release-no-provider-key.sh" \
  'run: scripts/test-release-no-provider-key.sh
        env:
          TOKEN: ${{ secrets.TMDB_READ_ACCESS_TOKEN }}'
violate_ci "apk-key-check sets up JDK 17" 'java-version: "17"' 'java-version: "21"'
violate_ci "apk-key-check uses setup-gradle" "      - uses: gradle/actions/setup-gradle@v6
" ""
violate_ci "apk-key-check runs the provider-key script" "run: scripts/test-release-no-provider-key.sh" \
  "run: ./gradlew :app:assembleRelease"
violate_ci "ci-gate needs apk-key-check" ", apk-key-check]" "]"
violate_ci "ci-gate needs exactly unit-tests, secret-scan, rules-tests, functions-tests and apk-key-check" \
  ", apk-key-check]" "]"
violate_ci "ci-gate needs exactly unit-tests, secret-scan, rules-tests, functions-tests and apk-key-check" \
  ", apk-key-check]" ", apk-key-check, report]"
violate_ci "ci-gate runs always and fails on any unsuccessful gating job" "    if: always()
" ""
violate_ci "ci-gate runs always and fails on any unsuccessful gating job" '.value.result != "success"' \
  '.value.result == "failure"'
violate_ci "ci.yml defines only the permitted jobs" "  ci-gate:" "  sonar:
    runs-on: ubuntu-24.04
  ci-gate:"
violate_ci "ci.yml runs no forbidden tooling" "run: echo gate" "run: ./gradlew detekt"
violate_ci "ci.yml runs no forbidden tooling" "run: echo gate" "uses: aquasecurity/trivy-action@v0"
violate_ci "only secret-scan runs gitleaks" "run: echo gate" "run: gitleaks git ."
run_case "fixture: forbidden tooling named only in a comment passes" pass \
  "$(replace "$CI_PASS" "jobs:" "# lint, detekt and gitleaks run locally only
jobs:")" "$DEPENDABOT_PASS" "$LEFTHOOK_PASS"

run_case "fixture: lefthook runs the functions config script" "lefthook runs the functions config script" \
  "$CI_PASS" "$DEPENDABOT_PASS" "pre-commit:
  jobs: []
"
run_case "fixture: lefthook runs the provider-key self-test" "lefthook runs the provider-key self-test" \
  "$CI_PASS" "$DEPENDABOT_PASS" "$(replace "$LEFTHOOK_PASS" " --self-test" "")"
run_case "fixture: lefthook glob covers dependabot.yml" "lefthook glob covers dependabot.yml" \
  "$CI_PASS" "$DEPENDABOT_PASS" "$(replace "$LEFTHOOK_PASS" ".github/dependabot.yml," "")"
run_case "fixture: lefthook glob covers the functions runtime pins" "lefthook glob covers the functions runtime pins" \
  "$CI_PASS" "$DEPENDABOT_PASS" "$(replace "$LEFTHOOK_PASS" "functions/.nvmrc," "")"

run_runtime_case() { # run_runtime_case NAME EXPECTED ENGINES_JSON NVMRC
  local name="$1" expected="$2" out
  printf '%s' "$3" >"$tmp/package.json"
  printf '%s\n' "$4" >"$tmp/.nvmrc"
  out="$(evaluate_runtime "$tmp/package.json" "$tmp/.nvmrc")"
  if [ "$expected" = pass ]; then
    [ -z "$out" ] || { echo "FAIL: $name (unexpected: $out)"; failures=$((failures + 1)); }
  else
    grep -Fxq -- "$expected" <<<"$out" || { echo "FAIL: $name (expected violation: $expected)"; failures=$((failures + 1)); }
  fi
}
run_runtime_case "fixture: Node 22 runtime pins pass" pass '{"engines":{"node":"22"}}' "22.22.2"
run_runtime_case "fixture: functions engines.node is 22" "functions engines.node is 22" '{"engines":{"node":"24"}}' "22.22.2"
run_runtime_case "fixture: missing engines" "functions engines.node is 22" '{}' "22.22.2"
run_runtime_case "fixture: functions/.nvmrc pins an exact Node 22 version" \
  "functions/.nvmrc pins an exact Node 22 version" '{"engines":{"node":"22"}}' "24.22.3"
run_runtime_case "fixture: functions/.nvmrc rejects a bare major" \
  "functions/.nvmrc pins an exact Node 22 version" '{"engines":{"node":"22"}}' "22"
run_runtime_case "fixture: engines range is not the deploy major" \
  "functions engines.node is 22" '{"engines":{"node":">=22"}}' "22.22.2"
run_runtime_case "fixture: functions/.nvmrc rejects a v prefix" \
  "functions/.nvmrc pins an exact Node 22 version" '{"engines":{"node":"22"}}' "v22.22.2"
run_case "fixture: lefthook glob covers functions/package.json" "lefthook glob covers the functions runtime pins" \
  "$CI_PASS" "$DEPENDABOT_PASS" "$(replace "$LEFTHOOK_PASS" "functions/package.json," "")"

violate_dependabot "dependabot npm /functions entry exists" "directory: /functions" "directory: /other"
violate_dependabot "dependabot npm /functions weekly" "interval: weekly" "interval: daily"
violate_dependabot "dependabot npm /functions on monday" "day: monday" "day: friday"
violate_dependabot "dependabot npm /functions targets dev" "target-branch: dev" "target-branch: main"
violate_dependabot "dependabot npm /functions prefix build" "prefix: build" "prefix: chore"
violate_dependabot "dependabot npm /functions include scope" "include: scope" "include: none"
violate_dependabot "dependabot npm /functions bounded limit" "limit: 5" "limit: 50"
violate_dependabot "dependabot npm /functions group firebase" "      firebase:" "      other:"
violate_dependabot "dependabot npm /functions group covers functions, admin and tools" '"firebase-admin", ' ""
violate_dependabot "dependabot gradle / still covered" "package-ecosystem: gradle" "package-ecosystem: maven"
violate_dependabot "dependabot npm /e2e still covered" "directory: /e2e" "directory: /e2e-old"
violate_dependabot "dependabot npm /firebase still covered" "directory: /firebase" "directory: /fb"

# --- Real repository ---
real="$(evaluate "$root/.github/workflows/ci.yml" "$root/.github/dependabot.yml" "$root/lefthook.yml")"
if [ -n "$real" ]; then
  while IFS= read -r line; do echo "FAIL: $line"; failures=$((failures + 1)); done <<<"$real"
fi
if [ -f "$root/functions/.nvmrc" ]; then
  real="$(evaluate_runtime "$root/functions/package.json" "$root/functions/.nvmrc")"
else
  real="functions/.nvmrc pins an exact Node 22 version"
fi
if [ -n "$real" ]; then
  while IFS= read -r line; do echo "FAIL: $line"; failures=$((failures + 1)); done <<<"$real"
fi

if [ "$failures" -gt 0 ]; then
  echo "$failures functions CI check(s) failed"
  exit 1
fi
echo "functions CI config checks passed"
