/** Synthetic fixtures only: obviously fictional titles, directors and notes. */
export type MovieFixture = {
  readonly title: string;
  readonly director: string;
  /** Year 1888..current, or `null` when left empty. */
  readonly year: number | null;
  /** Integer 1..10, or `null` for an unrated movie. */
  readonly rating: number | null;
  readonly review: string;
};

export const paperLantern: MovieFixture = {
  title: "The Paper Lantern",
  director: "C. Fictional",
  year: 2021,
  rating: 8,
  review: "Entirely fictional test note.",
};

/** The second movie of the search flow: only its title contains "harbor". */
export const midnightHarbor: MovieFixture = {
  title: "The Midnight Harbor",
  director: "D. Sample",
  year: 2019,
  rating: 6,
  review: "Entirely fictional search note.",
};

export const paperLanternRevised: MovieFixture = {
  title: "The Paper Lantern Revised",
  director: "C. Fictional",
  year: 2022,
  rating: null,
  review: "Entirely fictional revised note.",
};
