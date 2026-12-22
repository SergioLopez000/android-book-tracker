import assert from "node:assert/strict";
import { test } from "node:test";
import { parseIsoDay } from "./isoDay.ts";

test("a yyyy-MM-dd day is returned trimmed", () => {
  assert.equal(parseIsoDay("2026-03-01"), "2026-03-01");
  assert.equal(parseIsoDay(" 2026-12-31\n"), "2026-12-31");
});

test("any other shape is rejected", () => {
  for (const value of ["2026-03-01T10:00:00+0100", "2026-3-1", "", "today", 20260301, null, undefined]) {
    assert.throws(() => parseIsoDay(value), /Expected a yyyy-MM-dd day/);
  }
});
