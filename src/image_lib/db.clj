(ns image-lib.db
  "Small next.jdbc helpers shared by the image-lib namespaces.

  The first argument of every public image-lib function is a next.jdbc
  connectable: a DataSource or an open Connection."
  (:require [clojure.string :as str]
            [next.jdbc :as jdbc]
            [next.jdbc.result-set :as rs]))

(def ^:private opts {:builder-fn rs/as-unqualified-kebab-maps})

(defn query
  "Run a query and return a vector of maps with kebab-case keyword keys."
  [db sql params]
  (jdbc/execute! db (into [sql] params) opts))

(defn query-one
  [db sql params]
  (jdbc/execute-one! db (into [sql] params) opts))

(defn execute!
  "Run an insert/update/delete. Returns the update-count map."
  [db sql params]
  (jdbc/execute-one! db (into [sql] params)))

(defn placeholders [n]
  (str/join "," (repeat n "?")))

(defn parse-rating [value]
  (cond
    (nil? value) nil
    (number? value) (double value)
    (and (string? value) (not (str/blank? value)))
    (try
      (Double/parseDouble value)
      (catch NumberFormatException _
        nil))
    :else nil))
