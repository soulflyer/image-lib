(ns image-lib.config
  "Legacy collection names.

  They are kept so existing callers can still pass them to image-lib
  functions; the SQLite implementation ignores them.")

(def database "photos")
(def keyword-collection "keywords")
(def preference-collection "preferences")
(def image-collection "images")
