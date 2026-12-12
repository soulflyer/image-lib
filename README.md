# image-lib

A Clojure library designed to retrieve data about images and keywords from a SQLite database.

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

## Namespaces

Image-lib is now in several different namespaces.

### image-lib.config

Legacy database and table names. They are kept so existing callers can keep
passing them to image-lib functions; the SQLite implementation ignores them.

### image-lib.helper

This contains various useful functions for manipulating records returned from the database. No database access is done here.

  * **best** returns the last item of images when sorted by :Rating

  * **clean-number-string** returns a number when given a string. 

  * **image-path** return a string containing the year/month/project/version path of an image

  * **image-paths** given a collection of pics, return just the paths

  * **project-name** cuts the last part of the pathname off to leave yyyy/mm/project-name

  * **project-year** returns the year from a project name in the form yyyy/mm/project

  * **string-number-equals** a version of = that can compare numbers, strings or one of each

  * **version-name** Cuts the extension off the end of a string

### image-lib.file

This contains various functions for accessing files in the local file system.

  * **file-exists?** Not documented.
  
  * **missing-files** Searches the directory given by root-path and returns a list of any images not found there but present in the image db. 
  
  * **related-file-exists?** Not documented.
  
  * **loosely-related-file-exists?** given a pathname to a file, checks if any variant of the file exists...
  
  * **overwrite** Write the collection to a file, clearing it first
  
  * **write** Append the collection 'things' to file 'file-name' one per line

### image-lib.images

  * **all-images** Returns every image with its keywords and metadata

  * **all-image-paths** Returns the path of every image in the database
  
  * **find-image** returns an image given its id
  
  * **find-images** Searches the images table for entries where the given field matches the given value
  
  * **find-images-containing** Searches the images table for entries where the given field contains the given value
  
  * **open-images** open the given images in an external viewer

### image-lib.keywords

Contains functions for manipulating the table of keywords.

  * **add-keyword** Add a new keyword
  
  * **all-keywords** returns all the keyword ids
  
  * **all-sub-keywords** Not documented.
  
  * **delete-keyword** Remove a keyword
  
  * **disconnect-keyword** Removes keyword from parent keyword but doesn't delete it
  
  * **find-keyword** Not documented.
  
  * **find-parents** given a keyword, returns a list of the parents
  
  * **find-sub-keywords** given a keyword entry returns a list of all the sub keywords
  
  * **keyword-index** returns a name to keyword map index of the whole tree
  
  * **move-keyword** Move a keyword from one parent to another
  
  * **safe-delete-keyword** Delete a keyword, but only if it has no sub keywords

### image-lib.preferences

Contains functions for accessing the preferences table

  * **preference** return the value of the preference from the db
  
  * **preference!** set the value of preference in the db
  
  * **preferences** return all the preferences

### image-lib.projects

Contains functions for accessing the projects table.

  * **all-projects** returns a list of all the projects in yyyy/mm/project-name form

  * **project-images** Returns all the images from a given project

  * **project-paths** returns paths of all images in a given project

### image-lib.search

Contains functions for building queries to search the database for images.

  * **and** Not documented.

  * **contains** returns true if haystack contains needle. 

  * **eq** Not documented.

  * **ge** Not documented.

  * **gt** Not documented.

  * **in** returns a sequence containing all entries of image-seq where meta-key contains meta-value

  * **le** Not documented.

  * **lt** Not documented.
   
  * **or** Not documented.

### image-lib.db

Small `next.jdbc` helpers shared by the other namespaces.

  * **execute!** Run an insert/update/delete
  * **parse-rating** Parse a rating from a number or a string
  * **query** Run a query and return a vector of maps
  * **query-one** Run a query and return the first row

### image-lib.migrate

Creates and upgrades the SQLite schema with Migratus.

    lein run -m image-lib.migrate [path]

### image-lib.write

Writes the only fields that may change after import: rating, title and caption.
Imported metadata is read-only.

  * **write-rating** Write the rating
  * **write-title** Write the title (`object_name`)
  * **write-caption** Write the caption

### image-lib.core

Contains the more complex functions used for manipulating the database. This section is likely to be changed.

##### missing-keywords

    (missing-keywords)
    
Returns the keywords used by images that are not in the keywords table.

##### add-missing-keywords

    (add-missing-keywords)

Adds the keywords found by missing-keywords to the db under the keyword "orphaned keywords"

##### orphaned-keywords

    (orphaned-keywords)
    
Returns the keywords that are not a child of any other keyword.

##### add-orphaned-keywords

    (add-orphaned-keywords)

Adds the keywords found by orphaned-keywords to the db under the keyword "orphaned keywords"

## Use as a library

To add to a clojure project, add this to the ns defn

    :require [image-lib.core :refer :all]

and this to the project.clj file:

    [image-lib "0.4.0"]
    
## Soulflyer projects using image-lib

### find-images
http://github.com/soulflyer/find-images
Finds images based on simple exif/iptc data matches

### image-search
http://github.com/soulflyer/image-search
Finds images using a clojure repl. Complex search patterns are possible using and and or filters in any order. Also possible to open the results in a choosen image viewer.

### find-projects
http://github.com/soulflyer/find-projects
Finds a complete list of projects

### check-images
http://github.com/soulflyer/check-images
given a pathname, checks that every image in the db is present under that path.

### keywords
http://github.com/soulflyer/find-pics
(Deprecated, use hinh-anh instead) This is a standalone keyword browser. It allows for creating and rearranging keywords, browsing the keyword heirarchy, and viewing pictures with selected keywords. It can also output a list of images for further processing.

### hinh-anh
http://github.com/soulflyer/hinh-anh
GUI app for browsing photos and editing their metadata.

## Versions

0.1.0-SNAPSHOT Initial version.

0.1.1-SNAPSHOT Functions now take a database rather than a string so every call doesn't have to re-establish a connection

0.1.2-SNAPSHOT

0.1.3-SNAPSHOT added fns to deal with orphaned keywords

0.2.1-SNAPSHOT

0.2.2-SNAPSHOT Breaking changes. Namespace split into smaller pieces.

0.2.5

0.2.6 Fixed missing-files

0.3.0 Ported from MongoDB to SQLite behind the same public API.

0.3.1 Added all-images and keyword-index.

0.4.0 Removed write-to-photo. Only rating, title and caption can be written;
imported metadata is read-only.

## License

Copyright Iain Wood © 2015-2023

Distributed under the Eclipse Public License version 1.0 
