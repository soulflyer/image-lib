(ns image-lib.preferences-test
  (:require [clojure.test :refer :all]
            [expectations.clojure.test :refer :all]
            [image-lib.preferences :as sut]
            [image-lib.utils.database :as database]
            [image-lib.utils.fixtures :as fixtures]))


(use-fixtures :each
  fixtures/database fixtures/seed-preferences)


(deftest preferences
  (expect
    "/Users/iain/Pictures"
    (sut/preference (database/connection) database/preferences "masters-directory")))


(deftest set-preference
  (sut/preference! (database/connection) database/preferences "masters-directory" "/tmp")
  (expect
    "/tmp"
    (sut/preference (database/connection) database/preferences "masters-directory")))
