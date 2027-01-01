"""Adaptive Core tests using synthetic/replayed structures, no external requests."""
import json
import sqlite3
import tempfile
import unittest
from copy import deepcopy
from datetime import timedelta
from pathlib import Path
from unittest.mock import patch
from adaptive_decoder import decode,decode_all
from adaptive_core import select,validate
from adaptive_history import record
from source_registry import REGISTRY,get
from test_engine04 import NOW,DAY,GROUPS,full,emergency
from normalize import STAMP
from data_engine import parse_dtek,SourceRejected

class DecoderTests(unittest.TestCase):
    def test_dot_bracket_and_multiple_variables(self):
        page='<script>DisconSchedule["fact"] = {"data":{}};DisconSchedule.preset={"x":1};DisconSchedule.attention={"text":"test"};</script>'
        values,broken=decode_all(page)
        self.assertFalse(broken)
        self.assertEqual(set(values),{"fact","preset","attention"})
    def test_ignore_html_comment_and_string(self):
        page='<div>DisconSchedule.fact={"fake":1};</div><script>// DisconSchedule.fact={"fake":2};\nvar s=\'DisconSchedule.fact={"fake":3};\'; DisconSchedule.fact={"real":1};</script>'
        self.assertEqual(decode(page,"fact"),{"real":1})
    def test_duplicate_conflicting_and_invalid_literals(self):
        for value in ('{"a":1}; DisconSchedule.fact={"a":2}', '{"a":1,"a":2}', '{"a":NaN}', '{"a":1} + evil()'):
            with self.subTest(value=value),self.assertRaises(ValueError):
                decode('<script>DisconSchedule.fact='+value+';</script>',"fact")
    def test_equal_duplicate(self):
        self.assertEqual(decode('<script>DisconSchedule.fact={"a":1};DisconSchedule.fact={"a":1};</script>',"fact"),{"a":1})
    def test_preset_never_becomes_actual_plan(self):
        with self.assertRaises(SourceRejected):
            parse_dtek("kyiv-region",'<script>DisconSchedule.preset={"data":{}};</script>',GROUPS,NOW)
    def test_over_limit(self):
        with self.assertRaises(ValueError):decode("x"*(2*1024*1024+1),"fact")

class CoreTests(unittest.TestCase):
    def candidate(self,origin="official",state="s11",source="a"):
        d=full()
        d["sourceOrigin"]=origin;d["sourceId"]=source
        d["fact"]["data"][DAY]["GPV5.1"]["1"]=state
        if origin!="official":d["sourceKind"]="dtek-mirror"
        return d
    def test_same_version_official_conflict_quarantines_both_and_mirror(self):
        a=self.candidate();b=self.candidate(state="s22",source="b")
        c=self.candidate(origin="third-party-mirror",source="mirror")
        ranked,quality=select("kyiv-region",[a,b,c],GROUPS,NOW,None)
        self.assertEqual(ranked,[])
        self.assertEqual(quality["quarantined"],3)
        self.assertGreater(quality["conflictingHalfHours"],0)
    def test_mirror_conflict_cannot_override_official(self):
        a=self.candidate();b=self.candidate("third-party-mirror","s22","mirror")
        ranked,quality=select("kyiv-region",[b,a],GROUPS,NOW,None)
        self.assertEqual(ranked,[a])
        self.assertEqual(quality["quarantined"],1)
    def test_newer_operator_revision_is_not_conflict(self):
        a=self.candidate();b=self.candidate(state="s22",source="b")
        a["fact"]["update"]=(NOW-timedelta(minutes=5)).strftime(STAMP)
        ranked,quality=select("kyiv-region",[a,b],GROUPS,NOW,None)
        self.assertEqual(ranked[0],b)
        self.assertEqual(quality["quarantined"],0)
    def test_region_and_invalid_shapes_rejected(self):
        a=self.candidate()
        self.assertEqual(validate(a,"kyiv",GROUPS,NOW),"wrong_region")
        a["fact"]["data"][DAY]["GPV5.1"]["1"]="??"
        self.assertEqual(validate(a,"kyiv-region",GROUPS,NOW),"invalid_state")
        ranked,quality=select("kyiv-region",[a],GROUPS,NOW,None)
        self.assertEqual(ranked,[])
        self.assertEqual(quality["state"],"unavailable")
    def test_notice_remains_independent(self):
        ranked,quality=select("kyiv-region",[self.candidate(),emergency()],GROUPS,NOW,None)
        self.assertEqual(ranked[0]["operationalNotice"]["kind"],"emergency")
    def test_registry_operator_identity_and_exact_path(self):
        self.assertEqual(len(REGISTRY),11)
        s=REGISTRY["kyiv-region"][0]
        self.assertIsNone(get("kyiv",s.key,s.url))
        self.assertFalse(s.allows(s.url+"?redirect=other"))
        self.assertFalse(s.allows("http://"+s.url.split("://")[1]))
    def test_history_dedup_retention_and_no_sensitive_payload(self):
        d=self.candidate();d["attention"]={"text":"private sentinel"};d["cookies"]="secret sentinel"
        with tempfile.TemporaryDirectory() as tmp:
            path=Path(tmp,"history.sqlite3")
            self.assertTrue(record(path,"kyiv-region",d,1000))
            self.assertFalse(record(path,"kyiv-region",d,1001))
            d["fact"]["data"][DAY]["GPV5.1"]["1"]="s22"
            self.assertTrue(record(path,"kyiv-region",d,1002))
            with sqlite3.connect(path) as db:
                rows=db.execute("SELECT payload FROM revisions").fetchall()
                self.assertEqual(len(rows),2)
                for (payload,) in rows:
                    self.assertNotIn(b"sentinel",payload)
            self.assertTrue(record(path,"kyiv-region",d,1002+15*86400))
            with sqlite3.connect(path) as db:self.assertEqual(db.execute("SELECT count(*) FROM revisions").fetchone()[0],1)
    def test_history_count_limit(self):
        with tempfile.TemporaryDirectory() as tmp,patch("adaptive_history.MAX_PER_REGION",2):
            path=Path(tmp,"history.sqlite3")
            d=self.candidate()
            for index,state in enumerate(("s11","s22","s33")):
                d["fact"]["data"][DAY]["GPV5.1"]["1"]=state
                self.assertTrue(record(path,"kyiv-region",d,1000+index))
            with sqlite3.connect(path) as db:self.assertEqual(db.execute("SELECT count(*) FROM revisions").fetchone()[0],2)

class RefreshScenarioTests(unittest.IsolatedAsyncioTestCase):
    """Execute the actual collector function with injected IO and a real journal."""
    def setup_refresh(self,root,official,mirror,previous=None):
        import ast
        import asyncio
        import time
        import logging
        import adaptive_core
        import adaptive_history
        import data_engine
        from pathlib import Path
        from types import SimpleNamespace
        from unittest.mock import AsyncMock
        from normalize import timestamp,normalize,observation_stamp
        from reliability import confirmed_suspension,revision
        from source_breaker import SourceBreaker
        from source_policy200 import complete_operator_day
        from feeds import constrain_groups
        saved=[]
        # Collector event transport is tested separately; no external requests here.
        event_fetch=patch("operational_events.fetch",new=AsyncMock(return_value=None))
        event_fetch.start();self.addCleanup(event_fetch.stop)
        spec=data_engine.sources("kyiv-region")[0]
        fake_engine=SimpleNamespace(sources=lambda r:[spec],fetch=AsyncMock(return_value=official),regional_provider=lambda s,r:False)
        mirror_fetch=AsyncMock(return_value=mirror)
        env=dict(asyncio=asyncio,time=time,now_kyiv=lambda:NOW,read=lambda r:deepcopy(previous),data_engine=fake_engine,
                 LOG=logging.getLogger("test"),SOURCE_BREAKER=SourceBreaker(),QUALITY_SAMPLE={},QUALITY_INTERVAL=1800,
                 FEEDS={"kyiv-region":True},fetch_mirror=mirror_fetch,constrain_groups=constrain_groups,
                 candidate_error=data_engine.candidate_error,adaptive_core=adaptive_core,adaptive_history=adaptive_history,
                 confirmed_suspension=confirmed_suspension,complete_operator_day=complete_operator_day,timestamp=timestamp,
                 revision=revision,store=lambda r,d:saved.append(deepcopy(d)),CACHE=Path(root),REGION="collector",
                 error_code=lambda exc:type(exc).__name__,AddressSource=type("AddressSource",(),{}),DTEK={"kyiv-region"},
                 normalize=normalize,observation_stamp=observation_stamp)
        tree=ast.parse(Path(__file__).with_name("api.py").read_text())
        function=next(n for n in tree.body if isinstance(n,ast.AsyncFunctionDef) and n.name=="refresh")
        exec(compile(ast.Module(body=[function],type_ignores=[]),"api.py","exec"),env)
        return env["refresh"],saved,mirror_fetch,SimpleNamespace(groups=GROUPS,sources=[])
    async def test_publication_and_optional_mirror_audit(self):
        official=full();mirror=deepcopy(official);mirror["fact"]["data"][DAY]["GPV5.1"]["1"]="s22"
        with tempfile.TemporaryDirectory() as tmp:
            refresh,saved,fetch,op=self.setup_refresh(tmp,official,mirror)
            self.assertTrue(await refresh(None,"kyiv-region",op))
            self.assertEqual(saved[-1]["fact"]["data"][DAY]["GPV5.1"]["1"],"s11")
            self.assertEqual(saved[-1]["quality"]["quarantined"],1)
            self.assertTrue(Path(tmp,"schedule-history.sqlite3").exists())
            self.assertEqual(fetch.await_count,1)
            self.assertTrue(await refresh(None,"kyiv-region",op))
            self.assertEqual(fetch.await_count,1)
    async def test_empty_and_invalid_fallback_keeps_last_good(self):
        with tempfile.TemporaryDirectory() as tmp:
            old=full()
            broken=deepcopy(old);broken["regionId"]="kyiv"
            refresh,saved,fetch,op=self.setup_refresh(tmp,broken,broken,old)
            self.assertFalse(await refresh(None,"kyiv-region",op))
            self.assertEqual(saved[-1]["fact"],old["fact"])
            self.assertFalse(saved[-1]["lastUpdateStatus"]["ok"])

class TransportGateTests(unittest.IsolatedAsyncioTestCase):
    async def test_host_backoff_blocks_second_region_and_legacy(self):
        import data_engine
        from unittest.mock import AsyncMock
        from types import SimpleNamespace
        url="https://www.dtek-dnem.com.ua/ua/shutdowns"
        data_engine.HOST_BACKOFF.clear()
        try:
            with patch("data_engine.permitted",AsyncMock(return_value=True)),patch("data_engine.read_bounded",AsyncMock(side_effect=SourceRejected("http_429",600))) as request:
                with self.assertRaisesRegex(SourceRejected,"http_429"):
                    await data_engine.approved_read(None,url)
                with self.assertRaisesRegex(SourceRejected,"http_429"):
                    await data_engine.approved_read(None,url)
                self.assertEqual(request.await_count,1)
                self.assertTrue(data_engine.policy_blocked_hosts(SimpleNamespace(hosts={"www.dtek-dnem.com.ua"})))
        finally:data_engine.HOST_BACKOFF.clear()
    async def test_same_host_requests_serialized(self):
        import asyncio
        import data_engine
        from unittest.mock import AsyncMock
        active=peak=0
        async def read(*args):
            nonlocal active,peak
            active+=1
            peak=max(peak,active)
            await asyncio.sleep(.01)
            active-=1
            return "allowed"
        with patch("data_engine.permitted",AsyncMock(return_value=True)),patch("data_engine.read_bounded",side_effect=read):
            url="https://www.dtek-dnem.com.ua/ua/shutdowns"
            self.assertEqual(await asyncio.gather(data_engine.approved_read(None,url),data_engine.approved_read(None,url)),["allowed","allowed"])
        self.assertEqual(peak,1)
    def test_retry_delay_bounded(self):
        from data_engine import retry_delay
        self.assertEqual(retry_delay("120"),120)
        self.assertEqual(retry_delay("99999"),3600)
        self.assertEqual(retry_delay(None),0)
