"use strict";

const { MAX_MOVIE_RESULTS, MAX_TEXT_LENGTH, TMDB_LANGUAGE } = require("./config");
const { ProxyError } = require("./errors");

const SEARCH_ENDPOINT = "https://api.themoviedb.org/3/search/movie";
const POSTER_BASE = "https://image.tmdb.org/t/p/w185";
// Bounded so the stored URL stays well inside the 300-character limit of the Firestore rules (D16).
const POSTER_PATH = /^\/[A-Za-z0-9_-]{1,100}\.(jpg|png)$/;
const FIRST_FILM_YEAR = 1888;

// Search only: host and path are constants and the query is only ever a parameter value.
// The read-access token travels in a header (see handler.js), never in this URL.
function buildSearchUrl(query) {
  const url = new URL(SEARCH_ENDPOINT);
  url.searchParams.set("query", query);
  url.searchParams.set("include_adult", "false");
  url.searchParams.set("language", TMDB_LANGUAGE);
  url.searchParams.set("page", "1");
  return url.toString();
}

const isObject = (value) => value !== null && typeof value === "object" && !Array.isArray(value);

const cleanText = (value) => (typeof value === "string" ? value.trim().slice(0, MAX_TEXT_LENGTH) : "");

function toYear(releaseDate, now) {
  if (typeof releaseDate !== "string" || !/^\d{4}/.test(releaseDate)) return undefined;
  const year = Number(releaseDate.slice(0, 4));
  return year >= FIRST_FILM_YEAR && year <= new Date(now).getUTCFullYear() ? year : undefined;
}

function toPosterUrl(path) {
  return typeof path === "string" && POSTER_PATH.test(path) ? `${POSTER_BASE}${path}` : undefined;
}

function mapItem(result, now) {
  if (!isObject(result)) return undefined;
  const title = cleanText(result.title);
  if (title === "") return undefined;
  const item = { title };
  const year = toYear(result.release_date, now);
  if (year !== undefined) item.year = year;
  const posterUrl = toPosterUrl(result.poster_path);
  if (posterUrl !== undefined) item.posterUrl = posterUrl;
  return item;
}

// Maps the provider payload to the public contract. Nothing else from the provider is exposed.
function mapMovies(payload, now = Date.now()) {
  if (!isObject(payload)) return [];
  const results = Array.isArray(payload.results) ? payload.results : [];
  return results.map((r) => mapItem(r, now)).filter((i) => i !== undefined).slice(0, MAX_MOVIE_RESULTS);
}

module.exports = { buildSearchUrl, mapMovies };
