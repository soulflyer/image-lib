(ns image-lib.images-test
  (:require [clojure.test :refer :all]
            [expectations.clojure.test :refer :all]
            [image-lib.helper :as helper]
            [image-lib.images :as sut]
            [image-lib.utils.database :as db]
            [image-lib.utils.fixtures :as fixtures]))

(use-fixtures :once
  fixtures/database fixtures/seed-images fixtures/seed-keywords)


(deftest images
  []
  (expect
    ["1958/10/12-Test-Project/DIW_001.jpg"
     "1958/10/12-Test-Project/DIW_002.jpg"]
    (helper/image-paths (sut/images (db/connection) db/images "1958" "10" "12-Test-Project"))))


(deftest all-images
  []
  (let [images (sut/all-images (db/connection) db/images)]
    (expect 4 (count images))
    (expect
      #{"19830115-Test-ProjectDIW_001"
        "19811018-Test-ProjectDIW_002"
        "19581012-Test-ProjectDIW_001"
        "19581012-Test-ProjectDIW_002"}
      (set (map :_id images)))
    (expect
      ["Kathryn" "color"]
      (:Keywords (first images)))))


(deftest find-images
  []
  (expect
    {:_id "19830115-Test-ProjectDIW_001"}
    (in (first (sut/find-images (db/connection) db/images "Keywords" "Kathryn")))))


(deftest find-images-containing
  []
  (expect {:_id "19830115-Test-ProjectDIW_001"}
    (in (first
          (sut/find-images-containing (db/connection) db/images "Keywords" "Kat")))))


(deftest find-all-images
  []
  (expect {:_id "19811018-Test-ProjectDIW_002"}
    (in
      (last
        (sort-by :Rating
          (sut/find-all-images (db/connection) db/images db/keywords "people"))))))
