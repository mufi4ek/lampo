import tempfile
import unittest
from pathlib import Path
from datetime import date
from address_index160 import AddressIndex

class FreshnessTests(unittest.TestCase):
    def test_freshness_and_rollback(self):
        with tempfile.TemporaryDirectory() as tmp:
            ix=AddressIndex(Path(tmp)/"db.sqlite");ix.initialize()
            row=dict(city="Test",street="Street",house="1",locality_id="id1",group="GPV1.1")
            def load(start,end):
                ix.replace_region("kyiv-region",[row],source="https://example.invalid/data",verified=start,expires=end)
            load("2020-01-10","2020-02-01")
            with self.assertRaises(ValueError):load("2020-01-09","2020-02-02")
            self.assertEqual(ix.freshness(today=date(2020,1,26))["kyiv-region"],dict(total=1,expired=0,expiring_7d=1,active=1,verified="2020-01-10"))
            self.assertEqual(ix.freshness(today=date(2020,2,2))["kyiv-region"]["expired"],1)
            self.assertEqual(ix.freshness(today=date(2020,2,2))["kyiv-region"]["active"],0)
            self.assertEqual(ix.freshness(today=date(2020,1,26))["kyiv"]["total"],0)
            load("2020-01-11","2020-02-02")
