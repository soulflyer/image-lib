CREATE TABLE images (
  id          TEXT PRIMARY KEY,
  year        TEXT,
  month       TEXT,
  project     TEXT,
  version     TEXT,
  rating      REAL,
  object_name TEXT,
  caption     TEXT
);
--;;
CREATE INDEX images_year_month_project ON images (year, month, project);
--;;
CREATE TABLE image_keywords (
  image_id TEXT NOT NULL REFERENCES images (id) ON DELETE CASCADE,
  keyword  TEXT NOT NULL,
  PRIMARY KEY (image_id, keyword)
);
--;;
CREATE INDEX image_keywords_keyword ON image_keywords (keyword, image_id);
--;;
CREATE TABLE keywords (
  name   TEXT PRIMARY KEY,
  sample TEXT
);
--;;
CREATE TABLE keyword_parents (
  parent TEXT NOT NULL REFERENCES keywords (name) ON DELETE CASCADE,
  child  TEXT NOT NULL REFERENCES keywords (name) ON DELETE CASCADE,
  PRIMARY KEY (parent, child)
);
--;;
CREATE INDEX keyword_parents_child ON keyword_parents (child, parent);
--;;
CREATE TABLE image_metadata (
  image_id TEXT NOT NULL REFERENCES images (id) ON DELETE CASCADE,
  field    TEXT NOT NULL,
  value    TEXT,
  PRIMARY KEY (image_id, field)
);
--;;
CREATE INDEX image_metadata_field_value ON image_metadata (field, value);
--;;
CREATE TABLE preferences (
  name TEXT PRIMARY KEY,
  path TEXT
);
