"use strict";

const test = require("node:test");
const assert = require("node:assert/strict");
const tmdb = require("../../src/tmdb");

const BASE = "https://api.themoviedb.org/3/search/movie";

test("the module exports only the search builder and the mapper (no credits or details builder)", () => {
  assert.deepEqual(Object.keys(tmdb).sort(), ["buildSearchUrl", "mapMovies"]);
});

test("builds the exact search URL with fixed parameters", () => {
  const url = new URL(tmdb.buildSearchUrl("alien"));
  assert.equal(`${url.origin}${url.pathname}`, BASE);
  assert.deepEqual([...url.searchParams.keys()].sort(), ["include_adult", "language", "page", "query"]);
  assert.equal(url.searchParams.get("query"), "alien");
  assert.equal(url.searchParams.get("include_adult"), "false");
  assert.equal(url.searchParams.get("language"), "es-ES");
  assert.equal(url.searchParams.get("page"), "1");
});

for (const query of ["a&b=c", "x?y", "x#y", "../../x", "a/b", "100%", "ñandú 映画", "api_key=1&language=en"]) {
  test(`hostile query ${JSON.stringify(query)} stays data`, () => {
    const url = new URL(tmdb.buildSearchUrl(query));
    assert.equal(url.host, "api.themoviedb.org");
    assert.equal(url.protocol, "https:");
    assert.equal(url.pathname, "/3/search/movie");
    assert.equal(url.hash, "");
    assert.deepEqual([...url.searchParams.keys()].sort(), ["include_adult", "language", "page", "query"]);
    assert.equal(url.searchParams.get("query"), query);
    assert.equal(url.searchParams.get("language"), "es-ES");
  });
}

test("the URL never carries a token or key parameter", () => {
  assert.doesNotMatch(tmdb.buildSearchUrl("dune"), /api_key|token|bearer/i);
});
