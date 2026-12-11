(defproject image-lib "0.2.6"
  :description "A collection of functions to retrieve data about images and keywords from a SQLite database"
  :url "http://github.com/soulflyer/image-lib"
  :license {:name "Eclipse Public License"
            :url "http://www.eclipse.org/legal/epl-v10.html"}
  :dependencies [[com.github.seancorfield/next.jdbc "1.4.72"]
                 [migratus "1.6.9"]
                 [org.clojure/clojure "1.11.1"]
                 [org.xerial/sqlite-jdbc "3.49.1.0"]]
  :profiles {:dev {:dependencies [[com.novemberain/monger "3.5.0"]
                                  [expectations/clojure-test "1.1.1"]]
                   :source-paths ["dev"]
                   :plugins [[autodoc/lein-autodoc "1.1.1"]
                             [lein-codox "0.10.8"]]
                   :codox {:output-path  "docs/new"
                           :themes [:default :imagelib]}}})
