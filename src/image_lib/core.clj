(ns image-lib.core
  (:gen-class)
  (:require [clojure.set        :refer [difference]]
            [image-lib.db       :as d]
            [image-lib.helper   :refer [best]]
            [image-lib.images   :refer [find-image
                                        find-images
                                        find-all-images]]
            [image-lib.keywords :as kw]
            [next.jdbc          :as jdbc]))

(defn add-keyword-to-photo
  "Adds <keyword> to the keywords field of <photo> in the images table."
  ([db _ keyword photoid]
   (d/execute! db "insert or ignore into image_keywords (image_id, keyword) values (?, ?)"
               [photoid keyword]))
  ([db image-collection keyword year month project photo]
   (add-keyword-to-photo db image-collection keyword (str year month project photo))))

(defn remove-keyword-from-photo
  "Deletes <keyword> from the keyword field of <photo> in the image table."
  ([db _ keyword photoid]
   (d/execute! db "delete from image_keywords where image_id = ? and keyword = ?"
               [photoid keyword]))
  ([db image-collection keyword year month project photo]
   (remove-keyword-from-photo db image-collection keyword (str year month project photo))))

(defn remove-keyword-from-photos
  "removes a given keyword from the keywords field of all images"
  [db _ keyword]
  (d/execute! db "delete from image_keywords where keyword = ?" [keyword]))

(defn replace-keyword-in-photos
  "replace keyword in the :Keywords field of all images"
  [db _ old-keyword new-keyword]
  (jdbc/with-transaction [tx db]
    (d/execute! tx
                "insert or ignore into image_keywords (image_id, keyword)
                 select image_id, ? from image_keywords where keyword = ?"
                [new-keyword old-keyword])
    (d/execute! tx "delete from image_keywords where keyword = ?" [old-keyword])))

(defn rename-keyword
  "Changes the keyword including any references in parents. If given the image-collection it will also change the keyword in the :Keyword field of every matching entry in the image-collection. Doesn't change the original images."
  ([db keyword-collection old-keyword new-keyword]
   (jdbc/with-transaction [tx db]
     (let [parents  (kw/find-parents tx keyword-collection old-keyword)
           parent   (:_id (first parents))
           children (mapv :child
                          (d/query tx "select child from keyword_parents where parent = ?"
                                   [old-keyword]))]
       (d/execute! tx "insert or ignore into keywords (name) values (?)" [new-keyword])
       (when parent
         (d/execute! tx "insert or ignore into keyword_parents (parent, child) values (?, ?)"
                     [parent new-keyword]))
       (doseq [child children]
         (d/execute! tx "delete from keyword_parents where parent = ? and child = ?"
                     [old-keyword child])
         (d/execute! tx "insert or ignore into keyword_parents (parent, child) values (?, ?)"
                     [new-keyword child]))
       (d/execute! tx "delete from keyword_parents where child = ?" [old-keyword])
       (d/execute! tx "delete from keywords where name = ?" [old-keyword]))))
  ([db keyword-collection image-collection old-keyword new-keyword]
   (rename-keyword db keyword-collection old-keyword new-keyword)
   (replace-keyword-in-photos db image-collection old-keyword new-keyword)))

(defn merge-keyword
  ([db keyword-collection image-collection dispose-keyword keep-keyword]
   (replace-keyword-in-photos db image-collection dispose-keyword keep-keyword)
   (kw/delete-keyword db keyword-collection dispose-keyword)))

(defn used-keywords
  "returns a set of all keywords found in the given database of images"
  [db _]
  (set (map :keyword (d/query db "select distinct keyword from image_keywords" []))))

(defn unused-keywords
  "returns a set of all keywords found in the keyword-collection but not present in any images"
  [db image-collection keyword-collection]
  (difference
    (set (kw/all-keywords db keyword-collection))
    (used-keywords db image-collection)))

(defn missing-keywords
  "Returns a set of all keywords found in images but not in the keyword collection"
  [db image-collection keyword-collection]
  (difference
    (used-keywords db image-collection)
    (set (kw/all-keywords db keyword-collection))))

(defn add-missing-keywords
  "Add any keywords present in the images but not in the keyword collection"
  ([db image-collection keyword-collection root-keyword]
   (kw/add-keyword db keyword-collection root-keyword "Root")
   (doseq [missing (missing-keywords db image-collection keyword-collection)]
     (kw/add-keyword db keyword-collection missing root-keyword)))
  ([db image-collection keyword-collection]
   (add-missing-keywords db image-collection keyword-collection "orphaned keywords")))

(defn best-image
  "Return the first of the highest rated images."
  [db image-collection given-keyword]
  (best (find-images db image-collection :Keywords given-keyword)))

(defn best-sub-image
  "Return the first of the highest rated images, searches sub keywords too"
  [db image-collection keyword-collection keyword]
  (best (find-all-images db image-collection keyword-collection keyword)))

(defn orphaned-keywords
  [db kw-collection]
  (difference (set (kw/all-keywords db kw-collection))
              (set (kw/all-sub-keywords db kw-collection))))

(defn add-orphaned-keywords
  [db kc]
  (kw/add-keyword db kc "orphaned keywords" "Root")
  (let [orphans (difference (orphaned-keywords db kc) #{"Root"})]
    (doseq [orphan orphans]
      (kw/add-keyword db kc orphan "orphaned keywords"))))
