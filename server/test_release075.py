import tempfile
import unittest
from pathlib import Path
from shares import Shares
from reports import Reports
from usage import Usage

class ReleaseTests(unittest.TestCase):
    def setUp(self):
        self.temp=tempfile.TemporaryDirectory()
        self.path=Path(self.temp.name)
    def tearDown(self):
        self.temp.cleanup()
    def test_share_lifecycle(self):
        s=Shares(self.path/"shares.db")
        data=[{"region":"kyiv-region","group":"GPV5.2","address":"Test address","name":"Test","ignored":"secret"}]
        result=s.create(data,lambda r,g:True,100)
        self.assertEqual(len(result["token"]),43)
        self.assertNotEqual(result["token"],result["revoke"])
        rows=s.get(result["token"],101)["entries"]
        self.assertNotIn("ignored",rows[0])
        self.assertFalse(s.revoke(result["token"],"A"*43,102))
        self.assertTrue(s.revoke(result["token"],result["revoke"],102))
        self.assertIsNone(s.get(result["token"],103))
        new=s.create(data,lambda r,g:True,100)
        self.assertIsNone(s.get(new["token"],100+7*86400))
    def test_share_expiry_options(self):
        s=Shares(self.path/"shares.db")
        data=[{"region":"kyiv-region","group":"GPV5.2"}]
        for days in (1,7,30):
            result=s.create(data,lambda r,g:True,100,ttl_days=days)
            self.assertIsNotNone(s.get(result["token"],100+days*86400-1))
            self.assertIsNone(s.get(result["token"],100+days*86400))
        result=s.create(data,lambda r,g:True,100,ttl_days=0)
        self.assertIsNotNone(s.get(result["token"],100+365*86400))
        self.assertTrue(s.revoke(result["token"],result["revoke"],101))
        for value in (-1,2,True,"7"):
            with self.assertRaises(ValueError):s.create(data,lambda r,g:True,100,ttl_days=value)
    def test_share_invalid(self):
        s=Shares(self.path/"shares.db")
        for data in ([],[{}],[{"region":"bad","group":"GPV5.2"}]):
            with self.assertRaises(ValueError):s.create(data,lambda r,g:False,100)
    def test_usage_dedup_withdrawal(self):
        u=Usage(self.path/"usage.db")
        u.record("a"*32,"0.7.5",100000)
        u.record("a"*32,"0.7.5",100001)
        u.record("b"*32,"0.7.5",100002)
        stats=u.stats(100003)
        self.assertEqual(stats["online"],2)
        self.assertEqual(stats["daily"],2)
        self.assertEqual(stats["days"][0]["new"],2)
        u.record("a"*32,"0.7.5",190000)
        self.assertEqual(u.stats(190001)["days"][0]["returning"],1)
        u.remove("a"*32)
        self.assertEqual(u.stats(190001)["retained"],1)
        self.assertEqual(u.stats(100000+91*86400)["retained"],0)
    def test_report_interval_and_clear(self):
        r=Reports(self.path/"reports.db")
        for t in ("a","b","c"):r.record("kyiv-region","GPV5.2",t*32,"on",100,epoch="A")
        self.assertEqual(r.counts("kyiv-region","GPV5.2",101,epoch="A")["on"],3)
        self.assertEqual(r.counts("kyiv-region","GPV5.2",101,epoch="A",token="a"*32)["myState"],"on")
        self.assertEqual(r.counts("kyiv-region","GPV5.2",101,epoch="A",token="d"*32)["myState"],"")
        self.assertEqual(r.counts("kyiv-region","GPV5.2",101,epoch="A")["myState"],"")
        self.assertFalse(r.clear("kyiv-region","GPV5.2","a"*32,101,epoch="A")["enough"])
        self.assertFalse(r.counts("kyiv-region","GPV5.2",102,epoch="B")["enough"])
if __name__=="__main__":
    unittest.main()
