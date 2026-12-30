import unittest
import json
import tempfile
from datetime import datetime,timedelta
from pathlib import Path
from urllib.robotparser import RobotFileParser
from normalize import KYIV,STAMP
from data_engine import *
from regional_cache import RegionalCache

NOW=datetime(2026,12,30,0,30,tzinfo=KYIV)
DAY=day_key(NOW.date())
TOMORROW=day_key(NOW.date()+timedelta(days=1))
GROUPS=("5.1","5.2")
def dtek(days):return '<script>DisconSchedule.fact = '+json.dumps({"update":NOW.strftime(STAMP),"data":days})+';</script>'
def row(v="yes"):return {str(h):v for h in range(1,25)}
class EngineTests(unittest.TestCase):
    def test_kyiv_region_two_days(self):
        data=parse_dtek("kyiv-region",dtek({DAY:{"GPV5.1":row("first")},TOMORROW:{"GPV5.2":row("second")}}),GROUPS,NOW)
        self.assertEqual(data["fact"]["data"][DAY]["GPV5.1"]["1"],"s21")
        self.assertEqual(data["fact"]["data"][TOMORROW]["GPV5.2"]["1"],"s12")
        self.assertEqual(data["sourceOrigin"],"official")
    def test_yesterday_never_today(self):
        with self.assertRaises(SourceRejected):parse_dtek("kyiv-region",dtek({day_key(NOW.date()-timedelta(days=1)):{"GPV5.1":row()}}),GROUPS,NOW)
    def test_cek_isolated(self):
        data=parse_dtek("cek",dtek({DAY:{"GPV5.1":row("yes"),"GPV1005.1":row("no")}}),GROUPS,NOW)
        self.assertEqual(data["fact"]["data"][DAY]["GPV5.1"]["1"],"s22")
    def test_no_yasno_registry_fallback(self):
        from types import SimpleNamespace
        for region in ("kyiv","kyiv-region","dnipro","cek","odesa","future"):
            self.assertTrue(all(key=="engine:dtek" and "yasno" not in url for key,_,url in sources(region)))
            self.assertFalse(regional_provider(SimpleNamespace(name="YASNO test",official=True),region))
            self.assertFalse(regional_provider(SimpleNamespace(name="Other",hosts={"app.yasno.ua"},official=True),region))
        self.assertTrue(regional_provider(SimpleNamespace(name="Oblenergo",official=True),"future"))
    def test_legacy_yasno_cache_hidden_not_deleted(self):
        data=parse_dtek("kyiv-region",dtek({DAY:{"GPV5.1":row()}}),GROUPS,NOW)
        data["source"]="ДТЕК · YASNO 25/902"
        with tempfile.TemporaryDirectory() as tmp:
            path=Path(tmp,"kyiv-region.json")
            path.write_text(json.dumps(data))
            cache=RegionalCache(tmp)
            self.assertIsNone(cache.read("kyiv-region"))
            self.assertIsNone(cache.wire("kyiv-region"))
            self.assertTrue(path.exists())
        self.assertEqual(rank_candidates([data],GROUPS,NOW,None),[])
    def test_unknown_dtek_slots_not_claimed_on(self):
        data=parse_dtek("kyiv-region",dtek({DAY:{"GPV5.1":{"1":"no","2":"unexpected"}}}),GROUPS,NOW)
        self.assertEqual(data["fact"]["data"][DAY]["GPV5.1"]["1"],"s22")
        self.assertEqual(data["fact"]["data"][DAY]["GPV5.1"]["2"],"s00")
    def test_preserve_known_and_prefer_official(self):
        complete=parse_dtek("kyiv-region",dtek({DAY:{f"GPV{g}":row() for g in GROUPS}}),GROUPS,NOW)
        partial=parse_dtek("kyiv-region",dtek({DAY:{"GPV5.1":row()}}),GROUPS,NOW)
        mirror={**complete,"sourceKind":"dtek-mirror","sourceOrigin":"third-party-mirror"}
        self.assertEqual(rank_candidates([partial,mirror,complete],GROUPS,NOW,None)[0],complete)
        self.assertEqual(rank_candidates([partial],GROUPS,NOW,complete),[])
        self.assertEqual(rank_candidates([partial,mirror],GROUPS,NOW,None)[0],mirror)
    def test_beta9_wire_only_legacy_enum(self):
        data=parse_dtek("kyiv-region",dtek({DAY:{"GPV5.1":row()}}),GROUPS,NOW)
        with tempfile.TemporaryDirectory() as tmp:
            Path(tmp,"kyiv-region.json").write_text(json.dumps(data))
            cache=RegionalCache(tmp)
            self.assertEqual(cache.read("kyiv-region")["sourceKind"],"operator")
            wire=json.loads(cache.wire("kyiv-region")[0])
            self.assertEqual(wire["sourceKind"],"dtek-mirror")
            self.assertEqual(wire["sourceOrigin"],"official")
    def test_unverified_mirror_suspension_does_not_override_official(self):
        official=parse_dtek("kyiv-region",dtek({DAY:{f"GPV{g}":row() for g in GROUPS}}),GROUPS,NOW)
        mirror={**official,"sourceKind":"dtek-mirror","sourceOrigin":"third-party-mirror",
                "attention":{"text":"Екстрені відключення. Графіки не діють."}}
        self.assertEqual(rank_candidates([mirror,official],GROUPS,NOW,None)[0],official)

    def test_public_endpoints(self):
        self.assertEqual(sources("kyiv-region")[0][0],"engine:dtek")
        self.assertEqual(sources("kyiv")[0][0],"engine:dtek")
        self.assertFalse(sources("crimea"))
class RobotsTests(unittest.IsolatedAsyncioTestCase):
    async def test_removed_source_rejected_before_network(self):
        from unittest.mock import patch,AsyncMock
        with patch("data_engine.read_bounded",AsyncMock()) as request:
            with self.assertRaises(SourceRejected):
                await fetch(None,"kyiv","engine:yasno","https://app.yasno.ua/",GROUPS,NOW)
            request.assert_not_awaited()

    async def test_policy_denial_and_unavailable(self):
        from unittest.mock import patch,AsyncMock
        url=sources("kyiv-region")[0][2]
        ROBOTS.clear()
        with patch("data_engine.read_bounded",AsyncMock(return_value="User-agent: *\nDisallow: /ua/shutdowns")):
            self.assertFalse(await permitted(None,url))
        ROBOTS.clear()
        with patch("data_engine.read_bounded",AsyncMock(return_value="<html>blocked</html>")):
            self.assertFalse(await permitted(None,url))
        ROBOTS.clear()
        with patch("data_engine.read_bounded",AsyncMock(return_value="User-agent: *\nDisallow:")):
            self.assertTrue(await permitted(None,url))
        ROBOTS.clear()
