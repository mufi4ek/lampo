import base64
import tempfile
import unittest
from pathlib import Path
from operator_monitor import Monitor, REGION, authorized, error_code, page

class OperatorMonitorTest(unittest.TestCase):
    def test_persistence_and_fallback(self):
        with tempfile.TemporaryDirectory() as d:
            path=Path(d)/"monitor.db"
            config=[("r","<Operator>",True,300,[("mirror","Mirror"),("operator:0","Official")])]
            m=Monitor(path)
            m.start("r",REGION,100)
            m.start("r","mirror",101)
            m.finish("r","mirror",False,"timeout",now=120)
            m.start("r","operator:0",121)
            m.finish("r","operator:0",True,publication=90,now=130)
            m.finish("r",REGION,True,publication=90,now=131)
            row=m.snapshot(config,140)["operators"][0]
            self.assertEqual(row["status"],"ok")
            self.assertEqual(row["lastSuccess"],131)
            self.assertEqual(row["sources"][0]["status"],"error")
            self.assertEqual(row["sources"][0]["durationSeconds"],19)
            self.assertEqual(row["sources"][1]["lastSuccess"],130)
            self.assertIn("&lt;Operator&gt;",page(m.snapshot(config,140)))
            self.assertNotIn("<Operator>",page(m.snapshot(config,140)))
            m.close()
            m=Monitor(path)
            self.assertEqual(m.snapshot(config,150)["operators"][0]["lastSuccess"],131)
            self.assertEqual(m.snapshot(config,2000)["operators"][0]["status"],"stale")
            m.start("r",REGION,2001)
            m.close()
            m=Monitor(path)
            self.assertEqual(m.snapshot(config,2002)["operators"][0]["status"],"interrupted")
            m.finish("r",REGION,False,"no_usable_source",now=2003)
            self.assertEqual(m.snapshot(config,2003)["operators"][0]["lastSuccess"],131)
            m.close()
    def test_auth(self):
        secret="a"*40
        self.assertFalse(authorized("Bearer "+secret,""))
        self.assertFalse(authorized("Bearer "+"b"*40,secret))
        self.assertTrue(authorized("Bearer "+secret,secret))
        basic=lambda s:"Basic "+base64.b64encode(s.encode()).decode()
        self.assertTrue(authorized(basic("admin:"+secret),secret))
        self.assertFalse(authorized(basic("user:"+secret),secret))
        self.assertFalse(authorized("Basic !!!",secret))
        self.assertEqual(error_code(ValueError("secret URL")),"invalid_response")
    def test_disabled_and_unknown(self):
        m=Monitor(":memory:")
        rows=m.snapshot([("a","A",False,300,[]),("b","B",True,300,[])],100)["operators"]
        self.assertEqual([r["status"] for r in rows],["disabled","never"])
        m.close()

if __name__=="__main__":unittest.main()
