import { $, browser } from "@wdio/globals";
import { BasePage, type Element } from "./base.page.ts";
import { bookListTags, type EntryStatusOption, LIST_ITEM_PATTERN, LIST_ITEM_SELECTOR_REGEX } from "./tags.ts";

const ITEM_TIMEOUT_MS = 20_000;

/** Escapes a value for use inside a double-quoted UiSelector string. */
function quote(value: string): string {
  return value.replaceAll("\\", "\\\\").replaceAll('"', '\\"');
}

/** Book list screen and its delete confirmation dialog. */
class BookListPage extends BasePage {
  private get addButton(): Element {
    return this.byTag(bookListTags.addButton);
  }

  private get emptyState(): Element {
    return this.byTag(bookListTags.emptyState);
  }

  private get deleteDialog(): Element {
    return this.byTag(bookListTags.deleteDialog);
  }

  private get confirmButton(): Element {
    return this.byTag(bookListTags.deleteConfirmButton);
  }

  private get cancelButton(): Element {
    return this.byTag(bookListTags.deleteCancelButton);
  }

  private get searchButton(): Element {
    return this.byTag(bookListTags.searchButton);
  }

  private get searchField(): Element {
    return this.byTag(bookListTags.searchField);
  }

  private get searchCloseButton(): Element {
    return this.byTag(bookListTags.searchCloseButton);
  }

  /** The list item card whose title is `title`. The title is on a child node of the tagged item (SP2). */
  private itemTitle(title: string): Element {
    return $(
      `android=new UiSelector().resourceIdMatches("${LIST_ITEM_SELECTOR_REGEX}")` +
        `.childSelector(new UiSelector().text("${quote(title)}"))`,
    );
  }

  /** Id of the book shown with `title`: the string suffix of its `book_list_item_<id>` resource id. */
  async itemIdByTitle(title: string): Promise<string> {
    await this.waitForVisible(this.itemTitle(title), ITEM_TIMEOUT_MS);
    for (const item of await this.byTagPattern(LIST_ITEM_SELECTOR_REGEX)) {
      const hasTitle = await item.$(`android=new UiSelector().text("${quote(title)}")`).isExisting();
      if (hasTitle) {
        const match = LIST_ITEM_PATTERN.exec((await item.getAttribute("resource-id")) ?? "");
        if (match?.[1] !== undefined) return match[1];
      }
    }
    throw new Error(`No list item with an id shows the title "${title}"`);
  }

  private get statsButton(): Element {
    return this.byTag(bookListTags.statsButton);
  }

  /** Taps the top-bar statistics icon ("Show book statistics"). */
  async openStatistics(): Promise<void> {
    await this.tap(this.statsButton);
  }

  async tapAdd(): Promise<void> {
    await this.tap(this.addButton);
  }

  async openBook(title: string): Promise<void> {
    await this.tap(this.itemTitle(title));
  }

  async requestRemove(title: string): Promise<void> {
    const id = await this.itemIdByTitle(title);
    const remove = this.byTag(bookListTags.removeButton(id));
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

  async assertBookShown(title: string): Promise<void> {
    await this.waitForVisible(this.itemTitle(title));
  }

  async assertBookAbsent(title: string): Promise<void> {
    await this.itemTitle(title).waitForExist({ timeout: ITEM_TIMEOUT_MS, reverse: true });
  }

  /** The row's rating badge describes the rating as "Rating <n> of 10", or "Not rated" when `rating` is null. */
  async assertBookRating(title: string, rating: number | null): Promise<void> {
    const id = await this.itemIdByTitle(title);
    const description = rating === null ? "Not rated" : `Rating ${rating} of 10`;
    const badge = $(
      `android=new UiSelector().resourceId("${bookListTags.ratingBadge(id)}").description("${description}")`,
    );
    await this.reveal(() => badge);
    await expect(badge).toExist();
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
      `android=new UiSelector().resourceId("${bookListTags.searchEmpty}").text("No books match your search.")`,
    );
    await this.reveal(() => message);
    await this.waitForVisible(message, ITEM_TIMEOUT_MS);
  }

  /** The count line above the rows, for example "1 of 2 books matching the search". */
  async assertCountLine(text: string): Promise<void> {
    const line = $(`android=new UiSelector().resourceId("${bookListTags.count}").text("${quote(text)}")`);
    await this.reveal(() => line);
    await this.waitForVisible(line, ITEM_TIMEOUT_MS);
  }

  /**
   * Selects the "Read" (`finished`) or "Want to read" (`wishlist`) tab and waits until it announces itself
   * selected. The tabs are fixed above the list, so they never need revealing.
   */
  async selectTab(status: EntryStatusOption): Promise<void> {
    const tab = (): Element => this.byTag(bookListTags.tab(status));
    await this.tap(tab());
    await browser.waitUntil(async () => this.isChosen(tab()), {
      timeout: ITEM_TIMEOUT_MS,
      timeoutMsg: `The ${status} book tab did not become selected`,
    });
  }

  /**
   * The titles of the rows on screen, top to bottom. The title is the first text of a row: the cover is an
   * image or a described box, and the author and the actions come after it.
   */
  async rowTitles(): Promise<string[]> {
    const titles: string[] = [];
    for (const item of await this.byTagPattern(LIST_ITEM_SELECTOR_REGEX)) {
      // A row has several texts (title, author or director, actions); the first one is the title.
      const texts = await item.$$('android=new UiSelector().className("android.widget.TextView")');
      const first = texts[0];
      if (first) titles.push(await first.getText());
    }
    return titles;
  }

  /** Taps "Mark as read" on the Want to read row of `title`; the form opens with "Read" and today's date. */
  async markFinished(title: string): Promise<void> {
    const id = await this.itemIdByTitle(title);
    await this.tap(this.byTag(bookListTags.markFinishedButton(id)));
  }

  /** The row of `title` shows no `comment` line (a Read row shows the comment only when it is not blank). */
  async assertNoComment(title: string, comment: string): Promise<void> {
    const id = await this.itemIdByTitle(title);
    const line = $(
      `android=new UiSelector().resourceId("${bookListTags.item(id)}")` +
        `.childSelector(new UiSelector().text("${quote(comment)}"))`,
    );
    await line.waitForExist({ timeout: ITEM_TIMEOUT_MS, reverse: true });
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

export const bookList = new BookListPage();
