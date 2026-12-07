import tempfile
import unittest
from pathlib import Path
from reports import Reports,WINDOW

class ReportsTests(unittest.TestCase):
    def setUp(self):
        self.tmp=tempfile.TemporaryDirectory()
        self.r=Reports(Path(self.tmp.name)/"votes.sqlite")
    def tearDown(self):
        self.tmp.cleanup()
    def test_dedup_and_change(self):
        for token in ("a","b","c"):
            self.r.record("kyiv-region","GPV5.2",token*32,"on",100)
        result=self.r.record("kyiv-region","GPV5.2","a"*32,"off",101)
        self.assertEqual((result["on"],result["off"]),(2,1))
    def test_expiry_and_privacy(self):
        for token in ("a","b","c"):
            self.r.record("kyiv-region","GPV5.2",token*32,"on",100)
        self.assertFalse(self.r.counts("kyiv-region","GPV5.2",100+WINDOW)["enough"])
        self.assertIsNone(self.r.record("kyiv-region","GPV5.2","d"*32,"on",100+WINDOW)["on"])
    def test_group_isolation(self):
        for token in ("a","b","c"):
            self.r.record("kyiv-region","GPV5.2",token*32,"on",100)
        self.assertFalse(self.r.counts("kyiv-region","GPV5.1",100)["enough"])
    def test_invalid(self):
        with self.assertRaises(ValueError):
            self.r.record("kyiv-region","GPV5.2","bad","on",100)

if __name__=="__main__":
    unittest.main()
