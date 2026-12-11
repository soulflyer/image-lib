(ns image-lib.keyword-helper
  "Deprecated: all these functions live in image-lib.keywords."
  (:require [image-lib.keywords :as kw]))

(defn find-keyword
  [database kw-collection keyword-name]
  (kw/find-keyword database kw-collection keyword-name))

(defn find-sub-keywords
  "given a keyword entry returns a list of all the sub keywords"
  [database keyword-collection given-keyword]
  (kw/find-sub-keywords database keyword-collection given-keyword))

(defn add-keyword
  "Add a new keyword"
  [db keyword-collection new-keyword parent]
  (kw/add-keyword db keyword-collection new-keyword parent))
