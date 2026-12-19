(ns image-lib.utils.database
  "Test database helpers.

  Every call to `connect` creates a brand new temporary SQLite database,
  applies the Migratus migrations, and opens a single connection with
  foreign keys enabled. The tests therefore never touch ~/Pictures/photos.db
  and never depend on data left behind by another test run."
  (:require [clojure.java.io :as io]
            [image-lib.migrate :as migrate]
            [next.jdbc :as jdbc]))

(def db-name "test")
(def images "images")
(def keywords "keywords")
(def preferences "preferences")
(def keywording_sets "keywording_sets")
(def keywording_set_keywords "keywording_set_keywords")
(def tables [images keywords preferences keywording_sets keywording_set_keywords])

(def ^:private state (atom nil))

(defn- temp-path []
  (let [file (java.io.File/createTempFile "image-lib-test-" ".db")]
    ;; Migratus wants to create the file itself, so remove the placeholder.
    (.delete file)
    (.getAbsolutePath file)))

(defn- delete-files! [path]
  (doseq [suffix ["" "-wal" "-shm"]
          :let [file (io/file (str path suffix))]
          :when (.exists file)]
    (.delete file)))

(defn disconnect!
  "Close the test connection and delete the temporary database."
  []
  (when-let [{:keys [connection path]} @state]
    (try
      (.close connection)
      (catch Exception _))
    (delete-files! path)
    (reset! state nil)))

(defn connect
  ([]
   (connect db-name))
  ([_db-name]
   ;; The Mongo implementation took a database name. The first argument is
   ;; ignored now, but callers still pass it, so keep the arity.
   (disconnect!)
   (let [path (temp-path)]
     (migrate/migrate! {:dbtype "sqlite" :dbname path})
     (let [datasource (jdbc/get-datasource {:dbtype "sqlite" :dbname path})
           connection (jdbc/get-connection datasource)]
       (jdbc/execute-one! connection ["PRAGMA foreign_keys=ON"])
       (reset! state {:connection connection :path path})
       connection))))

(defn connection
  ([]
   (connection db-name))
  ([_db-name]
   (or (:connection @state) (connect db-name))))

(def ^:private delete-sql
  {images      ["delete from image_metadata"
                "delete from image_keywords"
                "delete from images"]
   keywords     ["delete from keyword_parents"
                 "delete from keywords"]
   preferences  ["delete from preferences"]
   keywording_sets ["delete from keywording_set_keywords"
                    "delete from keywording_sets"]})

(defn empty-tables!
  ([]
   (empty-tables! (connection) tables))
  ([db table-names]
   (println "emptying " table-names)
   (doseq [table table-names
           sql   (get delete-sql table)]
     (jdbc/execute-one! db [sql]))))
