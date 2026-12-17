import tempfile
import unittest
from datetime import date
from pathlib import Path
from address_index160 import AddressIndex

class IndexTests(unittest.TestCase):
    def setUp(self):
        self.tmp=tempfile.TemporaryDirectory();self.addCleanup(self.tmp.cleanup)
        self.index=AddressIndex(Path(self.tmp.name)/"addresses.sqlite")
        self.index.initialize()
        self.row=dict(city="Тестове",street="вулиця Тестова",house="12-А",locality_id="test-1",group="GPV5.2")
    def load(self,rows,region="kyiv-region"):
        self.index.replace_region(region,rows,source="https://example.invalid/reviewed",verified="2020-01-01",expires="2020-02-01")
    def find(self,**kw):
        return self.index.lookup(kw.pop("region","kyiv-region"),kw.pop("city","Тестове"),kw.pop("street","вулиця Тестова"),kw.pop("house","12-А"),today=kw.pop("today",date(2020,1,15)),**kw)
    def test_exact_and_expiry(self):
        self.load([self.row])
        self.assertEqual(self.find(city=" ТЕСТОВЕ ")["group"],"GPV5.2")
        self.assertEqual(self.find(house="12А")["status"],"unknown")
        self.assertEqual(self.find(street="провулок Тестова")["status"],"unknown")
        self.assertEqual(self.find(today=date(2020,2,2))["status"],"unknown")
        self.assertEqual(self.find(region="kyiv")["status"],"unknown")
    def test_ambiguity(self):
        self.load([self.row,dict(self.row,locality_id="test-2")])
        self.assertEqual(self.find()["status"],"ambiguous")
        self.assertEqual(self.find(locality_id="test-1")["status"],"matched")
        self.load([self.row,dict(self.row,group="GPV1.1")])
        self.assertEqual(self.find()["status"],"ambiguous")
    def test_atomic_and_coverage(self):
        self.load([self.row])
        with self.assertRaises(ValueError):self.load([dict(self.row,group="invalid")])
        with self.assertRaises(ValueError):self.load([])
        self.assertEqual(self.find()["status"],"matched")
        cov=self.index.coverage(today=date(2020,1,15))
        self.assertEqual(len(cov),28);self.assertEqual(sum(cov.values()),1)
