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
    def test_house_threshold(self):
        import time
        r=Reports(Path(self.tmp.name)/"house.sqlite",threshold=5)
        now=int(time.time())
        for token in ("a","b","c","d"):
            self.assertIsNone(r.record("private","GPV1",token*32,"on",now)["on"])
        result=r.record("private","GPV1","e"*32,"on",now)
        self.assertEqual(result["trust"],"high")
        self.assertEqual(result["myUpdated"],now)
        self.assertFalse(r.counts("other","GPV1",now)["enough"])
    def test_trust_clock_and_epoch(self):
        for token in ("a","b","c","d","e"):
            self.r.record("region","GPV1",token*32,"on",1000,epoch="first")
        result=self.r.counts("region","GPV1",1100,epoch="first",token="a"*32)
        self.assertEqual(result["trust"],"high")
        self.assertEqual(result["myUpdated"],1000)
        self.assertEqual(self.r.counts("region","GPV1",1700,epoch="first")["trust"],"medium")
        self.assertFalse(self.r.counts("region","GPV1",1701,epoch="second")["enough"])
    def test_private_room_clear(self):
        r=Reports(Path(self.tmp.name)/"room.sqlite",threshold=5)
        for token in ("a","b","c","d","e"):
            r.record("room","GPV1",token*32,"off",1000)
        result=r.clear("room","GPV1","a"*32,1001)
        self.assertFalse(result["enough"])
        self.assertIsNone(result["off"])
        self.assertEqual(result["myState"],"")
    def test_invalid(self):
        with self.assertRaises(ValueError):
            self.r.record("kyiv-region","GPV5.2","bad","on",100)

if __name__=="__main__":
    unittest.main()


class VoteHistory126Tests(unittest.TestCase):
 def test_aggregate_only(self):
  import tempfile
  from pathlib import Path
  with tempfile.TemporaryDirectory() as tmp:
   r=Reports(Path(tmp)/"history.db",public_counts=True)
   for i in range(3):r.record("kyiv","GPV1",format(i,"032x"),"on" if i<2 else "off",now=10000)
   self.assertEqual(r.counts("kyiv","GPV1",now=10001)["history"],[])
   rows=r.counts("kyiv","GPV1",now=10800)["history"]
   self.assertEqual(rows,[{"from":9900,"to":10800,"on":2,"off":1}])
   self.assertEqual(r.counts("kyiv","GPV2",now=10800)["history"],[])
