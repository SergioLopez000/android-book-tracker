/** Synthetic fixtures only: obviously fictional titles, authors and notes. */
export type BookFixture = {
  readonly title: string;
  readonly author: string;
  /** Integer 1..10, or `null` for an unrated book. */
  readonly rating: number | null;
  readonly review: string;
};

export const clockworkTeapot: BookFixture = {
  title: "The Clockwork Teapot",
  author: "A. N. Example",
  rating: 7,
  review: "Entirely fictional test note.",
};

/** The second book of the search flow: only its title contains "lighthouse". */
export const velvetLighthouse: BookFixture = {
  title: "The Velvet Lighthouse",
  author: "B. Sample",
  rating: 9,
  review: "Entirely fictional search note.",
};

export const clockworkTeapotRevised: BookFixture = {
  title: "The Clockwork Teapot Revised",
  author: "A. N. Example",
  rating: null,
  review: "Entirely fictional revised note.",
};
