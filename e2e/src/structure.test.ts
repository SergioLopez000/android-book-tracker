import assert from "node:assert/strict";
import { existsSync, readdirSync, readFileSync } from "node:fs";
import { join, relative, sep } from "node:path";
import { test } from "node:test";

const e2eDir = new URL("../", import.meta.url).pathname;
const srcDir = join(e2eDir, "src");

function listTsFiles(dir: string): string[] {
  return readdirSync(dir, { withFileTypes: true }).flatMap((entry) => {
    const path = join(dir, entry.name);
    if (entry.isDirectory()) return listTsFiles(path);
    return entry.name.endsWith(".ts") ? [path] : [];
  });
}

const SELECTOR_MARKERS = [
  "UiSelector",
  "resourceId(",
  "book_list_",
  "book_edit_",
  "list_detail_",
  "movie_list_",
  "movie_edit_",
  "section_nav_",
  "book_stats",
  "movie_stats",
];
const ALLOWED_DIRS = [join(srcDir, "pages"), join(srcDir, "support")];

test("every Page Object exists", () => {
  for (const name of ["bookList", "bookEdit", "movieList", "movieEdit", "sectionNav", "stats"]) {
    assert.ok(existsSync(join(srcDir, "pages", `${name}.page.ts`)), `${name}.page.ts is missing`);
  }
});

test("selector strings appear only under src/pages and src/support", () => {
  const files = [...listTsFiles(srcDir), join(e2eDir, "wdio.conf.ts")].filter(existsSync);
  const outside = files.filter(
    (file) =>
      !file.endsWith(".test.ts") && !ALLOWED_DIRS.some((dir) => file.startsWith(dir + sep)),
  );
  assert.ok(outside.length > 0, "no files outside pages/support were scanned");
  for (const file of outside) {
    const content = readFileSync(file, "utf8");
    for (const marker of SELECTOR_MARKERS) {
      assert.ok(
        !content.includes(marker),
        `${relative(e2eDir, file)} contains selector marker "${marker}"`,
      );
    }
  }
});

test("e2e test files exist and are scanned", () => {
  const specs = listTsFiles(join(srcDir, "tests"));
  assert.ok(specs.length > 0, "no e2e spec files found under src/tests");
});

test("the library search flow is one of the scanned specs", () => {
  const specs = listTsFiles(join(srcDir, "tests"));
  assert.ok(
    specs.includes(join(srcDir, "tests", "librarySearch.e2e.ts")),
    "src/tests/librarySearch.e2e.ts is missing",
  );
});

test("the movie section flow is one of the scanned specs", () => {
  const specs = listTsFiles(join(srcDir, "tests"));
  assert.ok(
    specs.includes(join(srcDir, "tests", "movieSection.e2e.ts")),
    "src/tests/movieSection.e2e.ts is missing",
  );
});

test("the movie lookup flow is one of the scanned specs", () => {
  const specs = listTsFiles(join(srcDir, "tests"));
  assert.ok(
    specs.includes(join(srcDir, "tests", "movieLookup.e2e.ts")),
    "src/tests/movieLookup.e2e.ts is missing",
  );
});

test("the want-to-read flow is one of the scanned specs", () => {
  const specs = listTsFiles(join(srcDir, "tests"));
  assert.ok(
    specs.includes(join(srcDir, "tests", "wantToRead.e2e.ts")),
    "src/tests/wantToRead.e2e.ts is missing",
  );
});

test("the statistics flow is one of the scanned specs", () => {
  const specs = listTsFiles(join(srcDir, "tests"));
  assert.ok(
    specs.includes(join(srcDir, "tests", "readingStats.e2e.ts")),
    "src/tests/readingStats.e2e.ts is missing",
  );
});
