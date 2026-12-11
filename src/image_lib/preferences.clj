(ns image-lib.preferences
  (:require [image-lib.db :as d]))

(defn preference
  "return the value of the preference from the db"
  [db _ pref]
  (:path (d/query-one db "select path from preferences where name = ?" [pref])))

(defn preferences
  "return all the preferences"
  [db _]
  (mapv (fn [row] {:_id (:name row) :path (:path row)})
        (d/query db "select name, path from preferences order by rowid" [])))

(defn preference!
  "set the value of preference in the db"
  [db _ pref value]
  (d/execute! db
              "insert into preferences (name, path) values (?, ?)
               on conflict (name) do update set path = excluded.path"
              [pref value]))
