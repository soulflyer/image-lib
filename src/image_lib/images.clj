(ns image-lib.images
  (:require [clojure.java.shell :refer [sh]]
            [clojure.string     :as str]
            [image-lib.db       :as d]
            [image-lib.helper   :refer [image-path]]
            [image-lib.keywords :as kw]))

(def ^:private core-columns
  {"_id"              "id"
   "id"               "id"
   "Year"             "year"
   "Month"            "month"
   "Project"          "project"
   "Version"          "version"
   "Rating"           "rating"
   "Object-Name"      "object_name"
   "Caption-Abstract" "caption"})

(defn- row->image [row]
  (cond-> {:_id     (:id row)
           :Year    (:year row)
           :Month   (:month row)
           :Project (:project row)
           :Version (:version row)}
    (some? (:rating row))        (assoc :Rating (:rating row))
    (some? (:object-name row))   (assoc :Object-Name (:object-name row))
    (some? (:caption row))       (assoc :Caption-Abstract (:caption row))))

(defn- chunked [coll]
  (partition-all 500 coll))

(defn- fetch-keywords [db ids]
  (reduce
    (fn [result chunk]
      (let [sql (str "select image_id, keyword from image_keywords where image_id in ("
                     (d/placeholders (count chunk)) ") order by rowid")
            rows (d/query db sql chunk)]
        (reduce (fn [m {:keys [image-id keyword]}]
                  (update m image-id (fnil conj []) keyword))
                result rows)))
    {} (chunked ids)))

(defn- fetch-metadata [db ids]
  (reduce
    (fn [result chunk]
      (let [sql (str "select image_id, field, value from image_metadata where image_id in ("
                     (d/placeholders (count chunk)) ")")
            rows (d/query db sql chunk)]
        (reduce (fn [m {:keys [image-id field value]}]
                  (assoc-in m [image-id (keyword field)] value))
                result rows)))
    {} (chunked ids)))

(defn attach-details
  "Add the :Keywords vector and imported metadata keys to a collection of
  image maps produced by row->image."
  [db images]
  (if (empty? images)
    []
    (let [ids      (mapv :_id images)
          keywords (fetch-keywords db ids)
          metadata (fetch-metadata db ids)]
      (mapv (fn [image]
              (merge (get metadata (:_id image) {})
                     image
                     {:Keywords (get keywords (:_id image) [])}))
            images))))

(defn- rows->images [db rows]
  (attach-details db (mapv row->image rows)))

(defn all-images
  "Returns every image, with its keywords and imported metadata."
  [db _]
  (rows->images db (d/query db "select * from images order by rowid" [])))

(defn images
  "Returns all the images from a given year month project"
  ([db _ year]
   (rows->images db (d/query db "select * from images where year = ? order by rowid" [year])))
  ([db _ year month]
   (rows->images db (d/query db "select * from images where year = ? and month = ? order by rowid"
                             [year month])))
  ([db _ year month project]
   (rows->images db (d/query db "select * from images where year = ? and month = ? and project = ? order by rowid"
                             [year month project]))))

(defn- metadata-images [db field value]
  (rows->images db
                (d/query db
                         "select i.* from images i
                          join image_metadata m on m.image_id = i.id
                          where m.field = ? and m.value = ?
                          order by i.rowid"
                         [field value])))

(defn- keyword-images [db keyword]
  (rows->images db
                (d/query db
                         "select i.* from images i
                          join image_keywords ik on ik.image_id = i.id
                          where ik.keyword = ?
                          order by i.rowid"
                         [keyword])))

(defn find-images
  "Searches database collection for entries where the given field matches the given value"
  [db _ field value]
  (let [field (name field)]
    (if-let [column (get core-columns field)]
      (rows->images db
                    (d/query db (str "select * from images where " column " = ? order by rowid")
                             [(if (= column "rating") (d/parse-rating value) value)]))
      (if (= field "Keywords")
        (keyword-images db value)
        (metadata-images db field value)))))

(defn find-image
  "returns an image given its id"
  ([db _ id]
   (when-let [row (d/query-one db "select * from images where id = ?" [id])]
     (first (attach-details db [(row->image row)]))))
  ([db collection year month project pic]
   (find-image db collection (str year month project pic))))

(defn find-all-images
  "Given a keyword searches the database for images containing it or any of its sub keywords"
  [db image-collection keyword-collection given-keyword]
  (mapcat #(find-images db image-collection "Keywords" %)
          (kw/find-sub-keywords db keyword-collection given-keyword)))

(defn find-images-containing
  "Searches database collection for entries where the given field contains the given value"
  [db _ field value]
  (let [field   (name field)
        pattern (str "%" value "%")]
    (if-let [column (get core-columns field)]
      (rows->images db
                    (d/query db (str "select * from images where " column " like ? order by rowid")
                             [pattern]))
      (if (= field "Keywords")
        (rows->images db
                      (d/query db
                               "select i.* from images i
                                join image_keywords ik on ik.image_id = i.id
                                where ik.keyword like ?
                                order by i.rowid"
                               [pattern]))
        (rows->images db
                      (d/query db
                               "select i.* from images i
                                join image_metadata m on m.image_id = i.id
                                where m.value like ?
                                order by i.rowid"
                               [pattern]))))))

(defn all-image-paths
  "Returns the path of every image in the database"
  [db _]
  (map image-path
       (map row->image
            (d/query db "select year, month, project, version from images order by rowid" []))))

(defn open-images
  "open the given images in an external viewer"
  [pics base-directory external-viewer]
  (sh "xargs" external-viewer
    :in (str/join " " (map #(str base-directory "/" %)
                        (map image-path pics)))))
