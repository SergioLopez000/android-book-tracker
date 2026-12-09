"use strict";

const test = require("node:test");
const assert = require("node:assert/strict");
const { mapVolumes } = require("../../src/books");
const { MAX_RESULTS, MAX_TEXT_LENGTH } = require("../../src/config");

const volume = (volumeInfo, extra = {}) => ({ id: "v1", selfLink: "https://x", volumeInfo, ...extra });

test("maps provider items to title, author and coverUrl only", () => {
  const items = mapVolumes({
    items: [
      volume({
        title: "Dune",
        authors: ["Frank Herbert"],
        imageLinks: { thumbnail: "https://books.example/dune.jpg" },
        publisher: "Chilton",
      }),
    ],
  });
  assert.deepEqual(items, [
    { title: "Dune", author: "Frank Herbert", coverUrl: "https://books.example/dune.jpg" },
  ]);
});

test("joins several authors", () => {
  const [item] = mapVolumes({ items: [volume({ title: "Good Omens", authors: ["Neil Gaiman", "Terry Pratchett"] })] });
  assert.equal(item.author, "Neil Gaiman, Terry Pratchett");
});

test("rewrites an http cover to https and drops other schemes", () => {
  const [http] = mapVolumes({ items: [volume({ title: "A", imageLinks: { thumbnail: "http://books.example/a.jpg" } })] });
  assert.equal(http.coverUrl, "https://books.example/a.jpg");
  for (const bad of ["ftp://books.example/a.jpg", "javascript:alert(1)", "not a url", 42]) {
    const [item] = mapVolumes({ items: [volume({ title: "A", imageLinks: { thumbnail: bad } })] });
    assert.equal("coverUrl" in item, false, String(bad));
  }
});

test("leaves absent optional fields absent, never null or empty", () => {
  const [item] = mapVolumes({ items: [volume({ title: "Solo" })] });
  assert.deepEqual(item, { title: "Solo" });
  assert.equal("author" in item, false);
  assert.equal("coverUrl" in item, false);
  const [empty] = mapVolumes({ items: [volume({ title: "Solo", authors: [] })] });
  assert.equal("author" in empty, false);
});

test("omits items without a usable title and keeps the others", () => {
  const items = mapVolumes({
    items: [volume({ authors: ["No Title"] }), volume({ title: "   " }), volume({ title: "Kept" })],
  });
  assert.deepEqual(items, [{ title: "Kept" }]);
});

test("truncates titles and authors to the text limit", () => {
  const long = "x".repeat(MAX_TEXT_LENGTH + 50);
  const [item] = mapVolumes({ items: [volume({ title: long, authors: [long] })] });
  assert.equal(item.title.length, MAX_TEXT_LENGTH);
  assert.equal(item.author.length, MAX_TEXT_LENGTH);
});

test("caps the result at the maximum", () => {
  const items = mapVolumes({
    items: Array.from({ length: MAX_RESULTS + 5 }, (_, i) => volume({ title: `T${i}` })),
  });
  assert.equal(items.length, MAX_RESULTS);
});

test("maps zero items and a missing items array to an empty list", () => {
  assert.deepEqual(mapVolumes({ items: [] }), []);
  assert.deepEqual(mapVolumes({ totalItems: 0 }), []);
});

test("throws a typed unavailable error for an unparseable payload", () => {
  for (const payload of [null, undefined, [], "text", 3]) {
    assert.throws(
      () => mapVolumes(payload),
      (err) => err.code === "unavailable",
    );
  }
});

test("ignores malformed items without failing the rest", () => {
  const items = mapVolumes({ items: [null, 7, { volumeInfo: null }, volume({ title: "Ok" })] });
  assert.deepEqual(items, [{ title: "Ok" }]);
});
