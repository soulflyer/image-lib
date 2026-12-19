CREATE TABLE keywording_sets (
  name     TEXT PRIMARY KEY,
  shortcut TEXT UNIQUE
);
--;;
CREATE TABLE keywording_set_keywords (
  set_name TEXT NOT NULL REFERENCES keywording_sets (name)
             ON DELETE CASCADE ON UPDATE CASCADE,
  keyword  TEXT NOT NULL,
  PRIMARY KEY (set_name, keyword)
);
--;;
CREATE INDEX keywording_set_keywords_keyword
  ON keywording_set_keywords (keyword, set_name);
