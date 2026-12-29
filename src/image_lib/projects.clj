(ns image-lib.projects
  (:require [image-lib.db     :as d]
            [image-lib.helper :refer [image-path project-name]]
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

(defn project-keyword-counts
  "Returns image and keyworded-image counts for every project.

  Each image is counted once regardless of how many keywords it has."
  [db _image-collection]
  (d/query db
           "select i.year,
                   i.month,
                   i.project,
                   count(*) as total,
                   sum(case when exists (
                         select 1
                         from image_keywords ik
                         where ik.image_id = i.id
                       ) then 1 else 0 end) as keyworded
            from images i
            group by i.year, i.month, i.project
            order by i.year, i.month, i.project"
           []))
