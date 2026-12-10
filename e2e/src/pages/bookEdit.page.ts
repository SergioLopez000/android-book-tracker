import { driver } from "@wdio/globals";
import type { BookFixture } from "../data/books.ts";
import { BasePage, type Element } from "./base.page.ts";
import { bookEditTags } from "./tags.ts";

/**
 * Half the `RatingSlider` thumb slot (24 dp): the Material3 slider insets its first and last stop by half the thumb
 * width from the node edges, so stop n sits at `left + inset + (width - 2 * inset) * (n - 1) / 9`.
 */
const RATING_SLIDER_INSET_DP = 12;
const RATING_MIN = 1;
const RATING_MAX = 10;
const ANDROID_BASE_DPI = 160;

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

  async typeTitle(title: string): Promise<void> {
    await this.typeText(() => this.titleField, title);
  }

  async typeAuthor(author: string): Promise<void> {
    await this.typeText(() => this.authorField, author);
  }

  async typeReview(review: string): Promise<void> {
    await this.typeText(() => this.reviewField, review);
  }

  /**
   * Sets the rating with one coordinate tap on the single slider node, at the stop for `value` computed from the
   * node bounds (design D10). The readout is hidden from accessibility, so the tap is checked by the "Clear"
   * action appearing; the exact value is pinned by the list badge ("Rating n of 10") after saving.
   */
  async setRating(value: number): Promise<void> {
    if (!Number.isInteger(value) || value < RATING_MIN || value > RATING_MAX) {
      throw new Error(`Rating ${value} is not an integer from ${RATING_MIN} to ${RATING_MAX}`);
    }
    await this.hideKeyboard();
    await this.reveal(() => this.ratingSlider);
    const slider = this.ratingSlider;
    const dpi = Number(await driver.getDisplayDensity());
    const inset = (RATING_SLIDER_INSET_DP * dpi) / ANDROID_BASE_DPI;
    const { x, y } = await slider.getLocation();
    const { width, height } = await slider.getSize();
    const fraction = (value - RATING_MIN) / (RATING_MAX - RATING_MIN);
    await driver.execute("mobile: clickGesture", {
      x: Math.round(x + inset + (width - 2 * inset) * fraction),
      y: Math.round(y + height / 2),
    });
    await this.reveal(() => this.ratingClearButton);
    await this.waitForVisible(this.ratingClearButton);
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
