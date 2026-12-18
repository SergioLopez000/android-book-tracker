#!/usr/bin/env bash
# Proves the release APK carries no provider credential (#29): no Google API key other than the
# Firebase client key (the current_key of the google-services.json the build used, a public client
# identifier protected by App Check and the security rules), no Google Books key name or endpoint,
# and no TMDB token name, API host or JWT-shaped read-access token. The TMDB image host
# (image.tmdb.org) is the allowed poster host and is not flagged.
# Every entry of the APK is searched as bytes (grep -a) and through its UTF-16LE strings (binary
# XML such as the compiled manifest and resources.arsc may store strings that way), and
# classes.dex must exist so the scan cannot pass on an empty or unexpected archive. A positive
# control plants markers in a copy of the unpacked APK and the check aborts if the scan does not
# flag them.
#
# Usage: scripts/test-release-no-provider-key.sh [--self-test]
#   --self-test  only the fixture self-test (small zips built in a temp directory); no Gradle.
#   (default)    the self-test, then :app:assembleRelease, the APK scan and the positive control.
# Key-shaped values are assembled at runtime, so no key-shaped literal is committed. Fixed
# commands only. Needs zip and unzip; the default mode also needs the Android SDK and Gradle.
# No secrets and no network beyond the Gradle cache.
set -euo pipefail

root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

# Split so this file holds no key-shaped literal.
key_prefix="AI""za"
jwt_prefix="ey""J"
# Scan pattern: a JWT-shaped token (TMDB read-access tokens are JWTs): not preceded by a token
# character (so identifiers such as Passke...sonSignIn... do not match), the prefix, at least 20
# token characters, a dot and more token characters. A real HS256 header has only 17 characters
# after the prefix, so a real token matches at its payload (preceded by the header dot).
jwt_re="(^|[^0-9A-Za-z_-])${jwt_prefix}[0-9A-Za-z_-]{20,}\.[0-9A-Za-z_-]+"
# Scan pattern: the Google API key shape (prefix and 35 key characters).
key_re="${key_prefix}[0-9A-Za-z_-]{35}"
# Names and hosts that must not appear in the release build (matched case-insensitively). The
# TMDB image host (image.tmdb.org) is the allowed poster host and is deliberately not listed.
markers="GOOGLE_BOOKS_API_KEY googleapis.com/books TMDB_READ_ACCESS_TOKEN api.themoviedb.org"
forbidden_markers="$markers"

tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT

# Prints the current_key values of a google-services.json (one per line).
client_keys() {
  grep -oE '"current_key"[[:space:]]*:[[:space:]]*"[^"]*"' "$1" 2>/dev/null \
    | sed -E 's/.*"([^"]*)"$/\1/' || true
}

# Unpacks every entry of a zip into DIR/e/N (N = the entry's position) and lists the entry names
# in DIR/names. Index file names keep entries whose names differ only in case (the release APK
# has some) from overwriting each other on a case-insensitive file system.
unpack() { # unpack ZIP DIR
  local zip="$1" dir="$2" n=0 entry
  mkdir -p "$dir/e"
  unzip -Z1 "$zip" >"$dir/names" 2>/dev/null || return 1
  while IFS= read -r entry; do
    n=$((n + 1))
    case "$entry" in
      */) : >"$dir/e/$n" ;;
      # Escape the unzip wildcards so the entry name is matched literally.
      *) unzip -p "$zip" "$(printf '%s' "$entry" | sed 's/[][*?\\]/\\&/g')" >"$dir/e/$n" || return 1 ;;
    esac
  done <"$dir/names"
}

# Adds an entry to an unpacked directory and prints the file to write its content to.
add_entry() { # add_entry DIR NAME
  printf '%s\n' "$2" >>"$1/names"
  printf '%s' "$1/e/$(wc -l <"$1/names" | tr -d ' ')"
}

# Prints the APK entry name of an unpacked file.
entry_of() { sed -n "${2##*/}p" "$1/names"; }

has_perl() { command -v perl >/dev/null 2>&1; }

# The perl script below must not contain an empty brace pair: GNU find rejects a second one
# in -exec ... + (macOS find accepts it).
# Writes DIR/u/N with the UTF-16LE strings of DIR/e/N (runs of at least four printable ASCII
# characters each followed by a NUL byte, as binary XML and resources.arsc may store them),
# decoded to ASCII one per line. Entries without such strings get no file.
decode_utf16() { # decode_utf16 DIR
  rm -rf "$1/u"
  mkdir -p "$1/u"
  find "$1/e" -type f -exec perl -e '
    my $out = shift;
    for my $f (@ARGV) {
      open(my $in, "<:raw", $f) or die "cannot read $f\n"; local $/; my $b = <$in>; close $in;
      my @s = map { (my $t = $_) =~ s/\x00//g; $t } ($b =~ /((?:[\x20-\x7e]\x00){4,})/g);
      next unless @s;
      (my $n = $f) =~ s|.*/||;
      open(my $o, ">:raw", "$out/$n") or die "cannot write $out/$n\n"; print $o join("\n", @s), "\n"; close $o;
    }' "$1/u" {} +
}

# Prints one line per violation found in an unpacked APK directory; nothing when it is clean.
# Each rule runs on the raw entry bytes and on their decoded UTF-16LE strings; a violation found
# in both is printed once. Matched values are never printed, only the rule and the entry.
scan_tree() { # scan_tree DIR GOOGLE_SERVICES_JSON
  has_perl || { echo "perl missing (needed to decode the UTF-16LE strings)"; return 0; }
  decode_utf16 "$1" || { echo "cannot decode the UTF-16LE strings"; return 0; }
  scan_views "$@" | awk '!seen[$0]++'
}

scan_views() { # scan_views DIR GOOGLE_SERVICES_JSON
  local dir="$1" allowed line match marker
  grep -Fxq classes.dex "$dir/names" || echo "classes.dex missing (the scan would be vacuous)"
  allowed="$(client_keys "$2")"
  while IFS= read -r line; do
    [ -n "$line" ] || continue
    match="${line##*:}"
    grep -Fxq -- "$match" <<<"$allowed" || echo "Google API key in $(entry_of "$dir" "${line%:*}")"
  done < <(grep -raoE -- "$key_re" "$dir/e" "$dir/u" || true)
  while IFS= read -r line; do
    [ -n "$line" ] && echo "JWT-shaped token in $(entry_of "$dir" "$line")"
  done < <(grep -raEl -- "$jwt_re" "$dir/e" "$dir/u" || true)
  for marker in $forbidden_markers; do
    while IFS= read -r line; do
      [ -n "$line" ] && echo "$marker in $(entry_of "$dir" "$line")"
    done < <(grep -raFil -- "$marker" "$dir/e" "$dir/u" || true)
  done
}

# Unpacks a zip into a fresh directory and scans it.
scan_zip() { # scan_zip ZIP GOOGLE_SERVICES_JSON
  local dir
  dir="$(mktemp -d "$tmp/unpacked.XXXXXX")"
  unpack "$1" "$dir" || { echo "cannot unpack $(basename "$1")"; return 0; }
  scan_tree "$dir" "$2"
}

# Prints a synthetic Google API key: the prefix and 35 copies of one key character.
synthetic_key() { printf '%s%s' "$key_prefix" "$(printf '%035d' 0 | tr 0 "$1")"; }

# Prints a token shaped like a real TMDB read-access token: the HS256 header (only 17 characters
# after the prefix), a payload that also starts with the prefix, and a 43-character signature.
realistic_jwt() {
  printf '%shbGciOiJIUzI1NiJ9.%s%s.%s' "$jwt_prefix" "$jwt_prefix" "$(printf '%040d' 0 | tr 0 d)" \
    "$(printf '%043d' 0 | tr 0 e)"
}

# Prints the token the positive control plants: shaped like a real TMDB read-access token.
synthetic_jwt() { realistic_jwt; }

# Prints a google-services.json whose only client key is $1.
google_services() {
  printf '{\n  "client": [\n    {\n      "api_key": [\n        {\n          "current_key": "%s"\n        }\n      ]\n    }\n  ]\n}\n' "$1"
}

# Plants known markers in a copy of an unpacked APK and prints one line per marker the scan
# did not flag; nothing when the scan flags them all.
positive_control() { # positive_control DIR GOOGLE_SERVICES_JSON
  local copy out marker file
  copy="$(mktemp -d "$tmp/control.XXXXXX")"
  cp -R "$1/." "$copy/"
  printf 'control\0%s\0' "$(synthetic_key Q)" >"$(add_entry "$copy" planted-key.bin)"
  printf 'control\0Bearer %s\0' "$(synthetic_jwt)" >"$(add_entry "$copy" planted-tmdb.bin)"
  file="$(add_entry "$copy" planted-markers.bin)"
  for marker in $markers; do printf '%s\0' "$marker" >>"$file"; done
  printf '\0\0%b\0\0' "$(u16 api.themoviedb.org)" >"$(add_entry "$copy" planted-utf16.bin)"
  out="$(scan_tree "$copy" "$2")"
  grep -Fxq "Google API key in planted-key.bin" <<<"$out" \
    || echo "positive control: planted Google API key not flagged"
  grep -Fxq "JWT-shaped token in planted-tmdb.bin" <<<"$out" \
    || echo "positive control: planted TMDB token not flagged"
  for marker in $markers; do
    grep -Fxq "$marker in planted-markers.bin" <<<"$out" \
      || echo "positive control: planted marker $marker not flagged"
  done
  grep -Fxq "api.themoviedb.org in planted-utf16.bin" <<<"$out" \
    || echo "positive control: planted UTF-16LE marker not flagged"
}

# --- Self-test: each rule has a passing and a failing fixture ---
failures=0
fail() {
  echo "FAIL: $1"
  failures=$((failures + 1))
}

# Builds $tmp/NAME.zip from ENTRY CONTENT pairs, in that entry order (CONTENT may use printf %b
# escapes, e.g. \0), and prints its path.
make_zip() { # make_zip NAME ENTRY CONTENT [ENTRY CONTENT]...
  local name="$1" src
  local -a entries=()
  shift
  src="$tmp/src-$name"
  mkdir -p "$src"
  while [ "$#" -gt 0 ]; do
    mkdir -p "$(dirname "$src/$1")"
    printf '%b' "$2" >"$src/$1"
    entries+=("$1")
    shift 2
  done
  (cd "$src" && zip -q -X "$tmp/$name.zip" "${entries[@]}")
  printf '%s' "$tmp/$name.zip"
}

# Prints S as UTF-16LE in printf %b escapes (ASCII only): every character followed by \x00
# (not \0, which %b reads as an octal escape that swallows the next digits).
u16() { printf '%s' "$1" | sed 's/./&\\x00/g'; }

# Renames a zip entry in place to a name of the same length (entry names are not covered by the
# CRC). Builds entries whose names differ only in case, which a case-insensitive file system
# cannot hold side by side.
rename_entry() { # rename_entry ZIP FROM TO
  FROM="$2" TO="$3" perl -0777 -pi -e 's/\Q$ENV{FROM}\E/$ENV{TO}/g' "$1"
}

expect() { # expect NAME EXPECTED ZIP GOOGLE_SERVICES_JSON  (EXPECTED: pass or a violation line)
  local out
  out="$(scan_zip "$3" "$4")"
  if [ "$2" = pass ]; then
    [ -z "$out" ] || fail "$1 (unexpected: ${out//$'\n'/; })"
  else
    grep -Fxq -- "$2" <<<"$out" || fail "$1 (expected: $2; got: ${out//$'\n'/; })"
  fi
}

self_test() {
  local dex="dex\n035\0com/librosleidos/MainActivity\0"
  local placeholder="placeholder-not-a-real-api-key"
  local client other gs_client gs_placeholder clean collide out
  client="$(synthetic_key C)"
  other="$(synthetic_key K)"
  gs_client="$tmp/google-services-client.json"
  gs_placeholder="$tmp/google-services-placeholder.json"
  google_services "$client" >"$gs_client"
  google_services "$placeholder" >"$gs_placeholder"

  clean="$(make_zip clean classes.dex "$dex" resources.arsc "app_name\0Rincon de lectura\0")"
  expect "clean APK passes" pass "$clean" "$gs_placeholder"
  expect "key in the APK fails" "Google API key in classes.dex" \
    "$(make_zip key classes.dex "$dex$other\0")" "$gs_placeholder"
  expect "key in a nested entry fails" "Google API key in res/raw/config.bin" \
    "$(make_zip nested classes.dex "$dex" res/raw/config.bin "x$other")" "$gs_placeholder"
  expect "Firebase client key is not flagged" pass \
    "$(make_zip client classes.dex "$dex" resources.arsc "google_api_key\0$client\0")" "$gs_client"
  expect "a second key next to the client key fails" "Google API key in resources.arsc" \
    "$(make_zip second classes.dex "$dex" resources.arsc "$client\0$other\0")" "$gs_client"
  expect "the client key is excluded only for its own config" "Google API key in resources.arsc" \
    "$(make_zip foreign classes.dex "$dex" resources.arsc "$client\0")" "$gs_placeholder"
  expect "committed placeholder is not flagged" pass \
    "$(make_zip placeholder classes.dex "$dex" resources.arsc "google_api_key\0$placeholder\0")" "$gs_placeholder"
  expect "Google Books key name fails" "GOOGLE_BOOKS_API_KEY in classes.dex" \
    "$(make_zip books-name classes.dex "${dex}GOOGLE_BOOKS_API_KEY\0")" "$gs_placeholder"
  expect "Google Books endpoint fails" "googleapis.com/books in classes.dex" \
    "$(make_zip books-host classes.dex "${dex}https://www.googleapis.com/books/v1/volumes\0")" "$gs_placeholder"
  expect "TMDB token name fails" "TMDB_READ_ACCESS_TOKEN in classes.dex" \
    "$(make_zip tmdb-name classes.dex "${dex}TMDB_READ_ACCESS_TOKEN\0")" "$gs_placeholder"
  expect "TMDB API host fails" "api.themoviedb.org in classes.dex" \
    "$(make_zip tmdb-host classes.dex "${dex}https://api.themoviedb.org/3/search/movie\0")" "$gs_placeholder"
  expect "JWT-shaped token fails" "JWT-shaped token in assets/tmdb.bin" \
    "$(make_zip tmdb-jwt classes.dex "$dex" assets/tmdb.bin "Bearer $(synthetic_jwt)\0")" "$gs_placeholder"
  expect "a dotted identifier ending in the JWT prefix is not flagged" pass \
    "$(make_zip jwt-ident classes.dex "${dex}Passke${jwt_prefix}sonSignInRequestOptions.Builder.build\0")" "$gs_placeholder"
  expect "a two-part JWT shape fails" "JWT-shaped token in classes.dex" \
    "$(make_zip jwt-two classes.dex "${dex}${jwt_prefix}$(printf '%020d' 0 | tr 0 a).$(printf '%020d' 0 | tr 0 b)\0")" "$gs_placeholder"
  expect "a realistic HS256 token (17-character header tail) fails" "JWT-shaped token in assets/tmdb-real.bin" \
    "$(make_zip tmdb-real classes.dex "$dex" assets/tmdb-real.bin "Bearer $(realistic_jwt)\0")" "$gs_placeholder"
  expect "too short a JWT shape is not flagged" pass \
    "$(make_zip tmdb-short classes.dex "$dex" assets/tmdb.bin "${jwt_prefix}short.token\0")" "$gs_placeholder"
  expect "TMDB image host is not flagged" pass \
    "$(make_zip tmdb-image classes.dex "${dex}https://image.tmdb.org/t/p/w185\0")" "$gs_placeholder"
  # The key entry comes first; a later entry whose name differs only in case must not hide it.
  collide="$(make_zip collide classes.dex "$dex" res/x1.bin "$other" res/x2.bin "clean")"
  rename_entry "$collide" res/x2.bin res/X1.bin
  expect "an entry shadowed by a case-colliding name is still scanned" "Google API key in res/x1.bin" \
    "$collide" "$gs_placeholder"
  # GNU find rejects a second empty brace pair in -exec ... + (macOS find does not).
  [ "$(declare -f decode_utf16 | grep -o '{}' | wc -l | tr -d ' ')" = 1 ] \
    || fail "decode_utf16 passes find exactly one {} placeholder"
  # The fixture encoder must keep digits: every character, then exactly one NUL byte.
  [ "$(printf '%b' "$(u16 w185/3)" | od -An -tx1 | tr -d ' \n')" = "7700310038003500""2f003300" ] \
    || fail "u16 encodes digits as UTF-16LE"
  # Binary XML (the compiled manifest, its meta-data values) and resources.arsc may store strings
  # as UTF-16LE: every character followed by a NUL byte.
  expect "a UTF-16LE marker in binary XML fails" "GOOGLE_BOOKS_API_KEY in AndroidManifest.xml" \
    "$(make_zip u16-marker classes.dex "$dex" AndroidManifest.xml "\0\0$(u16 GOOGLE_BOOKS_API_KEY)\0\0")" "$gs_placeholder"
  expect "a UTF-16LE TMDB host fails" "api.themoviedb.org in AndroidManifest.xml" \
    "$(make_zip u16-host classes.dex "$dex" AndroidManifest.xml "\0$(u16 https://api.themoviedb.org/3)\0\0")" "$gs_placeholder"
  expect "a UTF-16LE key fails" "Google API key in resources.arsc" \
    "$(make_zip u16-key classes.dex "$dex" resources.arsc "\0$(u16 "$other")\0\0")" "$gs_placeholder"
  expect "a UTF-16LE JWT-shaped token fails" "JWT-shaped token in AndroidManifest.xml" \
    "$(make_zip u16-jwt classes.dex "$dex" AndroidManifest.xml "\0$(u16 "Bearer $(realistic_jwt)")\0\0")" "$gs_placeholder"
  expect "the Firebase client key in UTF-16LE is not flagged" pass \
    "$(make_zip u16-client classes.dex "$dex" resources.arsc "\0$(u16 "$client")\0\0")" "$gs_client"
  expect "the TMDB image host in UTF-16LE is not flagged" pass \
    "$(make_zip u16-image classes.dex "$dex" AndroidManifest.xml "\0$(u16 https://image.tmdb.org/t/p/w185)\0\0")" "$gs_placeholder"
  expect "a UTF-16LE marker at an odd offset fails" "api.themoviedb.org in AndroidManifest.xml" \
    "$(make_zip u16-odd classes.dex "$dex" AndroidManifest.xml "\x01\x02\x03$(u16 https://api.themoviedb.org/3)\0\0")" "$gs_placeholder"
  # A string pool prefixes each string with its length, which may decode as a printable byte.
  expect "a UTF-16LE client key after a printable length byte is not flagged" pass \
    "$(make_zip u16-len classes.dex "$dex" resources.arsc "\x27\x00$(u16 "$client")\0\0")" "$gs_client"
  expect "a UTF-16LE other key after a printable length byte fails" "Google API key in resources.arsc" \
    "$(make_zip u16-len-k classes.dex "$dex" resources.arsc "\x27\x00$(u16 "$other")\0\0")" "$gs_client"
  expect "a UTF-16LE realistic token after a printable length byte fails" "JWT-shaped token in AndroidManifest.xml" \
    "$(make_zip u16-len-j classes.dex "$dex" AndroidManifest.xml "\x6c\x00$(u16 "$(realistic_jwt)")\0\0")" "$gs_placeholder"
  expect "missing classes.dex fails" "classes.dex missing (the scan would be vacuous)" \
    "$(make_zip no-dex resources.arsc "app_name\0")" "$gs_placeholder"

  # Positive control: flags the planted markers on a clean tree, and aborts the check when the
  # scan cannot match (simulated with patterns that match nothing).
  unpack "$clean" "$tmp/control-src"
  out="$(positive_control "$tmp/control-src" "$gs_placeholder")"
  [ -z "$out" ] || fail "positive control flags the planted markers (got: ${out//$'\n'/; })"
  out="$(key_re="zzqq-never-present-zzqq"; positive_control "$tmp/control-src" "$gs_placeholder")"
  grep -Fxq "positive control: planted Google API key not flagged" <<<"$out" \
    || fail "positive control aborts when the key scan cannot match"
  out="$(jwt_re="zzqq-never-present-zzqq"; positive_control "$tmp/control-src" "$gs_placeholder")"
  grep -Fxq "positive control: planted TMDB token not flagged" <<<"$out" \
    || fail "positive control aborts when the TMDB token scan cannot match"
  out="$(forbidden_markers="zzqq-never-present-zzqq"; positive_control "$tmp/control-src" "$gs_placeholder")"
  grep -Fxq "positive control: planted marker api.themoviedb.org not flagged" <<<"$out" \
    || fail "positive control aborts when the marker scan cannot match"
  # shellcheck disable=SC2329 # invoked by positive_control through scan_tree
  out="$(decode_utf16() { rm -rf "$1/u"; mkdir -p "$1/u"; }; positive_control "$tmp/control-src" "$gs_placeholder")"
  grep -Fxq "positive control: planted UTF-16LE marker not flagged" <<<"$out" \
    || fail "positive control aborts when the UTF-16LE decoding finds nothing"
  # shellcheck disable=SC2329 # invoked through scan_tree
  out="$(decode_utf16() { return 1; }; scan_zip "$clean" "$gs_placeholder")"
  grep -Fxq "cannot decode the UTF-16LE strings" <<<"$out" \
    || fail "a UTF-16LE decoding failure fails the scan"
  # shellcheck disable=SC2329 # invoked through scan_tree
  out="$(has_perl() { return 1; }; scan_zip "$clean" "$gs_placeholder")"
  grep -Fxq "perl missing (needed to decode the UTF-16LE strings)" <<<"$out" \
    || fail "a missing perl fails the scan with a clear message"
}

self_test
if [ "$failures" -gt 0 ]; then
  echo "$failures provider-key self-test check(s) failed"
  exit 1
fi
echo "provider-key self-test passed"
[ "${1:-}" = "--self-test" ] && exit 0

# --- Release APK ---
# The Google services plugin prefers a variant-specific config over the module one.
gs="$root/app/src/release/google-services.json"
[ -f "$gs" ] || gs="$root/app/google-services.json"
[ -f "$gs" ] || { echo "FAIL: no google-services.json for the release build"; exit 1; }

(cd "$root" && ./gradlew --quiet :app:assembleRelease)

apk_dir="$root/app/build/outputs/apk/release"
apks="$(find "$apk_dir" -maxdepth 1 -type f -name '*.apk' 2>/dev/null || true)"
if [ -z "$apks" ] || [ "$(wc -l <<<"$apks" | tr -d ' ')" != 1 ]; then
  echo "FAIL: expected exactly one release APK in $apk_dir, found: ${apks:-none}"
  exit 1
fi

unpacked="$tmp/release"
unpack "$apks" "$unpacked" || { echo "FAIL: cannot unpack $(basename "$apks")"; exit 1; }

violations="$(scan_tree "$unpacked" "$gs")"
if [ -n "$violations" ]; then
  while IFS= read -r line; do fail "$line"; done <<<"$violations"
fi

# Positive control on a copy of this APK: abort if the scan cannot match a planted marker.
control="$(positive_control "$unpacked" "$gs")"
if [ -n "$control" ]; then
  while IFS= read -r line; do echo "FAIL: $line"; done <<<"$control"
  echo "positive control failed: the scan proves nothing; aborting"
  exit 1
fi

if [ "$failures" -gt 0 ]; then
  echo "$failures release provider-key check(s) failed ($(basename "$apks"))"
  exit 1
fi
echo "release provider-key checks passed ($(basename "$apks"))"
