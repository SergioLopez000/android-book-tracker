import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { test } from "node:test";
import { failingQuery, lookupQuery, lookupResults } from "./movieLookup.ts";

/** The Kotlin source with the layout whitespace of argument lists removed, so formatting does not matter. */
const fakeSource = readFileSync(
  new URL(
    "../../../app/src/e2e/java/com/librosleidos/e2e/InMemoryMovieMetadataSource.kt",
    import.meta.url,
  ),
  "utf8",
)
  .replace(/\(\s+/g, "(")
  .replace(/,\s+/g, ", ")
  .replace(/,?\s+\)/g, ")");

/** The Kotlin string literal of `value`. */
const literal = (value: string): string => `"${value}"`;

test("the lookup and failing queries mirror the e2e fake", () => {
  assert.ok(fakeSource.includes(literal(lookupQuery)), `the fake does not match "${lookupQuery}"`);
  assert.ok(fakeSource.includes(literal(failingQuery)), `the fake does not fail on "${failingQuery}"`);
  assert.notEqual(lookupQuery, failingQuery);
});

test("each lookup result mirrors the e2e fake, in order", () => {
  const positions = lookupResults.map((result) => {
    const entry = `MovieMetadata(${literal(result.title)}, ${result.year}, ${literal(result.posterUrl)})`;
    const position = fakeSource.indexOf(entry);
    assert.ok(position >= 0, `the fake does not return ${entry}`);
    return position;
  });
  assert.deepEqual(positions, [...positions].sort((a, b) => a - b));
});

test("the lookup results are distinct and carry an allowlisted poster", () => {
  assert.notEqual(lookupResults[0].title, lookupResults[1].title);
  for (const result of lookupResults) {
    assert.match(result.posterUrl, /^https:\/\/image\.tmdb\.org\/t\/p\/[A-Za-z0-9/_.-]+$/);
    assert.ok(result.title.toLowerCase().includes(lookupQuery));
  }
});
