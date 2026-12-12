(ns image-lib.write
  "The only image fields that may be written after import.

  Everything else in an image's metadata is imported from the original file and
  must not be changed through this library."
  (:require [image-lib.db :as d]))

(defn write-rating
  "Write the rating of a photo. The value may be a number or a string."
  [db _ photoid value]
  (d/execute! db
              "update images set rating = ? where id = ?"
              [(d/parse-rating value) photoid]))

(defn write-title
  "Write the title (`Object-Name`) of a photo."
  [db _ photoid value]
  (d/execute! db
              "update images set object_name = ? where id = ?"
              [value photoid]))

(defn write-caption
  "Write the caption (`Caption-Abstract`) of a photo."
  [db _ photoid value]
  (d/execute! db
              "update images set caption = ? where id = ?"
              [value photoid]))
