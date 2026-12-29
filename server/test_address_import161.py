import hashlib
import tempfile
import unittest
from datetime import date
from pathlib import Path
from address_import161 import ingest
from address_index160 import AddressIndex

class ImportTests(unittest.TestCase):
    def setUp(self):
        tmp=tempfile.TemporaryDirectory();self.addCleanup(tmp.cleanup)
        self.root=Path(tmp.name);self.csv=self.root/"fixture.csv";self.db=self.root/"db.sqlite"
        self.csv.write_text("city,street,house,locality_id,group\nТестове,Тестова,12-А,id1,GPV5.2\nТестове,Тестова,12,id1,GPV1.1\n",encoding="utf-8")
    def run_import(self,**kw):
        args=dict(region="kyiv-region",source="https://example.invalid/directory",verified="2020-01-01",expires="2020-02-01",sha256=hashlib.sha256(self.csv.read_bytes()).hexdigest(),minimum=2)
        args.update(kw);return ingest(self.csv,self.db,**args)
    def test_preview_apply_prefix(self):
        self.assertEqual(self.run_import()["unique_records"],2)
        self.assertFalse(self.db.exists())
        self.assertTrue(self.run_import(apply=True)["applied"])
        ix=AddressIndex(self.db)
        self.assertEqual(ix.streets("kyiv-region","Тестове","те",today=date(2020,1,15)),[{"street":"тестова","locality_id":"id1"}])
        self.assertEqual(ix.streets("kyiv-region","Тестове","те",today=date(2020,2,2)),[])
        self.assertEqual(ix.lookup("kyiv-region","Тестове","Тестова","12-А",today=date(2020,1,15))["group"],"GPV5.2")
    def test_reject(self):
        self.run_import(apply=True)
        with self.assertRaises(ValueError):self.run_import(sha256="0"*64,apply=True)
        with self.assertRaises(ValueError):self.run_import(minimum=3,apply=True)
        self.assertEqual(AddressIndex(self.db).coverage(today=date(2020,1,15))["kyiv-region"],2)
        self.csv.write_text("city,street,house,locality_id,group,owner\n",encoding="utf-8")
        with self.assertRaises(ValueError):self.run_import(apply=True)
