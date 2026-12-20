(ns image-lib.keywording-sets-test
  (:require [clojure.java.io :as io]
            [clojure.test :refer :all]
            [expectations.clojure.test :refer :all]
            [image-lib.keywording-sets :as sut]
            [image-lib.migrate :as migrate]
            [image-lib.utils.database :as database]
            [image-lib.utils.fixtures :as fixtures]
            [migratus.core :as migratus]
            [next.jdbc :as jdbc]))

(use-fixtures :each fixtures/database)

(deftest create-and-read-set
  (let [db (database/connection)]
    (testing "keywords are trimmed and keep their slot positions"
      (sut/set! db "Tools" [" plane " nil "chisel" ""] "h")
      (expect
        [{:name "Tools" :shortcut "h" :keywords ["plane" nil "chisel"]}]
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

(deftest slot-order-and-gaps-are-preserved
  (let [db (database/connection)]
    (sut/set! db "Tools" [nil "chisel" nil nil "plane"] "h")
    (expect
      [{:name "Tools" :shortcut "h" :keywords [nil "chisel" nil nil "plane"]}]
      (sut/all-sets db))
    (testing "read from find-set has the same gaps"
      (expect
        {:name "Tools" :shortcut "h" :keywords [nil "chisel" nil nil "plane"]}
        (sut/find-set db "Tools")))
    (testing "replacing with a shorter set removes trailing slots"
      (sut/set! db "Tools" ["only"] nil)
      (expect {:name "Tools" :shortcut "h" :keywords ["only"]}
              (sut/find-set db "Tools")))))

(deftest duplicate-keywords-are-rejected
  (let [db (database/connection)]
    (is (thrown-with-msg?
          clojure.lang.ExceptionInfo
          #"more than one slot"
          (sut/set! db "Tools" ["chisel" nil " chisel "] nil)))
    (expect [] (sut/all-sets db))))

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
    (sut/set! db "Tools" ["chisel" nil "plane"] "h")
    (sut/set! db "Wood" ["plank"] "j")
    (testing "rename succeeds and cascades"
      (expect :ok (sut/rename! db "Tools" "Workshop"))
      (expect
        {:name "Workshop" :shortcut "h" :keywords ["chisel" nil "plane"]}
        (sut/find-set db "Workshop"))
      (expect nil (sut/find-set db "Tools")))
    (testing "renaming to an existing name conflicts"
      (expect :conflict (sut/rename! db "Workshop" "Wood"))
      (expect
        {:name "Workshop" :shortcut "h" :keywords ["chisel" nil "plane"]}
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


(defn- legacy-migration-dir []
  (let [dir (io/file (str "target/legacy-migrations-" (java.util.UUID/randomUUID)))]
    (.mkdirs dir)
    (doseq [name ["20261211000000-create-schema.up.sql"
                  "20261218000000-create-keywording-sets.up.sql"
                  "20261211000000-create-schema.down.sql"
                  "20261218000000-create-keywording-sets.down.sql"]]
      (spit (io/file dir name) (slurp (io/resource (str "migrations/" name)))))
    dir))

(defn- delete-tree! [file]
  (when (.exists file)
    (doseq [child (.listFiles file)]
      (delete-tree! child))
    (.delete file)))

(deftest legacy-keywording-set-rows-migrate-to-positional-slots
  (let [file (java.io.File/createTempFile "image-lib-legacy-" ".db")
        path (.getAbsolutePath file)
        _    (.delete file)
        dir  (legacy-migration-dir)]
    (try
      (migratus/migrate {:db {:dbtype "sqlite" :dbname path}
                         :migration-dir (.getPath dir)
                         :store :database})
      (with-open [conn (jdbc/get-connection {:dbtype "sqlite" :dbname path})]
        (doseq [[name shortcut keywords]
                [["Tools" "h" ["saw" "chisel" "plane"]]
                 ["Wood" "j" ["beta" "alpha"]]
                 ["EmptySet" nil []]]]
          (jdbc/execute! conn ["insert into keywording_sets (name, shortcut) values (?, ?)"
                               name shortcut])
          (doseq [keyword keywords]
            (jdbc/execute! conn ["insert into keywording_set_keywords (set_name, keyword) values (?, ?)"
                                 name keyword]))))
      (migrate/migrate! {:dbtype "sqlite" :dbname path})
      (with-open [conn (jdbc/get-connection {:dbtype "sqlite" :dbname path})]
        (expect
          [{:name "EmptySet" :shortcut nil :keywords []}
           {:name "Tools" :shortcut "h" :keywords ["chisel" "plane" "saw"]}
           {:name "Wood" :shortcut "j" :keywords ["alpha" "beta"]}]
          (sut/all-sets conn))
        (expect
          [["Tools" 0 "chisel"]
           ["Tools" 1 "plane"]
           ["Tools" 2 "saw"]
           ["Wood" 0 "alpha"]
           ["Wood" 1 "beta"]]
          (mapv (juxt :keywording_set_keywords/set_name :keywording_set_keywords/slot :keywording_set_keywords/keyword)
                (jdbc/execute! conn ["select set_name, slot, keyword from keywording_set_keywords order by set_name, slot"]))))
      (finally
        (doseq [suffix ["" "-wal" "-shm"]]
          (.delete (io/file (str path suffix))))
        (delete-tree! dir)))))
