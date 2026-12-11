(ns image-lib.write
  (:require [image-lib.db :as d]))

(def ^:private core-fields
  {"Rating"           "rating"
   "Object-Name"      "object_name"
   "Caption-Abstract" "caption"})

(defn write-to-photo
  "Write an iptc field to a photo in the images-table"
  [db _ photoid field value]
  (let [field (name field)]
    (if-let [column (get core-fields field)]
      (d/execute! db
                  (str "update images set " column " = ? where id = ?")
                  [(if (= column "rating") (d/parse-rating value) value) photoid])
      (d/execute! db
                  "insert into image_metadata (image_id, field, value) values (?, ?, ?)
                   on conflict (image_id, field) do update set value = excluded.value"
                  [photoid field (some-> value str)]))))

(defn write-rating
  "Write the :Rating field of a photo"
  [db image-collection photoid value]
  (write-to-photo db image-collection photoid :Rating value))

(defn write-title
  "Deprecated: use write-to-photo instead. Writes a string to the :Object-Name field of a photo entry in the db"
  [db image-collection photoid value]
  (write-to-photo db image-collection photoid :Object-Name value))

(defn write-caption
  "Deprecated: use write-to-photo instead. Writes a string to the :Caption field of a photo entry in the db"
  [db image-collection photoid value]
  (write-to-photo db image-collection photoid :Caption-Abstract value))
