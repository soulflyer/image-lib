CREATE TABLE keywording_set_keywords_old (
  set_name TEXT NOT NULL REFERENCES keywording_sets (name)
             ON DELETE CASCADE ON UPDATE CASCADE,
  keyword  TEXT NOT NULL,
  PRIMARY KEY (set_name, keyword)
);
--;;
INSERT INTO keywording_set_keywords_old (set_name, keyword)
SELECT set_name, keyword
FROM keywording_set_keywords
ORDER BY set_name, slot;
--;;
DROP TABLE keywording_set_keywords;
--;;
ALTER TABLE keywording_set_keywords_old RENAME TO keywording_set_keywords;
--;;
CREATE INDEX keywording_set_keywords_keyword
  ON keywording_set_keywords (keyword, set_name);
