import { $ } from "@wdio/globals";
import { BasePage, type Element } from "./base.page.ts";
import { statsTags } from "./tags.ts";

const STATS_TIMEOUT_MS = 20_000;

type StatsSection = keyof typeof statsTags;

const EMPTY_MESSAGES: Record<StatsSection, string> = {
  books: "No books to count yet. Add one to see your statistics.",
  movies: "No movies to count yet. Add one to see your statistics.",
};

const NOUNS: Record<StatsSection, readonly [singular: string, plural: string]> = {
  books: ["book", "books"],
  movies: ["movie", "movies"],
};

/** Book and Movie statistics screens (same layout, tags by section) and their Back action. */
class StatsPage extends BasePage {
  /** The row of `year`, described "<year>: <count> <noun>" (the row merges its children for TalkBack). */
  private row(section: StatsSection, year: number, count: number): Element {
    const [singular, plural] = NOUNS[section];
    const description = `${year}: ${count} ${count === 1 ? singular : plural}`;
    return $(
      `android=new UiSelector().resourceId("${statsTags[section].row(year)}").description("${description}")`,
    );
  }

  /** Waits for the row of `year` to show exactly `count` entries. */
  async assertRow(section: StatsSection, year: number, count: number): Promise<void> {
    const row = this.row(section, year, count);
    await this.reveal(() => row);
    await this.waitForVisible(row, STATS_TIMEOUT_MS);
  }

  /** Waits for the empty message of the section. */
  async assertEmpty(section: StatsSection): Promise<void> {
    const message = $(
      `android=new UiSelector().resourceId("${statsTags[section].emptyState}").text("${EMPTY_MESSAGES[section]}")`,
    );
    await this.waitForVisible(message, STATS_TIMEOUT_MS);
  }

  async back(section: StatsSection): Promise<void> {
    await this.tap(this.byTag(statsTags[section].backButton));
    await this.byTag(statsTags[section].backButton).waitForExist({ timeout: STATS_TIMEOUT_MS, reverse: true });
  }
}

export const stats = new StatsPage();
