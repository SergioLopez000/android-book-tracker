/**
 * Mirror of the offline movie lookup of the e2e build (`InMemoryMovieMetadataSource.kt`): a query that
 * contains `lookupQuery` returns `lookupResults` in this order, a query that contains `failingQuery`
 * fails (the screen shows "Search unavailable. ..."), any other query finds nothing. Synthetic values
 * only; the poster URLs are on the allowlisted TMDB image host and are never fetched by the fake.
 */
export type MovieLookupResult = {
  readonly title: string;
  readonly year: number;
  readonly posterUrl: string;
};

export const lookupQuery = "alien";

export const failingQuery = "unavailable";

export const lookupResults: readonly [MovieLookupResult, MovieLookupResult] = [
  {
    title: "The Alien Lantern",
    year: 2020,
    posterUrl: "https://image.tmdb.org/t/p/w185/e2e-alien-lantern.jpg",
  },
  {
    title: "Alien Sample Signal",
    year: 2018,
    posterUrl: "https://image.tmdb.org/t/p/w185/e2e-alien-sample-signal.jpg",
  },
];

/** The year typed over the prefilled one, to prove the prefilled field stays editable. */
export const editedYear = 2021;
