CREATE TABLE keywording_set_keywords_new (
  set_name TEXT NOT NULL REFERENCES keywording_sets (name)
             ON DELETE CASCADE ON UPDATE CASCADE,
  slot     INTEGER NOT NULL CHECK (slot >= 0),
  keyword  TEXT NOT NULL,
  PRIMARY KEY (set_name, slot),
  UNIQUE (set_name, keyword)
);
--;;
INSERT INTO keywording_set_keywords_new (set_name, slot, keyword)
SELECT set_name,
       ROW_NUMBER() OVER (PARTITION BY set_name ORDER BY keyword) - 1,
       keyword
FROM keywording_set_keywords;
--;;
DROP TABLE keywording_set_keywords;
--;;
ALTER TABLE keywording_set_keywords_new RENAME TO keywording_set_keywords;
--;;
CREATE INDEX keywording_set_keywords_keyword
  ON keywording_set_keywords (keyword, set_name);
