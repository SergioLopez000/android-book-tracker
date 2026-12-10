/**
 * Mirror of the Kotlin test tags (`BookListTags.kt`, `BookEditTags.kt`, and the search tags of `ListsTags.kt`).
 * Robolectric pins the Kotlin side; the e2e run pins this side. Renaming a tag
 * in the app is a breaking change for this suite.
 */

/** Matches a list item tag and captures its string id (letters, digits, `-` and `_`, as in a UUID or a Firestore id). */
export const LIST_ITEM_PATTERN = /^book_list_item_([A-Za-z0-9_-]+)$/;

/** The same pattern as a UiAutomator `resourceIdMatches` argument (UiSelector takes the regex source as is: one backslash). */
export const LIST_ITEM_SELECTOR_REGEX = String.raw`^book_list_item_[A-Za-z0-9_-]+$`;

/** The minimum-rating options, as the lowercased Kotlin `MinRatingFilter` names. */
export type MinRatingOption = "all" | "five_plus" | "eight_plus";

/** The sort options ("Date", "Rating"), as the lowercased Kotlin `BookSort` names. */
export type SortOption = "date_finished_desc" | "rating_desc";

export const bookListTags = {
  addButton: "book_list_add_button",
  loading: "book_list_loading",
  emptyState: "book_list_empty_state",
  list: "book_list",
  deleteDialog: "book_list_delete_dialog",
  deleteConfirmButton: "book_list_delete_confirm_button",
  deleteCancelButton: "book_list_delete_cancel_button",
  count: "book_list_count",
  searchButton: "book_list_search_button",
  searchField: "book_list_search_field",
  searchCloseButton: "book_list_search_close_button",
  searchEmpty: "book_list_search_empty",
  item: (id: string): string => `book_list_item_${id}`,
  removeButton: (id: string): string => `book_list_remove_button_${id}`,
  ratingBadge: (id: string): string => `book_list_rating_badge_${id}`,
  minRating: (option: MinRatingOption): string => `book_list_min_rating_${option}`,
  sort: (option: SortOption): string => `book_list_sort_${option}`,
} as const;

/** The search tags of the shared-list detail. No flow drives that screen (Robolectric covers it); this pins the names. */
export const listDetailTags = {
  searchButton: "list_detail_search_button",
  searchField: "list_detail_search_field",
  searchCloseButton: "list_detail_search_close_button",
  searchEmpty: "list_detail_search_empty",
} as const;

export const bookEditTags = {
  searchField: "book_edit_search_field",
  searchButton: "book_edit_search_button",
  titleField: "book_edit_title_field",
  authorField: "book_edit_author_field",
  reviewField: "book_edit_review_field",
  cancelButton: "book_edit_cancel_button",
  saveButton: "book_edit_save_button",
  ratingSlider: "book_edit_rating_slider",
  ratingReadout: "book_edit_rating_readout",
  ratingClearButton: "book_edit_rating_clear_button",
} as const;
