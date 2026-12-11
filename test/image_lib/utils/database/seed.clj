(ns image-lib.utils.database.seed
  (:require [image-lib.db :as d]
            [image-lib.utils.database :refer [connection]]))

(def preferences-data
  [{:name "masters-directory"
    :path "/Users/iain/Pictures"}])

(def images-data
  [{:id       "19830115-Test-ProjectDIW_001"
    :year     "1983"
    :month    "01"
    :project  "15-Test-Project"
    :version  "DIW_001"
    :rating   4.0
    :keywords ["Kathryn" "color"]}
   {:id       "19811018-Test-ProjectDIW_002"
    :year     "1981"
    :month    "10"
    :project  "18-Test-Project"
    :version  "DIW_002"
    :rating   5.0
    :keywords ["Rachael" "colour"]}
   {:id       "19581012-Test-ProjectDIW_001"
    :year     "1958"
    :month    "10"
    :project  "12-Test-Project"
    :version  "DIW_001"
    :rating   3.0
    :keywords ["Iain" "I'm a missing keyword"]}
   {:id       "19581012-Test-ProjectDIW_002"
    :year     "1958"
    :month    "10"
    :project  "12-Test-Project"
    :version  "DIW_002"
    :rating   4.0
    :keywords ["Iain"]}])

(def keywords-data
  [["people"                   ["Kathryn" "Rachael" "me"]]
   ["Kathryn"                  []]
   ["Iain"                     []]
   ["Rachael"                  []]
   ["me"                       ["Iain"]]
   ["Root"                     ["people"]]
   ["colour"                   []]
   ["color"                    []]
   ["I'm an orphaned keyword"  []]])

(defn preferences
  ([]
   (preferences (connection)))
  ([db]
   (println "Seeding Preferences")
   (doseq [{:keys [name path]} preferences-data]
     (d/execute! db "insert into preferences (name, path) values (?, ?)" [name path]))))

(defn images
  ([]
   (images (connection)))
  ([db]
   (println "Seeding images")
   (doseq [{:keys [id year month project version rating keywords]} images-data]
     (d/execute! db
                 "insert into images (id, year, month, project, version, rating)
                  values (?, ?, ?, ?, ?, ?)"
                 [id year month project version rating])
     (doseq [keyword keywords]
       (d/execute! db "insert into image_keywords (image_id, keyword) values (?, ?)"
                   [id keyword])))))

(defn keywords
  ([]
   (keywords (connection)))
  ([db]
   (println "seeding keywords")
   (doseq [[name _] keywords-data]
     (d/execute! db "insert into keywords (name) values (?)" [name]))
   (doseq [[parent children] keywords-data
           child children]
     (d/execute! db "insert into keyword_parents (parent, child) values (?, ?)"
                 [parent child]))))
