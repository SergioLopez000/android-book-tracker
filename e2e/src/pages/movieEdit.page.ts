import type { MovieFixture } from "../data/movies.ts";
import { BasePage, type Element } from "./base.page.ts";
import { movieEditTags } from "./tags.ts";

/** Movie edit screen (add and edit share it). The date watched keeps its default, today. */
class MovieEditPage extends BasePage {
  private get titleField(): Element {
    return this.byTag(movieEditTags.titleField);
  }

  private get directorField(): Element {
    return this.byTag(movieEditTags.directorField);
  }

  private get yearField(): Element {
    return this.byTag(movieEditTags.yearField);
  }

  private get reviewField(): Element {
    return this.byTag(movieEditTags.reviewField);
  }

  private get saveButton(): Element {
    return this.byTag(movieEditTags.saveButton);
  }

  private get ratingSlider(): Element {
    return this.byTag(movieEditTags.ratingSlider);
  }

  private get ratingClearButton(): Element {
    return this.byTag(movieEditTags.ratingClearButton);
  }

  async typeTitle(title: string): Promise<void> {
    await this.typeText(() => this.titleField, title);
  }

  async typeDirector(director: string): Promise<void> {
    await this.typeText(() => this.directorField, director);
  }

  /** Types the year (digits only); an empty text clears the field. */
  async typeYear(year: number | null): Promise<void> {
    await this.typeText(() => this.yearField, year === null ? "" : String(year));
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

  /** Fills every field (typing replaces the current text, so it also edits an opened movie) and saves. */
  async fillAndSave(movie: MovieFixture): Promise<void> {
    await this.typeTitle(movie.title);
    await this.typeDirector(movie.director);
    await this.typeYear(movie.year);
    await this.typeReview(movie.review);
    if (movie.rating === null) {
      await this.reveal(() => this.ratingSlider);
      if (await this.ratingClearButton.isExisting()) await this.clearRating();
    } else {
      await this.setRating(movie.rating);
    }
    await this.save();
  }
}

export const movieEdit = new MovieEditPage();
