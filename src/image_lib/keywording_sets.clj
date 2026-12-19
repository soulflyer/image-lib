(ns image-lib.keywording-sets
  "Named, reusable keyword sets stored in the photos database.

  A set is a name, an optional single-key shortcut slot, and a list of
  keywords. A shortcut is unique across sets; sets without one are stored but
  not assigned to a slot."
  (:require [clojure.string :as str]
            [image-lib.db   :as d]
            [next.jdbc      :as jdbc]))

(defn- normalize-keywords
  [keywords]
  (->> keywords
       (map #(str/trim (str %)))
       (remove str/blank?)
       distinct
       sort
       vec))

(defn- set-exists?
  [db name]
  (some? (d/query-one db "select 1 as present from keywording_sets where name = ?" [name])))

(defn- keywords-for
  [db name]
  (mapv :keyword
        (d/query db
                 "select keyword from keywording_set_keywords
                  where set_name = ? order by keyword"
                 [name])))

(defn find-set
  "Return the set named `name` as {:name :shortcut :keywords}, or nil."
  [db name]
  (when-let [row (d/query-one db
                              "select name, shortcut from keywording_sets where name = ?"
                              [name])]
    {:name     (:name row)
     :shortcut (:shortcut row)
     :keywords (keywords-for db (:name row))}))

(defn all-sets
  "Return every set sorted by name, each with sorted keywords."
  [db]
  (let [sets   (d/query db "select name, shortcut from keywording_sets order by name" [])
        kw-rows (d/query db
                         "select set_name, keyword from keywording_set_keywords
                          order by set_name, keyword"
                         [])
        by-set (reduce (fn [m {:keys [set-name keyword]}]
                         (update m set-name (fnil conj []) keyword))
                       {}
                       kw-rows)]
    (mapv (fn [{:keys [name shortcut]}]
            {:name     name
             :shortcut shortcut
             :keywords (get by-set name [])})
          sets)))

(defn set!
  "Create or replace a keywording-set.

  Keywords are trimmed, de-duplicated and sorted. A non-nil shortcut moves the
  slot to this set (clearing any previous occupant). A nil shortcut keeps an
  existing assignment; use `assign-slot!` to unassign."
  [db name keywords shortcut]
  (let [name     (str/trim (str name))
        keywords (normalize-keywords keywords)
        shortcut (not-empty shortcut)]
    (jdbc/with-transaction [tx db]
      (when shortcut
        (d/execute! tx
                    "update keywording_sets set shortcut = null
                     where shortcut = ? and name <> ?"
                    [shortcut name]))
      (d/execute! tx
                  "insert into keywording_sets (name, shortcut) values (?, ?)
                   on conflict (name) do update
                   set shortcut = coalesce(excluded.shortcut, keywording_sets.shortcut)"
                  [name shortcut])
      (d/execute! tx "delete from keywording_set_keywords where set_name = ?" [name])
      (doseq [kw keywords]
        (d/execute! tx
                    "insert into keywording_set_keywords (set_name, keyword) values (?, ?)"
                    [name kw]))
      (find-set tx name))))

(defn delete!
  "Delete a set. Its keywords go with it. Returns the update count map."
  [db name]
  (d/execute! db "delete from keywording_sets where name = ?" [name]))

(defn rename!
  "Rename `from` to `to`, preserving keywords and shortcut.

  Returns :ok, :not-found when `from` does not exist, or :conflict when `to`
  already exists."
  [db from to]
  (let [from (str/trim (str from))
        to   (str/trim (str to))]
    (jdbc/with-transaction [tx db]
      (cond
        (not (set-exists? tx from)) :not-found
        (set-exists? tx to)         :conflict
        :else (do
                (d/execute! tx "update keywording_sets set name = ? where name = ?" [to from])
                :ok)))))

(defn assign-slot!
  "Point shortcut slot `shortcut` at `name`, or unassign it when `shortcut` is
  nil/blank. Any set previously holding the slot becomes unassigned.

  Returns :ok or :not-found."
  [db name shortcut]
  (let [shortcut (not-empty shortcut)]
    (jdbc/with-transaction [tx db]
      (if-not (set-exists? tx name)
        :not-found
        (do
          (if shortcut
            (do
              (d/execute! tx
                          "update keywording_sets set shortcut = null
                           where shortcut = ? and name <> ?"
                          [shortcut name])
              (d/execute! tx
                          "update keywording_sets set shortcut = ? where name = ?"
                          [shortcut name]))
            (d/execute! tx
                        "update keywording_sets set shortcut = null where name = ?"
                        [name]))
          :ok)))))
