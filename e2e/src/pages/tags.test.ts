import assert from "node:assert/strict";
import { test } from "node:test";
import {
  bookEditTags,
  bookListTags,
  LIST_ITEM_PATTERN,
  listDetailTags,
  LIST_ITEM_SELECTOR_REGEX,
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
