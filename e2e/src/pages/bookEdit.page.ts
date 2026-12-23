import { $, browser } from "@wdio/globals";
import type { BookFixture } from "../data/books.ts";
import { BasePage, type Element } from "./base.page.ts";
import { bookEditTags, type EntryStatusOption } from "./tags.ts";

const FORM_TIMEOUT_MS = 20_000;

/** The `yyyy-MM-dd` shape of the date field (`LocalDate.toString()`). */
const ISO_DAY = /^\d{4}-\d{2}-\d{2}$/;

/** Book edit screen (add and edit share it). */
class BookEditPage extends BasePage {
  private get titleField(): Element {
    return this.byTag(bookEditTags.titleField);
  }

  private get authorField(): Element {
    return this.byTag(bookEditTags.authorField);
  }

  private get reviewField(): Element {
    return this.byTag(bookEditTags.reviewField);
  }

  private get saveButton(): Element {
    return this.byTag(bookEditTags.saveButton);
  }

  private get ratingSlider(): Element {
    return this.byTag(bookEditTags.ratingSlider);
  }

  private get ratingClearButton(): Element {
    return this.byTag(bookEditTags.ratingClearButton);
  }

  private get dateField(): Element {
    return this.byTag(bookEditTags.dateField);
  }

  private status(status: EntryStatusOption): Element {
    return this.byTag(bookEditTags.status(status));
  }

  /**
   * Selects "Read" (`finished`) or "Want to read" (`wishlist`) in the "Status" control and waits until that
   * option announces itself selected. Only personal books show the control.
   */
  async selectStatus(status: EntryStatusOption): Promise<void> {
    await this.hideKeyboard();
    await this.tap(this.status(status));
    await this.assertStatusSelected(status);
  }

  async assertStatusSelected(status: EntryStatusOption): Promise<void> {
    await this.reveal(() => this.status(status));
    await browser.waitUntil(async () => this.isChosen(this.status(status)), {
      timeout: FORM_TIMEOUT_MS,
      timeoutMsg: `The ${status} book status is not selected`,
    });
  }

  /** The warning shown when a read book is switched to "Want to read" (date, rating and comment go away). */
  async assertStatusWarning(): Promise<void> {
    const warning = this.byTag(bookEditTags.statusWarning);
    await this.reveal(() => warning);
    await this.waitForVisible(warning, FORM_TIMEOUT_MS);
  }

  /** The "Date finished" value, `yyyy-MM-dd` (shown only while "Read" is selected). */
  async readDate(): Promise<string> {
    await this.hideKeyboard();
    await this.reveal(() => this.dateField);
    await this.waitForVisible(this.dateField, FORM_TIMEOUT_MS);
    let date = "";
    await browser.waitUntil(
      async () => {
        date = (await this.dateField.getText()).trim();
        return ISO_DAY.test(date);
      },
      { timeout: FORM_TIMEOUT_MS, timeoutMsg: "The date finished field shows no yyyy-MM-dd date" },
    );
    return date;
  }

  /**
   * Opens the date finished picker with "Choose date finished" and confirms it with its OK button, keeping the
   * preset day; returns the field's date afterwards. The picker dialog carries its own `e2eRoot`, so the dialog
   * and its OK button are found by tag; the field's icon has no tag and is found by its description.
   */
  async pickDate(): Promise<string> {
    await this.hideKeyboard();
    const open = (): Element => $('android=new UiSelector().description("Choose date finished")');
    await this.reveal(open);
    await this.tap(open());
    const dialog = this.byTag(bookEditTags.dateDialog);
    await this.waitForVisible(dialog, FORM_TIMEOUT_MS);
    await this.byTag(bookEditTags.dateConfirmButton).click();
    await dialog.waitForExist({ timeout: FORM_TIMEOUT_MS, reverse: true });
    return this.readDate();
  }

  /**
   * "Not rated" on the form: the slider is shown and there is no "Clear" action, which exists only while a
   * rating is set (the readout text is hidden from accessibility).
   */
  async assertNotRated(): Promise<void> {
    await this.hideKeyboard();
    await this.reveal(() => this.ratingSlider);
    await this.waitForVisible(this.ratingSlider, FORM_TIMEOUT_MS);
    await this.ratingClearButton.waitForExist({ timeout: FORM_TIMEOUT_MS, reverse: true });
  }

  /** Fills the title and the author of a want-to-read book (the form hides date, rating and comment) and saves. */
  async fillWishlistAndSave(book: Pick<BookFixture, "title" | "author">): Promise<void> {
    await this.typeTitle(book.title);
    await this.typeAuthor(book.author);
    await this.save();
  }

  async typeTitle(title: string): Promise<void> {
    await this.typeText(() => this.titleField, title);
  }

  async typeAuthor(author: string): Promise<void> {
    await this.typeText(() => this.authorField, author);
  }

  async typeReview(review: string): Promise<void> {
    await this.typeText(() => this.reviewField, review);
  }

  /** Sets the rating with one tap on the slider (see `tapRatingStop`). */
  async setRating(value: number): Promise<void> {
    await this.tapRatingStop(
      () => this.ratingSlider,
      () => this.ratingClearButton,
      value,
    );
  }

  /** Empties the rating with the "Clear" action; the action disappears once the rating is empty. */
  async clearRating(): Promise<void> {
    await this.hideKeyboard();
    await this.tap(this.ratingClearButton);
    await this.ratingClearButton.waitForExist({ reverse: true });
  }

  async save(): Promise<void> {
    await this.hideKeyboard();
    await this.tap(this.saveButton);
  }

  /** Fills every field (typing replaces the current text, so it also edits an opened book) and saves. */
  async fillAndSave(book: BookFixture): Promise<void> {
    await this.typeTitle(book.title);
    await this.typeAuthor(book.author);
    await this.typeReview(book.review);
    if (book.rating === null) {
      await this.reveal(() => this.ratingSlider);
      if (await this.ratingClearButton.isExisting()) await this.clearRating();
    } else {
      await this.setRating(book.rating);
    }
    await this.save();
  }
}

export const bookEdit = new BookEditPage();
