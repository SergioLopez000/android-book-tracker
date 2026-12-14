import type { BookFixture } from "../data/books.ts";
import { BasePage, type Element } from "./base.page.ts";
import { bookEditTags } from "./tags.ts";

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
