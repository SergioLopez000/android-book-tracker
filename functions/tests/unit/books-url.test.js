"use strict";

const test = require("node:test");
const assert = require("node:assert/strict");
const { buildVolumesUrl } = require("../../src/books");
const { MAX_RESULTS } = require("../../src/config");

const KEY = "test-key-not-real";
const ENDPOINT = "https://www.googleapis.com/books/v1/volumes";

test("requests only the Volumes endpoint with q, maxResults and key", () => {
  const url = new URL(buildVolumesUrl("dune", KEY));
  assert.equal(`${url.origin}${url.pathname}`, ENDPOINT);
  assert.deepEqual([...url.searchParams.keys()].sort(), ["key", "maxResults", "q"]);
  assert.equal(url.searchParams.get("q"), "dune");
  assert.equal(url.searchParams.get("maxResults"), String(MAX_RESULTS));
  assert.equal(url.searchParams.get("key"), KEY);
});

test("encodes special characters as data, never as URL structure", () => {
  const hostile = [
    "a&key=evil",
    "a?b=c",
    "a#frag",
    "a/../../secrets",
    "100%",
    "two words",
    "ünïcödé 本",
    "https://evil.example/x",
  ];
  for (const query of hostile) {
    const url = new URL(buildVolumesUrl(query, KEY));
    assert.equal(url.host, "www.googleapis.com", query);
    assert.equal(url.pathname, "/books/v1/volumes", query);
    assert.equal(url.hash, "", query);
    assert.deepEqual([...url.searchParams.keys()].sort(), ["key", "maxResults", "q"], query);
    assert.equal(url.searchParams.get("q"), query);
    assert.equal(url.searchParams.get("key"), KEY, query);
  }
});

test("takes no URL, host or endpoint input from the caller", () => {
  assert.equal(buildVolumesUrl.length, 2);
  const url = new URL(buildVolumesUrl("dune", KEY, "https://evil.example"));
  assert.equal(url.host, "www.googleapis.com");
});
