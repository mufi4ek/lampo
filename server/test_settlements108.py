import tempfile
import sqlite3
import unittest
from pathlib import Path
from settlements108 import Settlements,norm,ukrainian_names
import zipfile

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

 def test_explicit_language_and_preferred_name(self):
  with tempfile.TemporaryDirectory() as folder:
   archive=Path(folder)/"UA.zip"
   with zipfile.ZipFile(archive,"w") as z:
    z.writestr("UA.txt","\n".join([
     "1\t42\tru\tОбухов\t1\t\t\t\t\t",
     "2\t42\tuk\tОбухів\t1\t\t\t\t\t",
     "3\t42\tuk\tСтара назва\t1\t\t\t1\t\t",
     "4\t43\tru\tКиев\t1\t\t\t\t\t",
     "5\t42\tuk\tІнша назва\t\t\t\t\t\t"]))
   self.assertEqual(ukrainian_names(archive,{42,43}),{42:"Обухів"})

 def test_exact_region_and_ambiguity(self):
  with tempfile.TemporaryDirectory() as folder:
   path=Path(folder)/"catalog.db"
   with sqlite3.connect(path) as db:
    db.executescript("CREATE TABLE places(id INTEGER PRIMARY KEY,name TEXT,area TEXT,district TEXT,lat REAL,lon REAL,pop INTEGER);CREATE TABLE names(name TEXT,id INTEGER);")
    db.executemany("INSERT INTO places VALUES(?,?,?,?,?,?,?)",[(1,"Тестове","Київська область","1",50,30,100),(2,"Тестове","Одеська область","2",46,30,100),(3,"","Київська область","3",50,31,100)])
    db.executemany("INSERT INTO names VALUES(?,?)",[(norm("Тестове"),1),(norm("Тестове"),2),(norm("Інше"),3)])
   c=Settlements(path)
   self.assertEqual(c.resolve("Тестове","Київська область")["id"],"gn-1")
   self.assertIsNone(c.resolve("Тестове",""))
   self.assertIsNone(c.resolve("Інше","Київська область"))
   self.assertEqual(c.coverage(),{"total":3,"ukrainian":2})
   with sqlite3.connect(path) as db:
    db.execute("INSERT INTO places VALUES(4,'Тестове','Київська область','4',50,32,100)")
    db.execute("INSERT INTO names VALUES(?,4)",(norm("Тестове"),))
   self.assertIsNone(c.resolve("Тестове","Київська область"))
