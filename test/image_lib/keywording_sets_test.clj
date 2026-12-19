(ns image-lib.keywording-sets-test
  (:require [clojure.test :refer :all]
            [expectations.clojure.test :refer :all]
            [image-lib.keywording-sets :as sut]
            [image-lib.utils.database :as database]
            [image-lib.utils.fixtures :as fixtures]
            [next.jdbc :as jdbc]))

(use-fixtures :each fixtures/database)

(deftest create-and-read-set
  (let [db (database/connection)]
    (testing "keywords are trimmed, deduplicated and sorted"
      (sut/set! db "Tools" [" plane " "chisel" "plane" ""] "h")
      (expect
        [{:name "Tools" :shortcut "h" :keywords ["chisel" "plane"]}]
        (sut/all-sets db)))
    (testing "replacing keywords keeps the existing shortcut"
      (sut/set! db "Tools" ["saw"] nil)
      (expect
        [{:name "Tools" :shortcut "h" :keywords ["saw"]}]
        (sut/all-sets db)))
    (testing "a nil shortcut on create stays unassigned"
      (sut/set! db "Paper" ["origami"] nil)
      (expect
        {:name "Paper" :shortcut nil :keywords ["origami"]}
        (sut/find-set db "Paper")))))

(deftest all-sets-sorted-by-name
  (let [db (database/connection)]
    (sut/set! db "Wood" ["plank"] "j")
    (sut/set! db "Tools" ["chisel"] "h")
    (sut/set! db "Paper" [] nil)
    (expect
      ["Paper" "Tools" "Wood"]
      (mapv :name (sut/all-sets db)))))

(deftest delete-cascades-keywords
  (let [db (database/connection)]
    (sut/set! db "Tools" ["chisel" "plane"] "h")
    (sut/delete! db "Tools")
    (expect [] (sut/all-sets db))
    (expect
      0
      (:cnt (jdbc/execute-one! db ["select count(*) as cnt from keywording_set_keywords"])))))

(deftest rename-preserves-keywords-and-shortcut
  (let [db (database/connection)]
    (sut/set! db "Tools" ["chisel" "plane"] "h")
    (sut/set! db "Wood" ["plank"] "j")
    (testing "rename succeeds and cascades"
      (expect :ok (sut/rename! db "Tools" "Workshop"))
      (expect
        {:name "Workshop" :shortcut "h" :keywords ["chisel" "plane"]}
        (sut/find-set db "Workshop"))
      (expect nil (sut/find-set db "Tools")))
    (testing "renaming to an existing name conflicts"
      (expect :conflict (sut/rename! db "Workshop" "Wood"))
      (expect
        {:name "Workshop" :shortcut "h" :keywords ["chisel" "plane"]}
        (sut/find-set db "Workshop")))
    (testing "renaming a missing set reports not-found"
      (expect :not-found (sut/rename! db "Missing" "Other")))))

(deftest assign-slot-moves-the-shortcut
  (let [db (database/connection)]
    (sut/set! db "Tools" ["chisel"] "h")
    (sut/set! db "Wood" ["plank"] nil)
    (testing "assigning an occupied slot displaces the previous set"
      (expect :ok (sut/assign-slot! db "Wood" "h"))
      (expect nil (:shortcut (sut/find-set db "Tools")))
      (expect "h" (:shortcut (sut/find-set db "Wood"))))
    (testing "creating a set with an occupied shortcut also displaces"
      (sut/set! db "Paper" ["origami"] "h")
      (expect nil (:shortcut (sut/find-set db "Wood")))
      (expect "h" (:shortcut (sut/find-set db "Paper"))))
    (testing "assigning nil unassigns the slot"
      (expect :ok (sut/assign-slot! db "Paper" nil))
      (expect nil (:shortcut (sut/find-set db "Paper"))))
    (testing "assigning a missing set reports not-found"
      (expect :not-found (sut/assign-slot! db "Missing" "j")))))

(deftest many-sets-may-share-no-slots
  (let [db (database/connection)]
    (doseq [i (range 12)]
      (sut/set! db (str "Set " (format "%02d" i)) [(str "kw" i)] (when (< i 10) (str "slot" i))))
    (let [sets (sut/all-sets db)]
      (expect 12 (count sets))
      (expect 10 (count (filter :shortcut sets)))
      (expect 2 (count (remove :shortcut sets))))))
