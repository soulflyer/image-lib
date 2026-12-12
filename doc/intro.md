# Introduction

image-lib is a Clojure library designed to retrieve data about images and
keywords from a SQLite database.

## Usage

This is a library for inclusion in other projects. Check out
http://github.com/soulflyer/image-search for an introduction; that project
contains both a standalone command-line utility and a REPL-based search.

## Getting started

Functions that access the database take a `next.jdbc` connectable as their first
argument: either a `DataSource` or an open `Connection`. The caller creates the
connectable. `photo-api` opens a `DataSource` for the file in `:database-path`;
`image-search` opens the same file read-only.

The database defaults to `~/Pictures/photos.db`. Create or upgrade it with:

    lein run -m image-lib.migrate

The second argument of most functions is kept for compatibility with older
callers and is ignored.

The schema lives in `resources/migrations`:

- `images`
- `image_keywords`
- `keywords`
- `keyword_parents`
- `image_metadata`
- `preferences`

The preferences table holds the image directory and viewer paths.
