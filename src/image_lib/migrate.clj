(ns image-lib.migrate
  "Schema migration support, backed by Migratus.

  The migration SQL lives under resources/migrations and is shared by every
  process that creates or upgrades the database. image-search never runs this:
  it opens the database read-only."
  (:require [migratus.core :as migratus]
            [next.jdbc :as jdbc]))

(defn default-db-path []
  (str (System/getProperty "user.home") "/Pictures/photos.db"))

(defn migrate!
  "Apply pending migrations to db-spec (a next.jdbc spec)."
  [db-spec]
  (migratus/migrate {:db db-spec
                     :migration-dir "migrations"
                     :store :database}))

(defn -main
  "Create or upgrade the photos database. Defaults to ~/Pictures/photos.db."
  [& [path]]
  (let [path (or path (default-db-path))]
    (println "Migrating" path)
    (migrate! {:dbtype "sqlite" :dbname path})
    (with-open [conn (jdbc/get-connection (jdbc/get-datasource {:dbtype "sqlite" :dbname path}))]
      (jdbc/execute-one! conn ["PRAGMA journal_mode=WAL"]))
    (println "Done.")))
