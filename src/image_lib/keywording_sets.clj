(ns image-lib.keywording-sets
  "Named, reusable keyword sets stored in the photos database.

  A set is a name, an optional single-key shortcut slot, and positional
  keywords. Keyword slot positions are preserved exactly as chosen by the
  user: nil entries represent empty slots and are never sorted or compacted.
  A shortcut is unique across sets; sets without one are stored but not
  assigned to a slot."
  (:require [clojure.string :as str]
            [image-lib.db   :as d]
            [next.jdbc      :as jdbc]))

(defn- trim-keyword
  [keyword]
  (some-> keyword str str/trim not-empty))

(defn normalize-slots
  "Trim keywords while preserving positions. Blank values become nil and
  trailing empty slots are dropped. Throws ex-info with :type
  :duplicate-keyword when the same non-blank keyword appears in more than one
  slot."
  [keywords]
  (let [slots    (->> (or keywords [])
                      (map trim-keyword)
                      (vec))
        slots    (vec (reverse (drop-while nil? (reverse slots))))
        occupied (remove nil? slots)]
    (when (not= (count occupied) (count (distinct occupied)))
      (throw (ex-info "Keyword appears in more than one slot"
                      {:type :duplicate-keyword})))
    slots))

(defn occupied-keywords
  "The non-empty keywords in a positional slot vector."
  [slots]
  (vec (remove nil? slots)))

(defn- set-exists?
  [db name]
  (some? (d/query-one db "select 1 as present from keywording_sets where name = ?" [name])))

(defn- put-slot
  [slots slot keyword]
  (let [slots (if (< slot (count slots))
                slots
                (into slots (repeat (- (inc slot) (count slots)) nil)))]
    (assoc slots slot keyword)))

(defn- rows->slots
  [rows]
  (reduce (fn [slots {:keys [slot keyword]}]
            (put-slot slots slot keyword))
          []
          rows))

(defn- keywords-for
  [db name]
  (rows->slots
    (d/query db
             "select slot, keyword from keywording_set_keywords
              where set_name = ? order by slot"
             [name])))

(defn find-set
  "Return the set named `name` as {:name :shortcut :keywords}, or nil.

  :keywords is a positional vector with nil for empty slots."
  [db name]
  (when-let [row (d/query-one db
                              "select name, shortcut from keywording_sets where name = ?"
                              [name])]
    {:name     (:name row)
     :shortcut (:shortcut row)
     :keywords (keywords-for db (:name row))}))

(defn all-sets
  "Return every set sorted by name, each with positional keywords."
  [db]
  (let [sets   (d/query db "select name, shortcut from keywording_sets order by name" [])
        kw-rows (d/query db
                         "select set_name, slot, keyword from keywording_set_keywords
                          order by set_name, slot"
                         [])
        by-set (reduce (fn [m {:keys [set-name slot keyword]}]
                         (update m set-name #(put-slot (or % []) slot keyword)))
                       {}
                       kw-rows)]
    (mapv (fn [{:keys [name shortcut]}]
            {:name     name
             :shortcut shortcut
             :keywords (get by-set name [])})
          sets)))

(defn set!
  "Create or replace a keywording-set.

  Keywords are trimmed and stored in their given slot positions. Gaps are
  preserved and no sorting is performed. A non-nil shortcut moves the slot to
  this set (clearing any previous occupant). A nil shortcut keeps an existing
  assignment; use `assign-slot!` to unassign."
  [db name keywords shortcut]
  (let [name     (str/trim (str name))
        keywords (normalize-slots keywords)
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
      (doseq [[slot kw] (map-indexed vector keywords)
              :when kw]
        (d/execute! tx
                    "insert into keywording_set_keywords (set_name, slot, keyword)
                     values (?, ?, ?)"
                    [name slot kw]))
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
