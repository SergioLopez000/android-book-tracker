import { $, browser } from "@wdio/globals";
import type { MovieFixture } from "../data/movies.ts";
import { BasePage, type Element } from "./base.page.ts";
import { movieEditTags } from "./tags.ts";

const LOOKUP_TIMEOUT_MS = 20_000;

/** Escapes a value for use inside a double-quoted UiSelector string. */
function quote(value: string): string {
  return value.replaceAll("\\", "\\\\").replaceAll('"', '\\"');
}

/** Movie edit screen (add and edit share it). The date watched keeps its default, today. */
class MovieEditPage extends BasePage {
  private get searchField(): Element {
    return this.byTag(movieEditTags.searchField);
  }

  private get searchButton(): Element {
    return this.byTag(movieEditTags.searchButton);
  }

  private get poster(): Element {
    return this.byTag(movieEditTags.poster);
  }

  private get posterClearButton(): Element {
    return this.byTag(movieEditTags.posterClearButton);
  }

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

  /** Types `query` in "Search by title" (add screen only) and taps "Search". */
  async searchTitle(query: string): Promise<void> {
    await this.typeText(() => this.searchField, query);
    await this.hideKeyboard();
    await this.tap(this.searchButton);
  }

  /** Result `index` (zero-based) reads `text`, "title (year)". The text is on the tagged node or on a child of it. */
  async assertSearchResult(index: number, text: string): Promise<void> {
    const tag = movieEditTags.searchResult(index);
    const own = (): Element => $(`android=new UiSelector().resourceId("${tag}").text("${quote(text)}")`);
    const child = (): Element =>
      $(`android=new UiSelector().resourceId("${tag}").childSelector(new UiSelector().text("${quote(text)}"))`);
    await this.reveal(() => this.byTag(tag));
    await browser.waitUntil(async () => (await own().isExisting()) || (await child().isExisting()), {
      timeout: LOOKUP_TIMEOUT_MS,
      timeoutMsg: `Search result ${index} does not read "${text}"`,
    });
  }

  /** Chooses result `index` (zero-based); the form is prefilled and the results go away. */
  async chooseSearchResult(index: number): Promise<void> {
    const result = this.byTag(movieEditTags.searchResult(index));
    await this.hideKeyboard();
    await this.tap(result, LOOKUP_TIMEOUT_MS);
    await result.waitForExist({ timeout: LOOKUP_TIMEOUT_MS, reverse: true });
  }

  /** The lookup status line (searching, no matches or unavailable) reads `text`. */
  async assertSearchStatus(text: string): Promise<void> {
    const status = $(`android=new UiSelector().resourceId("${movieEditTags.searchStatus}").text("${quote(text)}")`);
    await this.reveal(() => status);
    await this.waitForVisible(status, LOOKUP_TIMEOUT_MS);
  }

  async assertTitle(title: string): Promise<void> {
    await this.assertFieldText(() => this.titleField, title, "title");
  }

  async assertYear(year: number): Promise<void> {
    await this.assertFieldText(() => this.yearField, String(year), "year");
  }

  /** The poster preview is shown and announced "<title> poster". */
  async assertPosterShown(title: string): Promise<void> {
    const preview = $(
      `android=new UiSelector().resourceId("${movieEditTags.poster}").description("${quote(`${title} poster`)}")`,
    );
    await this.reveal(() => preview);
    await this.waitForVisible(preview, LOOKUP_TIMEOUT_MS);
    await this.reveal(() => this.posterClearButton);
    await this.waitForVisible(this.posterClearButton);
  }

  /** No poster preview and no "Remove poster" action anywhere on the form. */
  async assertNoPoster(): Promise<void> {
    await this.hideKeyboard();
    await this.reveal(() => this.saveButton);
    await this.waitForVisible(this.saveButton);
    await this.poster.waitForExist({ timeout: LOOKUP_TIMEOUT_MS, reverse: true });
    await this.posterClearButton.waitForExist({ timeout: LOOKUP_TIMEOUT_MS, reverse: true });
  }

  /** Taps "Remove poster"; the preview and the action go away. */
  async removePoster(): Promise<void> {
    await this.hideKeyboard();
    await this.tap(this.posterClearButton);
    await this.poster.waitForExist({ timeout: LOOKUP_TIMEOUT_MS, reverse: true });
    await this.posterClearButton.waitForExist({ timeout: LOOKUP_TIMEOUT_MS, reverse: true });
  }

  private async assertFieldText(locate: () => Element, text: string, name: string): Promise<void> {
    await this.reveal(locate);
    await this.waitForVisible(locate(), LOOKUP_TIMEOUT_MS);
    await browser.waitUntil(async () => (await locate().getText()) === text, {
      timeout: LOOKUP_TIMEOUT_MS,
      timeoutMsg: `The ${name} field does not read "${text}"`,
    });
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
