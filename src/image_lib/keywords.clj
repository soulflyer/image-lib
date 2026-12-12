(ns image-lib.keywords
  (:require [image-lib.db :as d]
            [next.jdbc    :as jdbc]))

(defn- keyword-exists? [db name]
  (some? (d/query-one db "select 1 as present from keywords where name = ?" [name])))

(defn- children [db name]
  (mapv :child
        (d/query db "select child from keyword_parents where parent = ? order by rowid" [name])))

(defn find-keyword
  [db _ keyword-name]
  (when-let [row (d/query-one db "select name, sample from keywords where name = ?" [keyword-name])]
    {:_id    (:name row)
     :sample (:sample row)
     :sub    (children db keyword-name)}))

(defn root?
  "Checks that keyword collection contains a Root entry. This is usually hidden, but must exist."
  [db _]
  (keyword-exists? db "Root"))

(defn find-sub-keywords
  "given a keyword entry returns a list of all the sub keywords"
  [db _ given-keyword]
  (if-not (keyword-exists? db given-keyword)
    (println (str "Keyword not found:- " given-keyword))
    (let [edges     (d/query db "select parent, child from keyword_parents" [])
          by-parent (reduce (fn [m {:keys [parent child]}]
                              (update m parent (fnil conj []) child))
                            {} edges)
          visited   (volatile! #{})]
      (letfn [(walk [kw]
                (if (contains? @visited kw)
                  []
                  (do
                    (vswap! visited conj kw)
                    (cons kw (mapcat walk (get by-parent kw []))))))]
        (vec (walk given-keyword))))))

(defn add-keyword
  "Add a new keyword"
  [db _ new-keyword parent]
  (jdbc/with-transaction [tx db]
    (d/execute! tx "insert or ignore into keywords (name) values (?)" [new-keyword])
    (when (keyword-exists? tx parent)
      (d/execute! tx "insert or ignore into keyword_parents (parent, child) values (?, ?)"
                  [parent new-keyword]))))

(defn move-keyword
  "Move a keyword from one parent to another"
  [db _ kw old-parent new-parent]
  (jdbc/with-transaction [tx db]
    (d/execute! tx "delete from keyword_parents where parent = ? and child = ?" [old-parent kw])
    (when (keyword-exists? tx new-parent)
      (d/execute! tx "insert or ignore into keyword_parents (parent, child) values (?, ?)"
                  [new-parent kw]))))

(defn add-sample
  "Adds a sample image to a keyword"
  [db _ kw sample]
  (d/execute! db "update keywords set sample = ? where name = ?" [sample kw]))

(defn find-parents
  "given a keyword, returns a list of the parents"
  [db keyword-collection kw]
  (mapv #(find-keyword db keyword-collection (:parent %))
        (d/query db "select parent from keyword_parents where child = ? order by rowid" [kw])))

(defn parent
  "given a keyword returns the _id of the parent"
  [db keyword-collection kw]
  (:_id (first (find-parents db keyword-collection kw))))

(defn keyword-path
  "Given a keyword, returns it's full path as a vector"
  [db keyword-collection kw]
  (if (root? db keyword-collection)
    (loop [k    kw
           acc  []
           seen #{}]
      (cond
        (= k "Root")            (vec (reverse acc))
        (contains? seen k)      (throw (ex-info "Cycle in keyword parents" {:keyword k}))
        :else
        (let [p (parent db keyword-collection k)]
          (if (nil? p)
            (vec (reverse (conj acc k)))
            (recur p (conj acc k) (conj seen k))))))
    (throw (Exception. "Keyword collection has no Root entry"))))

(defn disconnect-keyword
  "Removes keyword from parent keyword but doesn't delete it"
  [db _ keyword parent]
  (d/execute! db "delete from keyword_parents where parent = ? and child = ?" [parent keyword]))

(defn delete-keyword
  "Remove a keyword"
  ([db _ kw _parent]
   (jdbc/with-transaction [tx db]
     (d/execute! tx "delete from keyword_parents where child = ?" [kw])
     (d/execute! tx "delete from keywords where name = ?" [kw])))
  ([db _ kw]
   (jdbc/with-transaction [tx db]
     (d/execute! tx "delete from keyword_parents where child = ?" [kw])
     (d/execute! tx "delete from keywords where name = ?" [kw]))
   (str kw)))

(defn- child-count [db kw]
  (:count (d/query-one db "select count(*) as count from keyword_parents where parent = ?" [kw])))

(defn safe-delete-keyword
  "Delete a keyword, but only if it has no sub keywords"
  ([db keyword-collection kw]
   (when (zero? (child-count db kw))
     (delete-keyword db keyword-collection kw)))
  ([db keyword-collection kw parent]
   (when (zero? (child-count db kw))
     (delete-keyword db keyword-collection kw parent))))

(defn all-keywords
  "returns all the keyword ids"
  [db _]
  (mapv :name (d/query db "select name from keywords order by rowid" [])))

(defn all-sub-keywords
  [db _]
  (set (map :child (d/query db "select child from keyword_parents" []))))

(defn keyword-index
  "Returns a map of keyword name to a keyword map with :_id, :sample and :sub.

  :sub is a vector of the direct children of the keyword, in the same shape
  as the maps returned by find-keyword."
  [db _]
  (let [keywords (d/query db "select name, sample from keywords order by rowid" [])
        edges    (d/query db "select parent, child from keyword_parents order by rowid" [])
        children (reduce (fn [m {:keys [parent child]}]
                           (update m parent (fnil conj []) child))
                         {} edges)]
    (into {}
          (map (fn [{:keys [name sample]}]
                 [name {:_id    name
                        :sample sample
                        :sub    (get children name [])}])
               keywords))))
