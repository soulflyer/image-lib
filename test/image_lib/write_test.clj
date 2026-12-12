(ns image-lib.write-test
  (:require [clojure.test :refer :all]
            [expectations.clojure.test :refer :all]
            [image-lib.db :as d]
            [image-lib.images :as images]
            [image-lib.utils.database :as db]
            [image-lib.utils.fixtures :as fixtures]
            [image-lib.write :as sut]))

(use-fixtures :each fixtures/database fixtures/seed-images)

(deftest write-rating
  (let [id "19830115-Test-ProjectDIW_001"]
    (expect 4.0 (:Rating (images/find-image (db/connection) db/images id)))
    (sut/write-rating (db/connection) db/images id "5.0")
    (expect 5.0 (:Rating (images/find-image (db/connection) db/images id)))))

(deftest write-title-and-caption
  (let [id "19830115-Test-ProjectDIW_001"]
    (sut/write-title (db/connection) db/images id "A title")
    (expect "A title" (:Object-Name (images/find-image (db/connection) db/images id)))
    (sut/write-caption (db/connection) db/images id "A caption")
    (expect "A caption" (:Caption-Abstract (images/find-image (db/connection) db/images id)))))

(deftest imported-metadata-cannot-be-written
  (let [id "19830115-Test-ProjectDIW_001"]
    (d/execute! (db/connection)
                "insert into image_metadata (image_id, field, value) values (?, ?, ?)"
                [id "Make" "Canon"])
    (sut/write-rating (db/connection) db/images id "5.0")
    (sut/write-title (db/connection) db/images id "A title")
    (sut/write-caption (db/connection) db/images id "A caption")
    (expect "Canon" (:Make (images/find-image (db/connection) db/images id)))))
