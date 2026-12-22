import { $, browser } from "@wdio/globals";
import { BasePage, type Element } from "./base.page.ts";
import {
  type DateRangeOption,
  type EntryStatusOption,
  type MinRatingOption,
  MOVIE_LIST_ITEM_PATTERN,
  MOVIE_LIST_ITEM_SELECTOR_REGEX,
  movieListTags,
  type SortOption,
} from "./tags.ts";

const ITEM_TIMEOUT_MS = 20_000;

/** Escapes a value for use inside a double-quoted UiSelector string. */
function quote(value: string): string {
  return value.replaceAll("\\", "\\\\").replaceAll('"', '\\"');
}

/** Movie list screen and its delete confirmation dialog. */
class MovieListPage extends BasePage {
  private get addButton(): Element {
    return this.byTag(movieListTags.addButton);
  }

  private get emptyState(): Element {
    return this.byTag(movieListTags.emptyState);
  }

  private get deleteDialog(): Element {
    return this.byTag(movieListTags.deleteDialog);
  }

  private get confirmButton(): Element {
    return this.byTag(movieListTags.deleteConfirmButton);
  }

  private get cancelButton(): Element {
    return this.byTag(movieListTags.deleteCancelButton);
  }

  private get searchButton(): Element {
    return this.byTag(movieListTags.searchButton);
  }

  private get searchField(): Element {
    return this.byTag(movieListTags.searchField);
  }

  private get searchCloseButton(): Element {
    return this.byTag(movieListTags.searchCloseButton);
  }

  /** The list item card whose title is `title`. The title is on a child node of the tagged item (SP2). */
  private itemTitle(title: string): Element {
    return $(
      `android=new UiSelector().resourceIdMatches("${MOVIE_LIST_ITEM_SELECTOR_REGEX}")` +
        `.childSelector(new UiSelector().text("${quote(title)}"))`,
    );
  }

  /** Id of the movie shown with `title`: the string suffix of its `movie_list_item_<id>` resource id. */
  async itemIdByTitle(title: string): Promise<string> {
    await this.reveal(() => this.itemTitle(title));
    await this.waitForVisible(this.itemTitle(title), ITEM_TIMEOUT_MS);
    for (const item of await this.byTagPattern(MOVIE_LIST_ITEM_SELECTOR_REGEX)) {
      const hasTitle = await item.$(`android=new UiSelector().text("${quote(title)}")`).isExisting();
      if (hasTitle) {
        const match = MOVIE_LIST_ITEM_PATTERN.exec((await item.getAttribute("resource-id")) ?? "");
        if (match?.[1] !== undefined) return match[1];
      }
    }
    throw new Error(`No list item with an id shows the title "${title}"`);
  }

  private get statsButton(): Element {
    return this.byTag(movieListTags.statsButton);
  }

  /** Taps the top-bar statistics icon ("Show movie statistics"). */
  async openStatistics(): Promise<void> {
    await this.tap(this.statsButton);
  }

  async tapAdd(): Promise<void> {
    await this.tap(this.addButton);
  }

  async openMovie(title: string): Promise<void> {
    await this.tap(this.itemTitle(title));
  }

  async requestRemove(title: string): Promise<void> {
    const id = await this.itemIdByTitle(title);
    const remove = this.byTag(movieListTags.removeButton(id));
    await this.tap(remove);
  }

  async confirmDelete(): Promise<void> {
    await this.tap(this.confirmButton);
  }

  async cancelDelete(): Promise<void> {
    await this.tap(this.cancelButton);
  }

  /** The controls and the messages are items of the list (S8): scroll back to the one that is wanted. */
  async assertEmptyState(): Promise<void> {
    await this.reveal(() => this.emptyState);
    await this.waitForVisible(this.emptyState);
  }

  async assertMovieShown(title: string): Promise<void> {
    await this.reveal(() => this.itemTitle(title));
    await this.waitForVisible(this.itemTitle(title));
  }

  async assertMovieAbsent(title: string): Promise<void> {
    await this.itemTitle(title).waitForExist({ timeout: ITEM_TIMEOUT_MS, reverse: true });
  }

  /** The row's rating badge describes the rating as "Rating <n> of 10", or "Not rated" when `rating` is null. */
  async assertMovieRating(title: string, rating: number | null): Promise<void> {
    const id = await this.itemIdByTitle(title);
    const description = rating === null ? "Not rated" : `Rating ${rating} of 10`;
    const badge = $(
      `android=new UiSelector().resourceId("${movieListTags.ratingBadge(id)}").description("${description}")`,
    );
    await this.reveal(() => badge);
    await expect(badge).toExist();
  }

  /**
   * The row of `title` shows its poster slot `movie_list_poster_<id>`. The slot is tagged with or without a
   * stored poster (a placeholder otherwise), so the stored URL is proved by reopening the movie.
   */
  async assertMoviePoster(title: string): Promise<void> {
    const id = await this.itemIdByTitle(title);
    const poster = this.byTag(movieListTags.poster(id));
    await this.reveal(() => poster);
    await this.waitForVisible(poster, ITEM_TIMEOUT_MS);
  }

  /** A locator of a text line of the row of `title`, a child of the tagged item. `selector` is a UiSelector text matcher call. */
  private async rowLine(title: string, selector: string): Promise<() => Element> {
    const id = await this.itemIdByTitle(title);
    return () =>
      $(
        `android=new UiSelector().resourceId("${movieListTags.item(id)}")` +
          `.childSelector(new UiSelector().${selector})`,
      );
  }

  /** The row shows "director · year" (only the present parts), for example "C. Fictional · 2021". */
  async assertMovieLine(title: string, line: string): Promise<void> {
    const element = await this.rowLine(title, `text("${quote(line)}")`);
    await this.reveal(element);
    await this.waitForVisible(element(), ITEM_TIMEOUT_MS);
  }

  /** The row shows "Watched <yyyy-MM-dd>". The date is today on the device, so only the shape is pinned. */
  async assertMovieWatched(title: string): Promise<void> {
    const element = await this.rowLine(title, String.raw`textMatches("^Watched \d{4}-\d{2}-\d{2}$")`);
    await this.reveal(element);
    await this.waitForVisible(element(), ITEM_TIMEOUT_MS);
  }

  /** The row shows "Watched <day>" for one of `days` (`yyyy-MM-dd`; two days when the test straddles midnight). */
  async assertMovieWatchedOn(title: string, days: readonly string[]): Promise<void> {
    const pattern = `^Watched (${days.join("|")})$`;
    const element = await this.rowLine(title, `textMatches("${quote(pattern)}")`);
    await this.reveal(element);
    await this.waitForVisible(element(), ITEM_TIMEOUT_MS);
  }

  /**
   * Selects the "Watched" (`finished`) or "Want to watch" (`wishlist`) tab and waits until it announces itself
   * selected. The tabs are fixed above the list, so they never need revealing.
   */
  async selectTab(status: EntryStatusOption): Promise<void> {
    const tab = (): Element => this.byTag(movieListTags.tab(status));
    await this.tap(tab());
    await browser.waitUntil(async () => this.isChosen(tab()), {
      timeout: ITEM_TIMEOUT_MS,
      timeoutMsg: `The ${status} movie tab did not become selected`,
    });
  }

  /** The titles of the rows on screen, top to bottom: the first text of each row (the poster has none). */
  async rowTitles(): Promise<string[]> {
    const titles: string[] = [];
    for (const item of await this.byTagPattern(MOVIE_LIST_ITEM_SELECTOR_REGEX)) {
      // A row has several texts (title, author or director, actions); the first one is the title.
      const texts = await item.$$('android=new UiSelector().className("android.widget.TextView")');
      const first = texts[0];
      if (first) titles.push(await first.getText());
    }
    return titles;
  }

  /** Taps "Mark as watched" on the Want to watch row of `title`; the form opens with "Watched" and today's date. */
  async markFinished(title: string): Promise<void> {
    const id = await this.itemIdByTitle(title);
    await this.tap(this.byTag(movieListTags.markFinishedButton(id)));
  }

  /** The date-range, sort and minimum-rating controls are chips at the top of the list (S8). */
  async selectDateRange(option: DateRangeOption): Promise<void> {
    await this.tap(this.byTag(movieListTags.filter(option)));
  }

  async selectSort(option: SortOption): Promise<void> {
    await this.tap(this.byTag(movieListTags.sort(option)));
  }

  async selectMinRating(option: MinRatingOption): Promise<void> {
    await this.tap(this.byTag(movieListTags.minRating(option)));
  }

  /** The filter-empty message "No movies match this minimum rating. ..." is shown. */
  async assertFilterEmpty(): Promise<void> {
    const message = this.byTag(movieListTags.filterEmpty);
    await this.reveal(() => message);
    await this.waitForVisible(message, ITEM_TIMEOUT_MS);
  }

  /** Taps the top-bar magnifier; the search field replaces the title. */
  async openSearch(): Promise<void> {
    await this.tap(this.searchButton);
    await this.waitForVisible(this.searchField);
  }

  /** Replaces the query with `text`, then hides the keyboard so the rows below it are on screen. */
  async search(text: string): Promise<void> {
    await this.typeText(() => this.searchField, text);
    await this.hideKeyboard();
  }

  /** Taps the close action; the field goes away and the magnifier is back. */
  async closeSearch(): Promise<void> {
    await this.tap(this.searchCloseButton);
    await this.searchField.waitForExist({ timeout: ITEM_TIMEOUT_MS, reverse: true });
    await this.waitForVisible(this.searchButton);
  }

  async assertNoMatches(): Promise<void> {
    const message = $(
      `android=new UiSelector().resourceId("${movieListTags.searchEmpty}").text("No movies match your search.")`,
    );
    await this.reveal(() => message);
    await this.waitForVisible(message, ITEM_TIMEOUT_MS);
  }

  /** The count line above the rows, for example "1 of 2 movies matching the search". */
  async assertCountLine(text: string): Promise<void> {
    const line = $(`android=new UiSelector().resourceId("${movieListTags.count}").text("${quote(text)}")`);
    await this.reveal(() => line);
    await this.waitForVisible(line, ITEM_TIMEOUT_MS);
  }

  async assertDeleteDialogOpen(): Promise<void> {
    await this.waitForVisible(this.deleteDialog);
    await this.waitForVisible(this.confirmButton);
    await this.waitForVisible(this.cancelButton);
  }

  async assertDeleteDialogClosed(): Promise<void> {
    await this.deleteDialog.waitForExist({ timeout: ITEM_TIMEOUT_MS, reverse: true });
  }
}

export const movieList = new MovieListPage();
