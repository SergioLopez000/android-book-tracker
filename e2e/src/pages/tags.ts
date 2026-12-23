/**
 * Mirror of the Kotlin test tags (`BookListTags.kt`, `BookEditTags.kt`, the search tags of `ListsTags.kt`,
 * `SectionNavigation.kt` (`Section`), `MovieListTags.kt`, `MovieEditTags.kt` and `StatsTags.kt`).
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

/**
 * The entry statuses, as the lowercased Kotlin `EntryStatus` names: the library tabs ("Read" / "Want to read",
 * "Watched" / "Want to watch") and the form's "Status" options.
 */
export type EntryStatusOption = "finished" | "wishlist";

/** The book form fields with an error line, as the lowercased Kotlin `BookEditField` names. */
export type BookEditField = "title" | "rating" | "date_finished" | "status";

export const bookListTags = {
  addButton: "book_list_add_button",
  loading: "book_list_loading",
  emptyState: "book_list_empty_state",
  list: "book_list",
  deleteDialog: "book_list_delete_dialog",
  deleteConfirmButton: "book_list_delete_confirm_button",
  deleteCancelButton: "book_list_delete_cancel_button",
  count: "book_list_count",
  statsButton: "book_list_stats_button",
  searchButton: "book_list_search_button",
  searchField: "book_list_search_field",
  searchCloseButton: "book_list_search_close_button",
  searchEmpty: "book_list_search_empty",
  item: (id: string): string => `book_list_item_${id}`,
  removeButton: (id: string): string => `book_list_remove_button_${id}`,
  ratingBadge: (id: string): string => `book_list_rating_badge_${id}`,
  minRating: (option: MinRatingOption): string => `book_list_min_rating_${option}`,
  sort: (option: SortOption): string => `book_list_sort_${option}`,
  tab: (status: EntryStatusOption): string => `book_list_tab_${status}`,
  markFinishedButton: (id: string): string => `book_list_mark_finished_button_${id}`,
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
  statusWarning: "book_edit_status_warning",
  dateField: "book_edit_date_field",
  dateDialog: "book_edit_date_dialog",
  dateConfirmButton: "book_edit_date_confirm_button",
  status: (status: EntryStatusOption): string => `book_edit_status_${status}`,
  error: (field: BookEditField): string => `book_edit_error_${field}`,
} as const;

/** The bottom bar items, the `tag` of each Kotlin `Section` entry. */
export const sectionNavTags = {
  books: "section_nav_books",
  movies: "section_nav_movies",
  lists: "section_nav_lists",
} as const;

export type SectionName = keyof typeof sectionNavTags;

/** The date-range options, as the lowercased Kotlin `DateRangeFilter` names. */
export type DateRangeOption = "last_month" | "last_year" | "all_time";

/** Matches a movie list item tag and captures its string id. */
export const MOVIE_LIST_ITEM_PATTERN = /^movie_list_item_([A-Za-z0-9_-]+)$/;

/** The same pattern as a UiAutomator `resourceIdMatches` argument (one backslash, as `LIST_ITEM_SELECTOR_REGEX`). */
export const MOVIE_LIST_ITEM_SELECTOR_REGEX = String.raw`^movie_list_item_[A-Za-z0-9_-]+$`;

export const movieListTags = {
  list: "movie_list",
  addButton: "movie_list_add_button",
  loading: "movie_list_loading",
  emptyState: "movie_list_empty_state",
  filterEmpty: "movie_list_filter_empty",
  count: "movie_list_count",
  statsButton: "movie_list_stats_button",
  searchButton: "movie_list_search_button",
  searchField: "movie_list_search_field",
  searchCloseButton: "movie_list_search_close_button",
  searchEmpty: "movie_list_search_empty",
  deleteDialog: "movie_list_delete_dialog",
  deleteConfirmButton: "movie_list_delete_confirm_button",
  deleteCancelButton: "movie_list_delete_cancel_button",
  item: (id: string): string => `movie_list_item_${id}`,
  removeButton: (id: string): string => `movie_list_remove_button_${id}`,
  ratingBadge: (id: string): string => `movie_list_rating_badge_${id}`,
  poster: (id: string): string => `movie_list_poster_${id}`,
  filter: (option: DateRangeOption): string => `movie_list_filter_${option}`,
  minRating: (option: MinRatingOption): string => `movie_list_min_rating_${option}`,
  sort: (option: SortOption): string => `movie_list_sort_${option}`,
  tab: (status: EntryStatusOption): string => `movie_list_tab_${status}`,
  markFinishedButton: (id: string): string => `movie_list_mark_finished_button_${id}`,
} as const;

/** The form fields with an error line, as the lowercased Kotlin `MovieEditField` names. */
export type MovieEditField = "title" | "year" | "rating" | "date_watched" | "status";

export const movieEditTags = {
  titleField: "movie_edit_title_field",
  directorField: "movie_edit_director_field",
  yearField: "movie_edit_year_field",
  dateField: "movie_edit_date_field",
  dateDialog: "movie_edit_date_dialog",
  dateConfirmButton: "movie_edit_date_confirm_button",
  ratingSlider: "movie_edit_rating_slider",
  ratingReadout: "movie_edit_rating_readout",
  ratingClearButton: "movie_edit_rating_clear_button",
  reviewField: "movie_edit_review_field",
  cancelButton: "movie_edit_cancel_button",
  saveButton: "movie_edit_save_button",
  searchField: "movie_edit_search_field",
  searchButton: "movie_edit_search_button",
  searchStatus: "movie_edit_search_status",
  searchResult: (index: number): string => `movie_edit_search_result_${index}`,
  poster: "movie_edit_poster",
  posterClearButton: "movie_edit_poster_clear_button",
  notFound: "movie_edit_not_found",
  notFoundBackButton: "movie_edit_not_found_back_button",
  statusWarning: "movie_edit_status_warning",
  status: (status: EntryStatusOption): string => `movie_edit_status_${status}`,
  error: (field: MovieEditField): string => `movie_edit_error_${field}`,
} as const;

/** Tags of one Statistics screen, built from the section prefix like the Kotlin `StatsTags`. */
function statsTagsOf(prefix: string) {
  return {
    list: prefix,
    loading: `${prefix}_loading`,
    emptyState: `${prefix}_empty_state`,
    backButton: `${prefix}_back_button`,
    row: (year: number): string => `${prefix}_row_${year}`,
    bar: (year: number): string => `${prefix}_bar_${year}`,
    count: (year: number): string => `${prefix}_count_${year}`,
  } as const;
}

/** The Book and Movie statistics tags (`StatsTags.BOOKS`, `StatsTags.MOVIES`). */
export const statsTags = {
  books: statsTagsOf("book_stats"),
  movies: statsTagsOf("movie_stats"),
} as const;
