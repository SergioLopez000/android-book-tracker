import assert from "node:assert/strict";
import { test } from "node:test";
import {
  bookEditTags,
  bookListTags,
  LIST_ITEM_PATTERN,
  LIST_ITEM_SELECTOR_REGEX,
  ratingTagSuffix,
} from "./tags.ts";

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

test("rating tags use the locale-free suffix", () => {
  assert.equal(ratingTagSuffix(4.5), "4_5");
  assert.equal(ratingTagSuffix(5), "5_0");
  assert.equal(ratingTagSuffix(0.5), "0_5");
  assert.equal(bookEditTags.rating(4.5), "book_edit_rating_4_5");
  assert.equal(bookEditTags.rating(5), "book_edit_rating_5_0");
});

test("static tags mirror the Kotlin constants", () => {
  assert.equal(bookListTags.addButton, "book_list_add_button");
  assert.equal(bookListTags.emptyState, "book_list_empty_state");
  assert.equal(bookListTags.deleteConfirmButton, "book_list_delete_confirm_button");
  assert.equal(bookListTags.deleteCancelButton, "book_list_delete_cancel_button");
  assert.equal(bookEditTags.titleField, "book_edit_title_field");
  assert.equal(bookEditTags.saveButton, "book_edit_save_button");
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
