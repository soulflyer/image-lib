(ns image-lib.projects
  (:require [image-lib.helper :refer [image-path project-name]]
            [image-lib.images :refer [all-image-paths images]]))

(defn project-images
  "Deprecated. Use image-lib.images/images instead. Returns all the images from a given project"
  [db image-collection year month project]
  (images db image-collection year month project))

(defn project-paths
  "returns paths of all images in a given project"
  [db image-collection year month project]
  (sort (map image-path (project-images db image-collection year month project))))

(defn all-projects
  "returns a list of all the projects in yyyy/mm/project-name form"
  [db image-collection]
  (sort (set (map project-name (all-image-paths db image-collection)))))
