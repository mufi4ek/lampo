import unittest
from datetime import datetime
from normalize import KYIV
from feeds import convert,FEEDS,constrain_groups

NOW=datetime(2026,12,7,12,0,tzinfo=KYIV)
DAY=str(int(NOW.replace(hour=0).timestamp()))
def raw(region):
    return {"regionId":FEEDS[region][1],"fact":{"update":"07.12.2026 11:21","data":{DAY:{"GPV1.1":{"1":"first","2":"no","3":"bad"}}}}}
class FeedTests(unittest.TestCase):
    def test_half_hours_preserved(self):
        d=convert("kyiv-region",raw("kyiv-region"),NOW)
        self.assertEqual(d["sourceKind"],"dtek-mirror")
        h=d["fact"]["data"][DAY]["GPV1.1"]
        self.assertEqual((h["1"],h["2"],h["3"],h["24"]),("first","no","s00","s00"))
    def test_wrong_region(self):
        r=raw("kyiv");r["regionId"]="dnipro"
        with self.assertRaises(ValueError):convert("kyiv",r,NOW)
    def test_failed(self):
        r=raw("kyiv");r["lastUpdateStatus"]={"ok":False}
        with self.assertRaises(ValueError):convert("kyiv",r,NOW)
    def test_old_day(self):
        r=raw("kyiv");r["fact"]["data"]={"0":r["fact"]["data"][DAY]}
        with self.assertRaises(ValueError):convert("kyiv",r,NOW)
    def test_chernivtsi(self):
        r={"region":"chernivtsi","updated":"2026-12-07T10:00:00+02:00","days":{"2026-12-07":{"1":"103"*16}}}
        h=convert("chernivtsi-oe",r,NOW)["fact"]["data"][DAY]["GPV1"]
        self.assertEqual((h["1"],h["2"]),("s12","s31"))
    def test_coverage(self):
        self.assertEqual(len(FEEDS),19)

    def test_fallback_filters_other_operator_and_old_group(self):
        d={"fact":{"data":{DAY:{"GPV1.1":{"1":"yes"},"GPV1.2":{"1":"no"},"GPV1001.1":{"1":"no"}}}}}
        self.assertEqual(set(constrain_groups(d,"dnipro",("1.1",))["fact"]["data"][DAY]),{"GPV1.1"})

    def test_emergency_without_today(self):
        r=raw("kyiv-region")
        r["fact"]["data"]={}
        r["attention"]={"text":"У Київській області застосовуються екстрені відключення. Стабілізаційні графіки не діють."}
        d=convert("kyiv-region",r,NOW)
        self.assertEqual(d["fact"]["data"],{})
        from reliability import suspension
        self.assertTrue(suspension(d))
        r["fact"]["update"]="05.12.2026 11:21"
        with self.assertRaises(ValueError):convert("kyiv-region",r,NOW)
        r["fact"]["update"]="07.12.2026 11:21"
        r["attention"]={"text":"У разі аварійних відключень графіки можуть не діяти."}
        with self.assertRaises(ValueError):convert("kyiv-region",r,NOW)
    def test_suspended_plan_is_not_served(self):
        r=raw("kyiv-region")
        r["attention"]={"text":"Екстрені відключення. Графіки не діють."}
        self.assertEqual(convert("kyiv-region",r,NOW)["fact"]["data"],{})
