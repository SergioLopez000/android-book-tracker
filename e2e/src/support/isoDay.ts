/** A calendar day as the app shows it (`LocalDate.toString()`), for example "2026-03-01". */
const ISO_DAY = /^\d{4}-\d{2}-\d{2}$/;

/**
 * Returns `value` when it is a `yyyy-MM-dd` day, trimmed; throws otherwise. The device clock answer is checked
 * here because the driver returns its raw timestamp when it cannot format it, and a wrong shape must fail loudly
 * instead of comparing against a value that can never match.
 */
export function parseIsoDay(value: unknown): string {
  const day = typeof value === "string" ? value.trim() : "";
  if (!ISO_DAY.test(day)) {
    throw new Error(`Expected a yyyy-MM-dd day, got ${JSON.stringify(value)}`);
  }
  return day;
}
