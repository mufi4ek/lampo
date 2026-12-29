import unittest
from tempfile import TemporaryDirectory
from datetime import datetime,timedelta
from normalize import KYIV,STAMP
from emergency_notice import publish,effective

NOW=datetime(2026,12,30,12,0,tzinfo=KYIV)
TEXT="Екстрені відключення. Стабілізаційні графіки не діють."
class EmergencyNoticeTests(unittest.TestCase):
    def test_region_and_expiry(self):
        with TemporaryDirectory() as root:
            publish(root,"kyiv-region",TEXT,2,NOW)
            d=effective(root,"kyiv-region",None,NOW)
            self.assertTrue(d["scheduleSuspended"])
            self.assertEqual(d["fact"]["data"],{})
            self.assertIsNone(effective(root,"kyiv",None,NOW))
            self.assertFalse(effective(root,"kyiv-region",None,NOW+timedelta(hours=3))["lastUpdateStatus"]["ok"])
    def test_fresh_publication_supersedes(self):
        with TemporaryDirectory() as root:
            publish(root,"kyiv-region",TEXT,2,NOW)
            now=NOW+timedelta(minutes=10)
            normal={"fact":{"update":now.strftime(STAMP),"data":{str(int(now.replace(hour=0,minute=0).timestamp())):{"GPV1.1":{"1":"yes"}}}},"lastUpdateStatus":{"ok":True}}
            self.assertIsNone(effective(root,"kyiv-region",normal,now))
            normal["fact"]["update"]=(NOW-timedelta(minutes=1)).strftime(STAMP)
            self.assertIsNotNone(effective(root,"kyiv-region",normal,now))
    def test_reject_guess(self):
        with TemporaryDirectory() as root:
            for text in ("Графік недоступний","Можливі екстрені відключення, графіки можуть не діяти."):
                with self.assertRaises(ValueError):publish(root,"kyiv-region",text,2,NOW)
