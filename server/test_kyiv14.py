"""Kyiv refresh isolation, coherent snapshot recovery and rate-limit regression."""
import asyncio
import unittest
from unittest.mock import AsyncMock,Mock,patch
from test_kyiv13 import NOW,REGIONS,INDEX,CACHE,index,group_data,plan
from kyiv13 import fetch,read_public,BACKOFF
from data_engine import SourceRejected
from collector_policy14 import official_budget,CollectorLanes
from operational_events import barrier
from test_operational07 import event
from datetime import timedelta

REGION="kyiv-region"
NEW=NOW.isoformat()

class SnapshotTests(unittest.IsolatedAsyncioTestCase):
    def setUp(self): CACHE.clear()
    def tearDown(self): CACHE.clear()
    async def test_mid_read_group_version_change_retries(self):
        indexes=0
        async def read(s,url):
            nonlocal indexes
            if url==INDEX:
                indexes+=1
                raw=index(REGION)
                if indexes>=2:
                    for row in raw["groups"]:row["updated_at"]=NEW
                return raw
            raw=group_data(REGION,url.rsplit("/",1)[1][:-5])
            raw["updated_at"]=NEW
            return raw
        with patch("kyiv13.read_public",new=AsyncMock(side_effect=read)):
            data=await fetch(None,REGION,NOW)
            self.assertEqual(data["regionId"],REGION)
            self.assertEqual(indexes,3)
    async def test_index_changes_after_group_download(self):
        indexes=0
        async def read(s,url):
            nonlocal indexes
            if url==INDEX:
                indexes+=1
                raw=index(REGION)
                if indexes>1:
                    for row in raw["groups"]:row["updated_at"]=NEW
                return raw
            raw=group_data(REGION,url.rsplit("/",1)[1][:-5])
            if indexes>1:raw["updated_at"]=NEW
            return raw
        with patch("kyiv13.read_public",new=AsyncMock(side_effect=read)):
            await fetch(None,REGION,NOW)
            self.assertEqual(indexes,4)
    async def test_race_retry_is_bounded(self):
        async def read(s,url):
            if url==INDEX:return index(REGION)
            raw=group_data(REGION,url.rsplit("/",1)[1][:-5]);raw["updated_at"]=NEW
            return raw
        with patch("kyiv13.read_public",new=AsyncMock(side_effect=read)) as mock:
            with self.assertRaisesRegex(SourceRejected,"svitlobot_snapshot_changed"):await fetch(None,REGION,NOW)
            self.assertEqual(sum(c.args[1]==INDEX for c in mock.await_args_list),2)
    async def test_denials_are_not_retried(self):
        with patch("kyiv13.read_public",new=AsyncMock(side_effect=SourceRejected("http_429",120))) as mock:
            with self.assertRaisesRegex(SourceRejected,"http_429"):await fetch(None,REGION,NOW)
            mock.assert_awaited_once()
    async def test_rate_limit_blocks_further_requests(self):
        session=Mock()
        cm=session.get.return_value
        cm.__aenter__=AsyncMock(return_value=Mock(status=429,headers={"Retry-After":"120"}))
        cm.__aexit__=AsyncMock(return_value=False)
        with self.assertRaisesRegex(SourceRejected,"http_429"):await read_public(session,INDEX)
        self.assertGreaterEqual(BACKOFF[asyncio.get_running_loop()]-asyncio.get_running_loop().time(),119)
        with self.assertRaisesRegex(SourceRejected,"svitlobot_backoff"):await read_public(session,INDEX)
        session.get.assert_called_once()

class CollectorTests(unittest.IsolatedAsyncioTestCase):
    async def test_kyiv_lane_not_starved_by_other_regions(self):
        lanes=CollectorLanes()
        async with lanes.gate_for("lviv"):
            async with lanes.gate_for("odesa"):
                self.assertTrue(lanes.gate_for("kharkiv").locked())
                self.assertIs(lanes.gate_for("kyiv"),lanes.gate_for("kyiv-region"))
                await asyncio.wait_for(lanes.gate_for("kyiv").acquire(),0.1)
                self.assertTrue(lanes.gate_for("kyiv-region").locked())
                lanes.gate_for("kyiv").release()
    async def test_reserve(self):
        for r in ("kyiv","kyiv-region"):
            self.assertEqual(official_budget(r,105,25),25)
            self.assertEqual(official_budget(r,48,20),3)
            self.assertEqual(official_budget(r,45,20),0)
        self.assertEqual(official_budget("lviv",50,20),45)
    async def test_new_mirror_cannot_clear_unknown_emergency_scope(self):
        data=plan(REGION)
        e=event("uncertain",NOW-timedelta(hours=2))
        self.assertEqual(barrier(e,data),"official_scope_uncertain")
        self.assertEqual(barrier(event("restored",NOW-timedelta(hours=2)),data),"")
        data["sourceOrigin"]="official"
        self.assertEqual(barrier(e,data),"")

class RefreshTests(unittest.IsolatedAsyncioTestCase):
    from test_adaptive06 import RefreshScenarioTests
    setup_refresh=RefreshScenarioTests.setup_refresh

    async def test_uncertain_notice_preserves_last_good_as_stale(self):
        from tempfile import TemporaryDirectory
        from test_engine04 import NOW as COLLECTOR_NOW, full, GROUPS
        from reliability import status_summary
        previous=full()
        current=full()
        current["sourceOrigin"]="third-party-mirror"
        with TemporaryDirectory() as tmp:
            refresh,saved,backup,op=self.setup_refresh(tmp,None,current,previous)
            with patch("operational_events.fetch",new=AsyncMock(return_value=event("uncertain",COLLECTOR_NOW-timedelta(minutes=10)))):
                self.assertFalse(await refresh(None,REGION,op))
            backup.assert_awaited_once()
            self.assertEqual(saved[-1]["fact"],previous["fact"])
            self.assertEqual(saved[-1]["operationalEvent"]["kind"],"uncertain")
            self.assertEqual(status_summary(saved[-1],GROUPS,COLLECTOR_NOW)["mode"],"unknown")

    async def test_rate_limit_does_not_fall_through_to_other_github_paths(self):
        from feeds import fetch_mirror
        with patch("feeds.fetch_legacy_mirror",new=AsyncMock(side_effect=SourceRejected("http_429",120))),patch("kyiv13.fetch",new=AsyncMock()) as fallback:
            with self.assertRaisesRegex(SourceRejected,"http_429"):
                await fetch_mirror(None,REGION,NOW)
            fallback.assert_not_awaited()
