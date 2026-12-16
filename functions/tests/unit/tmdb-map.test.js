"use strict";

const test = require("node:test");
const assert = require("node:assert/strict");
const { mapMovies } = require("../../src/tmdb");

const NOW = Date.UTC(2026, 5, 1);
const map = (payload) => mapMovies(payload, NOW);
const one = (result) => map({ results: [result] });

test("maps title, year and poster only, dropping every raw field", () => {
  const items = one({
    id: 348, title: " Alien ", release_date: "1979-05-25", poster_path: "/abc.jpg",
    overview: "x", vote_average: 8, director: "Ridley", crew: [{ job: "Director" }],
  });
  assert.deepEqual(items, [{ title: "Alien", year: 1979, posterUrl: "https://image.tmdb.org/t/p/w185/abc.jpg" }]);
});

test("omits absent optional fields instead of null", () => {
  const [item] = one({ title: "Alien" });
  assert.deepEqual(item, { title: "Alien" });
  assert.equal("year" in item, false);
  assert.equal("posterUrl" in item, false);
});

test("omits results without a usable title and trims to 300 chars", () => {
  assert.deepEqual(map({ results: [{}, { title: "  " }, { title: 5 }, null, "x"] }), []);
  assert.equal(one({ title: "a".repeat(400) })[0].title.length, 300);
});

for (const [date, year] of [["1979-05-25", 1979], ["", undefined], ["abcd", undefined], ["1800-01-01", undefined],
  ["2099-01-01", undefined], ["2026-12-31", 2026], ["1888-01-01", 1888], [1979, undefined], [undefined, undefined]]) {
  test(`release_date ${JSON.stringify(date)} -> year ${year}`, () => {
    const [item] = one({ title: "T", release_date: date });
    assert.equal(item.year, year);
    assert.equal("year" in item, year !== undefined);
  });
}

test("poster_path builds the allowlisted image URL", () => {
  assert.equal(one({ title: "T", poster_path: "/a_B-9.png" })[0].posterUrl, "https://image.tmdb.org/t/p/w185/a_B-9.png");
});

for (const path of ["//evil.example/x.jpg", "http://image.tmdb.org/x.jpg", "https://evil.example/x.jpg", "/a/../b.jpg",
  "/x.jpg?y=1", "/x.jpg#f", "/x.gif", "x.jpg", "/a b.jpg", "/x.jpg\n", "", 5, null, {}]) {
  test(`hostile poster_path ${JSON.stringify(path)} -> absent`, () => {
    const [item] = one({ title: "T", poster_path: path });
    assert.equal("posterUrl" in item, false);
  });
}

test("caps at 5 items and keeps duplicate titles", () => {
  const results = Array.from({ length: 20 }, () => ({ title: "Same" }));
  assert.equal(map({ results }).length, 5);
});

test("zero, missing or malformed results give an empty list", () => {
  for (const payload of [{ results: [] }, {}, { results: "x" }, null, [], "x", 5]) {
    assert.deepEqual(map(payload), []);
  }
});

test("posterUrl never exceeds 300 characters; an over-long poster_path is omitted", () => {
  assert.equal("posterUrl" in one({ title: "T", poster_path: "/" + "a".repeat(100000) + ".jpg" })[0], false);
  assert.equal("posterUrl" in one({ title: "T", poster_path: "/" + "a".repeat(300) + ".jpg" })[0], false);
  const longest = one({ title: "T", poster_path: "/" + "a".repeat(100) + ".jpg" })[0];
  assert.ok(longest.posterUrl.length <= 300);
});
