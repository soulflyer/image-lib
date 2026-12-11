(ns image-lib.migrate-mongo
  "One-off ETL: copy the legacy Mongo `photos` database into SQLite.

  Mongo is only read from. Run with:

    lein run -m image-lib.migrate-mongo [mongo-uri] [sqlite-path] [--reset]

  Defaults: mongodb://localhost:27017/photos and ~/Pictures/photos.db.
  The SQLite schema must already exist (run image-lib.migrate first)."
  (:require [clojure.string :as str]
            [monger.collection :as mc]
            [monger.core :as mg]
            [next.jdbc :as jdbc]))

(def default-mongo-uri "mongodb://localhost:27017/photos")
(def default-db-path (str (System/getProperty "user.home") "/Pictures/photos.db"))
(def batch-size 1000)

(def core-fields
  "Mongo fields that become first-class columns in the images table."
  #{:_id :Year :Month :Project :Version :Rating :Keywords :Object-Name :Caption-Abstract})

(defn parse-rating [s]
  (when (and s (not (str/blank? s)))
    (try
      (Double/parseDouble s)
      (catch NumberFormatException _
        nil))))

(defn image-row [img]
  [(:_id img)
   (:Year img)
   (:Month img)
   (:Project img)
   (:Version img)
   (parse-rating (:Rating img))
   (:Object-Name img)
   (:Caption-Abstract img)])

(defn image-keyword-rows [img]
  (mapv (fn [kw] [(:_id img) kw]) (or (:Keywords img) [])))

(defn metadata-rows [img]
  (mapv (fn [[k v]]
          [(:_id img) (name k) (str v)])
        (remove (fn [[k v]] (or (contains? core-fields k) (nil? v))) img)))

(defn keyword-row [kw]
  [(:_id kw) (:sample kw)])

(defn keyword-parent-rows [kw]
  (mapv (fn [child] [(:_id kw) child]) (or (:sub kw) [])))

(defn insert-batch! [conn sql rows]
  (doseq [batch (partition-all batch-size rows)]
    (jdbc/execute-batch! conn sql (mapv vec batch) {})))

(defn count-images [tx]
  (:count (jdbc/execute-one! tx ["select count(*) as count from images"])))

(defn clear! [tx]
  (doseq [table ["image_metadata"
                 "image_keywords"
                 "keyword_parents"
                 "keywords"
                 "preferences"
                 "images"]]
    (jdbc/execute-one! tx [(str "delete from " table)])))

(defn actual-counts [conn]
  (jdbc/execute-one! conn ["select
      (select count(*) from images) as images,
      (select count(*) from image_keywords) as image_keywords,
      (select count(*) from image_metadata) as image_metadata,
      (select count(*) from keywords) as keywords,
      (select count(*) from keyword_parents) as keyword_parents,
      (select count(*) from preferences) as preferences"]))

(defn expected-counts [images keywords preferences]
  {:images (count images)
   :image_keywords (transduce (map #(count (or (:Keywords %) []))) + 0 images)
   :image_metadata (transduce (map #(count (metadata-rows %))) + 0 images)
   :keywords (count keywords)
   :keyword_parents (transduce (map #(count (or (:sub %) []))) + 0 keywords)
   :preferences (count preferences)})

(defn ensure-schema! [tx]
  (try
    (count-images tx)
    (catch Exception e
      (throw (ex-info "SQLite schema is missing; run image-lib.migrate first." {} e)))))

(defn import! [db db-path reset?]
  (let [images (vec (mc/find-maps db "images"))
        keywords (vec (mc/find-maps db "keywords"))
        preferences (vec (mc/find-maps db "preferences"))
        expected (expected-counts images keywords preferences)
        ds (jdbc/get-datasource {:dbtype "sqlite" :dbname db-path})]
    (println (format "Read %d images, %d keywords, %d preferences from Mongo"
                     (count images) (count keywords) (count preferences)))
    (with-open [conn (jdbc/get-connection ds)]
      (jdbc/execute-one! conn ["pragma foreign_keys=on"])
      (jdbc/with-transaction [tx conn]
        (ensure-schema! tx)
        (when reset?
          (println "Clearing existing SQLite data...")
          (clear! tx))
        (when (pos? (count-images tx))
          (throw (ex-info (str "SQLite already contains " (count-images tx)
                               " images; pass --reset to replace the data.")
                          {})))

        (println "Inserting images...")
        (insert-batch! tx
                       "insert into images
                          (id, year, month, project, version, rating, object_name, caption)
                        values (?, ?, ?, ?, ?, ?, ?, ?)"
                       (mapv image-row images))

        (println "Inserting image keywords...")
        (insert-batch! tx
                       "insert into image_keywords (image_id, keyword) values (?, ?)"
                       (into [] (mapcat image-keyword-rows) images))

        (println "Inserting image metadata...")
        (insert-batch! tx
                       "insert into image_metadata (image_id, field, value) values (?, ?, ?)"
                       (into [] (mapcat metadata-rows) images))

        (println "Inserting keywords...")
        (insert-batch! tx
                       "insert into keywords (name, sample) values (?, ?)"
                       (mapv keyword-row keywords))

        (println "Inserting keyword parents...")
        (insert-batch! tx
                       "insert into keyword_parents (parent, child) values (?, ?)"
                       (into [] (mapcat keyword-parent-rows) keywords))

        (println "Inserting preferences...")
        (insert-batch! tx
                       "insert into preferences (name, path) values (?, ?)"
                       (mapv (fn [p] [(:_id p) (:path p)]) preferences))

        (let [actual (actual-counts tx)
              violations (jdbc/execute! tx ["pragma foreign_key_check"])]
          (println "Expected:" expected)
          (println "Actual:  " actual)
          (when (not= expected actual)
            (throw (ex-info "Imported row counts do not match Mongo." {:expected expected :actual actual})))
          (when (seq violations)
            (throw (ex-info "Foreign key violations after import." {:violations violations})))))
      (println "Import complete."))))

(defn -main [& args]
  (let [reset? (boolean (some #{"--reset"} args))
        [mongo-uri db-path] (remove #(= "--reset" %) args)
        mongo-uri (or mongo-uri default-mongo-uri)
        db-path (or db-path default-db-path)]
    (println "Mongo:" mongo-uri)
    (println "SQLite:" db-path)
    (let [{:keys [conn db]} (mg/connect-via-uri mongo-uri)]
      (try
        (import! db db-path reset?)
        (finally
          (mg/disconnect conn))))))
