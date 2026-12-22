import assert from "node:assert/strict";
import { test } from "node:test";
import {
  bookEditTags,
  bookListTags,
  LIST_ITEM_PATTERN,
  listDetailTags,
  LIST_ITEM_SELECTOR_REGEX,
  MOVIE_LIST_ITEM_PATTERN,
  MOVIE_LIST_ITEM_SELECTOR_REGEX,
  movieEditTags,
  movieListTags,
  sectionNavTags,
  statsTags,
} from "./tags.ts";
import * as tags from "./tags.ts";

const UUID = "3f2b8c1e-9a4d-4e6f-b1c2-0d9e8f7a6b5c";

test("per-item list tags embed the string id", () => {
  assert.equal(bookListTags.item(UUID), `book_list_item_${UUID}`);
  assert.equal(bookListTags.removeButton(UUID), `book_list_remove_button_${UUID}`);
});

test("distinct ids build distinct tags", () => {
  assert.equal(bookListTags.item("a_b-1"), "book_list_item_a_b-1");
  assert.equal(bookListTags.item("7"), "book_list_item_7");
  assert.equal(bookListTags.removeButton("a_b-1"), "book_list_remove_button_a_b-1");
});

test("the rating slider, readout and clear action mirror the Kotlin tags", () => {
  assert.equal(bookEditTags.ratingSlider, "book_edit_rating_slider");
  assert.equal(bookEditTags.ratingReadout, "book_edit_rating_readout");
  assert.equal(bookEditTags.ratingClearButton, "book_edit_rating_clear_button");
});

test("each list row has its own rating badge tag", () => {
  assert.equal(bookListTags.ratingBadge("x"), "book_list_rating_badge_x");
  assert.equal(bookListTags.ratingBadge(UUID), `book_list_rating_badge_${UUID}`);
  assert.notEqual(bookListTags.ratingBadge("a"), bookListTags.ratingBadge("b"));
});

test("each minimum-rating option mirrors the Kotlin tag", () => {
  assert.equal(bookListTags.minRating("all"), "book_list_min_rating_all");
  assert.equal(bookListTags.minRating("five_plus"), "book_list_min_rating_five_plus");
  assert.equal(bookListTags.minRating("eight_plus"), "book_list_min_rating_eight_plus");
});

test("each sort option mirrors the Kotlin tag", () => {
  assert.equal(bookListTags.sort("date_finished_desc"), "book_list_sort_date_finished_desc");
  assert.equal(bookListTags.sort("rating_desc"), "book_list_sort_rating_desc");
});

test("the half-star rating tags are gone", () => {
  assert.equal("ratingTagSuffix" in tags, false);
  assert.equal("rating" in bookEditTags, false);
});

test("static tags mirror the Kotlin constants", () => {
  assert.equal(bookListTags.addButton, "book_list_add_button");
  assert.equal(bookListTags.emptyState, "book_list_empty_state");
  assert.equal(bookListTags.deleteConfirmButton, "book_list_delete_confirm_button");
  assert.equal(bookListTags.deleteCancelButton, "book_list_delete_cancel_button");
  assert.equal(bookEditTags.titleField, "book_edit_title_field");
  assert.equal(bookEditTags.saveButton, "book_edit_save_button");
});

test("the book list search tags and the count line mirror BookListTags.kt", () => {
  assert.equal(bookListTags.searchButton, "book_list_search_button");
  assert.equal(bookListTags.searchField, "book_list_search_field");
  assert.equal(bookListTags.searchCloseButton, "book_list_search_close_button");
  assert.equal(bookListTags.searchEmpty, "book_list_search_empty");
  assert.equal(bookListTags.count, "book_list_count");
});

test("the list detail search tags mirror ListsTags.kt", () => {
  assert.equal(listDetailTags.searchButton, "list_detail_search_button");
  assert.equal(listDetailTags.searchField, "list_detail_search_field");
  assert.equal(listDetailTags.searchCloseButton, "list_detail_search_close_button");
  assert.equal(listDetailTags.searchEmpty, "list_detail_search_empty");
});

test("the list item pattern captures string ids", () => {
  assert.equal(LIST_ITEM_PATTERN.exec(`book_list_item_${UUID}`)?.[1], UUID);
  assert.equal(LIST_ITEM_PATTERN.exec("book_list_item_a_b-1")?.[1], "a_b-1");
  assert.equal(LIST_ITEM_PATTERN.exec("book_list_item_42")?.[1], "42");
  assert.equal(LIST_ITEM_PATTERN.test("book_list_item_"), false);
  assert.equal(LIST_ITEM_PATTERN.test("book_list_item_a b"), false);
  assert.equal(LIST_ITEM_PATTERN.test("book_list_item_a.b"), false);
  assert.equal(LIST_ITEM_PATTERN.test("book_list_remove_button_7"), false);
  assert.equal(LIST_ITEM_PATTERN.test("xbook_list_item_7"), false);
});

test("the selector regex source is the pattern source with a single backslash", () => {
  assert.equal(LIST_ITEM_SELECTOR_REGEX, "^book_list_item_[A-Za-z0-9_-]+$");
  assert.equal(LIST_ITEM_SELECTOR_REGEX, LIST_ITEM_PATTERN.source.replace("(", "").replace(")", ""));
});

test("the bottom bar tags mirror the Kotlin Section enum", () => {
  assert.equal(sectionNavTags.books, "section_nav_books");
  assert.equal(sectionNavTags.movies, "section_nav_movies");
  assert.equal(sectionNavTags.lists, "section_nav_lists");
});

test("the static movie list tags mirror MovieListTags.kt", () => {
  assert.equal(movieListTags.list, "movie_list");
  assert.equal(movieListTags.addButton, "movie_list_add_button");
  assert.equal(movieListTags.loading, "movie_list_loading");
  assert.equal(movieListTags.emptyState, "movie_list_empty_state");
  assert.equal(movieListTags.filterEmpty, "movie_list_filter_empty");
  assert.equal(movieListTags.count, "movie_list_count");
  assert.equal(movieListTags.searchButton, "movie_list_search_button");
  assert.equal(movieListTags.searchField, "movie_list_search_field");
  assert.equal(movieListTags.searchCloseButton, "movie_list_search_close_button");
  assert.equal(movieListTags.searchEmpty, "movie_list_search_empty");
  assert.equal(movieListTags.deleteDialog, "movie_list_delete_dialog");
  assert.equal(movieListTags.deleteConfirmButton, "movie_list_delete_confirm_button");
  assert.equal(movieListTags.deleteCancelButton, "movie_list_delete_cancel_button");
});

test("the movie list builders embed the string id, filter, rating and sort", () => {
  assert.equal(movieListTags.item(UUID), `movie_list_item_${UUID}`);
  assert.equal(movieListTags.removeButton(UUID), `movie_list_remove_button_${UUID}`);
  assert.equal(movieListTags.ratingBadge("a_b-1"), "movie_list_rating_badge_a_b-1");
  assert.equal(movieListTags.poster(UUID), `movie_list_poster_${UUID}`);
  assert.notEqual(movieListTags.ratingBadge("a"), movieListTags.ratingBadge("b"));
  assert.equal(movieListTags.filter("last_month"), "movie_list_filter_last_month");
  assert.equal(movieListTags.filter("last_year"), "movie_list_filter_last_year");
  assert.equal(movieListTags.filter("all_time"), "movie_list_filter_all_time");
  assert.equal(movieListTags.minRating("eight_plus"), "movie_list_min_rating_eight_plus");
  assert.equal(movieListTags.sort("rating_desc"), "movie_list_sort_rating_desc");
  assert.equal(movieListTags.sort("date_finished_desc"), "movie_list_sort_date_finished_desc");
});

test("the movie list item pattern captures string ids", () => {
  assert.equal(MOVIE_LIST_ITEM_PATTERN.exec(`movie_list_item_${UUID}`)?.[1], UUID);
  assert.equal(MOVIE_LIST_ITEM_PATTERN.test("movie_list_item_"), false);
  assert.equal(MOVIE_LIST_ITEM_PATTERN.test("book_list_item_7"), false);
  assert.equal(MOVIE_LIST_ITEM_SELECTOR_REGEX, "^movie_list_item_[A-Za-z0-9_-]+$");
});

test("the movie edit tags mirror MovieEditTags.kt", () => {
  assert.equal(movieEditTags.titleField, "movie_edit_title_field");
  assert.equal(movieEditTags.directorField, "movie_edit_director_field");
  assert.equal(movieEditTags.yearField, "movie_edit_year_field");
  assert.equal(movieEditTags.dateField, "movie_edit_date_field");
  assert.equal(movieEditTags.searchField, "movie_edit_search_field");
  assert.equal(movieEditTags.searchButton, "movie_edit_search_button");
  assert.equal(movieEditTags.searchStatus, "movie_edit_search_status");
  assert.equal(movieEditTags.searchResult(0), "movie_edit_search_result_0");
  assert.equal(movieEditTags.searchResult(1), "movie_edit_search_result_1");
  assert.equal(movieEditTags.poster, "movie_edit_poster");
  assert.equal(movieEditTags.posterClearButton, "movie_edit_poster_clear_button");
  assert.equal(movieEditTags.dateDialog, "movie_edit_date_dialog");
  assert.equal(movieEditTags.dateConfirmButton, "movie_edit_date_confirm_button");
  assert.equal(movieEditTags.reviewField, "movie_edit_review_field");
  assert.equal(movieEditTags.ratingSlider, "movie_edit_rating_slider");
  assert.equal(movieEditTags.ratingReadout, "movie_edit_rating_readout");
  assert.equal(movieEditTags.ratingClearButton, "movie_edit_rating_clear_button");
  assert.equal(movieEditTags.cancelButton, "movie_edit_cancel_button");
  assert.equal(movieEditTags.saveButton, "movie_edit_save_button");
  assert.equal(movieEditTags.notFound, "movie_edit_not_found");
  assert.equal(movieEditTags.notFoundBackButton, "movie_edit_not_found_back_button");
  assert.equal(movieEditTags.error("title"), "movie_edit_error_title");
  assert.equal(movieEditTags.error("year"), "movie_edit_error_year");
  assert.equal(movieEditTags.error("rating"), "movie_edit_error_rating");
  assert.equal(movieEditTags.error("date_watched"), "movie_edit_error_date_watched");
});

test("the statistics tags mirror StatsTags.kt", () => {
  for (const [section, prefix] of [["books", "book_stats"], ["movies", "movie_stats"]] as const) {
    const t = statsTags[section];
    assert.equal(t.list, prefix);
    assert.equal(t.loading, `${prefix}_loading`);
    assert.equal(t.emptyState, `${prefix}_empty_state`);
    assert.equal(t.backButton, `${prefix}_back_button`);
    assert.equal(t.row(2024), `${prefix}_row_2024`);
    assert.equal(t.bar(2024), `${prefix}_bar_2024`);
    assert.equal(t.count(2024), `${prefix}_count_2024`);
  }
});

test("the library tabs mirror BookListTags.tab and MovieListTags.tab", () => {
  assert.equal(bookListTags.tab("finished"), "book_list_tab_finished");
  assert.equal(bookListTags.tab("wishlist"), "book_list_tab_wishlist");
  assert.equal(movieListTags.tab("finished"), "movie_list_tab_finished");
  assert.equal(movieListTags.tab("wishlist"), "movie_list_tab_wishlist");
});

test("the Mark as read / Mark as watched actions embed the string id", () => {
  assert.equal(bookListTags.markFinishedButton(UUID), `book_list_mark_finished_button_${UUID}`);
  assert.equal(bookListTags.markFinishedButton("a_b-1"), "book_list_mark_finished_button_a_b-1");
  assert.equal(movieListTags.markFinishedButton(UUID), `movie_list_mark_finished_button_${UUID}`);
  assert.equal(movieListTags.markFinishedButton("7"), "movie_list_mark_finished_button_7");
  assert.notEqual(bookListTags.markFinishedButton("a"), bookListTags.markFinishedButton("b"));
});

test("the book status, warning and date finished tags mirror BookEditTags.kt", () => {
  assert.equal(bookEditTags.status("finished"), "book_edit_status_finished");
  assert.equal(bookEditTags.status("wishlist"), "book_edit_status_wishlist");
  assert.equal(bookEditTags.statusWarning, "book_edit_status_warning");
  assert.equal(bookEditTags.dateField, "book_edit_date_field");
  assert.equal(bookEditTags.dateDialog, "book_edit_date_dialog");
  assert.equal(bookEditTags.dateConfirmButton, "book_edit_date_confirm_button");
});

test("the book form error lines mirror BookEditTags.error", () => {
  assert.equal(bookEditTags.error("title"), "book_edit_error_title");
  assert.equal(bookEditTags.error("rating"), "book_edit_error_rating");
  assert.equal(bookEditTags.error("date_finished"), "book_edit_error_date_finished");
  assert.equal(bookEditTags.error("status"), "book_edit_error_status");
});

test("the movie status, warning and status error tags mirror MovieEditTags.kt", () => {
  assert.equal(movieEditTags.status("finished"), "movie_edit_status_finished");
  assert.equal(movieEditTags.status("wishlist"), "movie_edit_status_wishlist");
  assert.equal(movieEditTags.statusWarning, "movie_edit_status_warning");
  assert.equal(movieEditTags.error("status"), "movie_edit_error_status");
});

test("the statistics icons mirror BookListTags.kt and MovieListTags.kt", () => {
  assert.equal(bookListTags.statsButton, "book_list_stats_button");
  assert.equal(movieListTags.statsButton, "movie_list_stats_button");
});
