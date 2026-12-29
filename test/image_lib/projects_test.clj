(ns image-lib.projects-test
  (:require [clojure.test :refer :all]
            [expectations.clojure.test :refer :all]
            [image-lib.db :as d]
            [image-lib.projects :as sut]
            [image-lib.utils.database :as db]
            [image-lib.utils.database.seed :as seed]
            [image-lib.utils.fixtures :as fixtures]))

(use-fixtures :once
  fixtures/database fixtures/seed-images)


(deftest all-projects
  []
  (expect
    ["1958/10/12-Test-Project"
     "1981/10/18-Test-Project"
     "1983/01/15-Test-Project"]
    (sut/all-projects (db/connection) db/images)))


(deftest project-paths
  []
  (expect
    ["1958/10/12-Test-Project/DIW_001.jpg"
     "1958/10/12-Test-Project/DIW_002.jpg"]
    (sut/project-paths (db/connection) db/images "1958" "10" "12-Test-Project")))

(deftest project-keyword-counts
  []
  (let [conn (db/connection)]
    (try
      (db/empty-tables! conn [db/images])
      (expect [] (sut/project-keyword-counts conn db/images))
      (finally
        (seed/images conn)))
    (try
      (doseq [[id year month project version keywords]
              [["20990101none001" "2099" "01" "01-none" "001" []]
               ["20990101none002" "2099" "01" "01-none" "002" []]
               ["20990102mixed001" "2099" "01" "02-mixed" "001" ["A" "B"]]
               ["20990102mixed002" "2099" "01" "02-mixed" "002" ["A"]]
               ["20990102mixed003" "2099" "01" "02-mixed" "003" []]
               ["20990203all001" "2099" "02" "03-all" "001" ["A"]]
               ["20990203all002" "2099" "02" "03-all" "002" ["B"]]]]
        (d/execute! conn
                    "insert into images (id, year, month, project, version)
                     values (?, ?, ?, ?, ?)"
                    [id year month project version])
        (doseq [keyword keywords]
          (d/execute! conn
                      "insert into image_keywords (image_id, keyword) values (?, ?)"
                      [id keyword])))
      (expect
        [{:year "2099" :month "01" :project "01-none" :total 2 :keyworded 0}
         {:year "2099" :month "01" :project "02-mixed" :total 3 :keyworded 2}
         {:year "2099" :month "02" :project "03-all" :total 2 :keyworded 2}]
        (filterv #(= "2099" (:year %))
                 (sut/project-keyword-counts conn db/images)))
      (finally
        (d/execute! conn "delete from images where year = ?" ["2099"])))))
