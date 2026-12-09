"use strict";

const { MAX_RESULTS, MAX_TEXT_LENGTH } = require("./config");
const { ProxyError } = require("./errors");

const VOLUMES_ENDPOINT = "https://www.googleapis.com/books/v1/volumes";

// The URL is always built here from fixed parts; the query is only ever a parameter value.
function buildVolumesUrl(query, apiKey) {
  const url = new URL(VOLUMES_ENDPOINT);
  url.searchParams.set("q", query);
  url.searchParams.set("maxResults", String(MAX_RESULTS));
  url.searchParams.set("key", apiKey);
  return url.toString();
}

const isObject = (value) => value !== null && typeof value === "object" && !Array.isArray(value);

const cleanText = (value) => (typeof value === "string" ? value.trim().slice(0, MAX_TEXT_LENGTH) : "");

function toHttpsCover(value) {
  if (typeof value !== "string") return undefined;
  let url;
  try {
    url = new URL(value);
  } catch {
    return undefined;
  }
  if (url.protocol === "http:") url.protocol = "https:";
  return url.protocol === "https:" ? url.toString() : undefined;
}

function mapItem(volume) {
  const info = isObject(volume) ? volume.volumeInfo : undefined;
  if (!isObject(info)) return undefined;
  const title = cleanText(info.title);
  if (title === "") return undefined;
  const item = { title };
  const author = Array.isArray(info.authors) ? cleanText(info.authors.filter((a) => typeof a === "string").join(", ")) : "";
  if (author !== "") item.author = author;
  const coverUrl = toHttpsCover(isObject(info.imageLinks) ? info.imageLinks.thumbnail : undefined);
  if (coverUrl !== undefined) item.coverUrl = coverUrl;
  return item;
}

// Maps the provider payload to the public contract. Nothing else from the provider is exposed.
function mapVolumes(payload) {
  if (!isObject(payload)) throw new ProxyError("unavailable");
  const volumes = Array.isArray(payload.items) ? payload.items : [];
  return volumes.map(mapItem).filter((item) => item !== undefined).slice(0, MAX_RESULTS);
}

module.exports = { buildVolumesUrl, mapVolumes };
