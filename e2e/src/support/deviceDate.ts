import { driver } from "@wdio/globals";
import { parseIsoDay } from "./isoDay.ts";

/**
 * Today on the device under test, as `yyyy-MM-dd`, read when the test runs. The app takes "today" from the device
 * clock and time zone, which can differ from the machine running the suite, so the host date is not used.
 */
export async function deviceToday(): Promise<string> {
  return parseIsoDay(await driver.execute("mobile: getDeviceTime", { format: "YYYY-MM-DD" }));
}
