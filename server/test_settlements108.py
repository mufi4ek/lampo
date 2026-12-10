import tempfile
import sqlite3
import unittest
from pathlib import Path
from settlements108 import Settlements,norm

class SettlementTests(unittest.TestCase):
 def test_search_and_id(self):
  with tempfile.TemporaryDirectory() as folder:
   path=Path(folder)/"catalog.db"
   with sqlite3.connect(path) as db:
    db.executescript("CREATE TABLE places(id INTEGER PRIMARY KEY,name TEXT,area TEXT,district TEXT,lat REAL,lon REAL,pop INTEGER);CREATE TABLE names(name TEXT,id INTEGER);")
    db.execute("INSERT INTO places VALUES(1,'Тестове','Тестова область','1',50.1,30.1,100)")
    db.execute("INSERT INTO names VALUES(?,1)",(norm("Тестове"),))
   c=Settlements(path)
   self.assertEqual(c.search("тест")[0]["id"],"gn-1")
   self.assertTrue(c.search("ТЕСТОВЕ")[0]["exact"])
   self.assertEqual(c.get("gn-1"),("Тестове",50.1,30.1))
   self.assertIsNone(c.get("gn-1/../../"))
   self.assertEqual(c.search(""),[])
