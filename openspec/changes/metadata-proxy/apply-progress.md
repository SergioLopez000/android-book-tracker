# Apply progress: metadata-proxy

## Slice 1 (PR1): tasks 1.1.1 to 1.7.1 complete (17/17). 1.7.2 (commit) intentionally not done.

Mode: Strict TDD. Branch chore/29-metadata-proxy-functions-core. Nothing committed.

### TDD Cycle Evidence

| Task group | RED | GREEN | Triangulate / refactor |
|---|---|---|---|
| 1.1 Scaffold | n/a (structural: package.json, config.js, firebase.json, .gitignore); `npm ci --ignore-scripts` exit 0 | constants exercised by 1.2 to 1.4 tests | skipped: no logic |
| 1.2 validate | `Cannot find module '../../src/validate'` | 7/7 pass | bounds 2/200/201, tab/newline trim, non-object payloads, control chars |
| 1.3 books url and map | `Cannot find module '../../src/books'` | 17/17 total pass | hostile query set (& ? # / % unicode URL), 25 items capped, whitespace title, malformed items. Mutation check: string-concat URL builder makes the suite fail (44/45) |
| 1.4 handler | `Cannot find module '../../src/handler'` | 39/39 total pass | table-driven failures (10 cases), closed code set, key and query absent from logs |
| 1.5 options/index | `Cannot find module '../../src/options'` | 42/42 total pass (45 with url tests) | asserts `__endpoint` region, maxInstances, timeout, memory, secret |
| 1.6.1 config script | script run against real ci.yml: `FAIL: functions-tests job exists`, exit 1 | after ci.yml, lefthook, dependabot edits: exit 0 | 40+ fixtures, one violating fixture per rule |
| 1.6.4 dependabot | rules added first; failed with the entry missing | entry added, exit 0 | |

### Work Unit Evidence

| Evidence | Value |
|---|---|
| Focused test command | `cd functions && npm ci --ignore-scripts && npm test`: exit 0, 45 tests, 45 pass |
| Runtime harness | N/A: no emulator or deploy in this slice (limiter is a no-op seam, PR2) |
| Rollback boundary | remove `functions/`, `scripts/test-functions-ci-config.sh`, and the additions in ci.yml, lefthook.yml, dependabot.yml, firebase.json, .gitignore |

### Deviations
- `test` script uses the glob `node --test --test-concurrency=1 "tests/unit/*.test.js"` (as `firebase/` does) instead of the bare directory `tests/unit`, because directory arguments are not portable across Node versions.
- `createSearchHandler` takes an injectable `logger` (default firebase-functions logger) and no `now`: the handler has no time dependence (time belongs to the limiter in PR2).
- Limiter seam contract: `limiter.consume(uid) -> Promise<{ allowed: boolean }>`.
- Handler throws typed `ProxyError`; `index.js` converts to `HttpsError` with the same closed code.
- Added `src/errors.js` (closed code set, fixed messages), not listed in the task files.
- Review budget: about 958 changed lines excluding the lockfile (over 800). Suggested split per tasks.md forecast: PR1b = ci.yml + config script + lefthook + dependabot (~305 lines).
