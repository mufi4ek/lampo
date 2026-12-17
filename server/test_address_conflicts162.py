import hashlib
import tempfile
import unittest
from pathlib import Path
from address_import161 import ingest

class ConflictTests(unittest.TestCase):
    def test_conflicting_snapshot(self):
        with tempfile.TemporaryDirectory() as tmp:
            p=Path(tmp)/"input.csv"; db=Path(tmp)/"target.sqlite"
            p.write_text("city,street,house,locality_id,group\nTest,Street,1,id1,GPV1.1\nTest,Street,1,id1,GPV2.1\n",encoding="utf-8")
            args=dict(region="kyiv-region",source="https://example.invalid/data",verified="2020-01-01",expires="2020-02-01",sha256=hashlib.sha256(p.read_bytes()).hexdigest(),minimum=2)
            self.assertEqual(ingest(p,db,**args)["conflicting_addresses"],1)
            with self.assertRaises(ValueError):ingest(p,db,apply=True,**args)
            self.assertFalse(db.exists())
            p.write_text(p.read_text().replace("id1,GPV2.1","id2,GPV2.1"),encoding="utf-8")
            args["sha256"]=hashlib.sha256(p.read_bytes()).hexdigest()
            self.assertEqual(ingest(p,db,**args)["conflicting_addresses"],0)
