"""Synthetic regression cases for the licensed Kyiv fallback."""
import unittest
from copy import deepcopy
from datetime import datetime,timedelta
from unittest.mock import AsyncMock,patch
from normalize import KYIV
from kyiv13 import REGIONS,ROOT,INDEX,NAME,SOURCE_ID,CACHE,index_rows,group_plan,combine,fetch,read_public
from data_engine import SourceRejected,day_key,candidate_error
from adaptive_core import validate
from operational_events import barrier
from reliability import status_summary
from feeds import fetch_mirror
from test_operational07 import event
from test_engine04 import emergency

NOW=datetime(2027,1,1,16,0,tzinfo=KYIV)
DAY=NOW.date().isoformat()
VERSION=(NOW-timedelta(minutes=5)).isoformat()
PUB=(NOW-timedelta(minutes=10)).isoformat()

def index(region):
    upstream,groups=REGIONS[region]
    return {"source":"https://svitlobot.in.ua","license":"CC BY 4.0","timezone":"Europe/Kyiv",
            "groups":[{"region":upstream,"group":g,"file":f"{upstream}/{g}.json","updated_at":VERSION} for g in groups]}

def group_data(region,g):
    upstream,_=REGIONS[region]
    return {"region":upstream,"group":g,"week_start":"2026-12-28","updated_at":VERSION,"source_updated_at":PUB,
            "days":[{"date":DAY,"slots":[2,3,1]+[0]*21,"outages":[["00:00","00:30"],["01:30","03:00"]]},
                    {"date":"2027-01-02","slots":None,"outages":None}]}

def plan(region):
    return combine(region,{g:group_plan(group_data(region,g),region,g,VERSION,NOW) for g in REGIONS[region][1]},NOW)

class ValidationTests(unittest.TestCase):
    def test_city_and_oblast_full_coverage(self):
        for r,count in (("kyiv",2880),("kyiv-region",576)):
            d=plan(r);d["checkedAt"]=int(NOW.timestamp());groups=REGIONS[r][1]
            self.assertEqual(validate(d,r,groups,NOW),"")
            self.assertEqual(status_summary(d,groups,NOW)["knownHalfHoursToday"],count)
            self.assertEqual(d["sourceOrigin"],"third-party-mirror")
            self.assertEqual(d["sourceAttribution"]["license"],"CC BY 4.0")
            self.assertFalse(d["sourceAttribution"]["operatorVerified"])
    def test_no_cross_region_or_old_groups(self):
        with self.assertRaises(SourceRejected):group_plan(group_data("kyiv","1.1"),"kyiv-region","1.1",VERSION,NOW)
        self.assertNotIn("1.2",index_rows(index("kyiv"),"kyiv",NOW))
    def test_bad_index_path_and_duplicates(self):
        raw=index("kyiv-region");raw["groups"][0]["file"]="https://other.example/a.json"
        with self.assertRaises(SourceRejected):index_rows(raw,"kyiv-region",NOW)
        raw=index("kyiv-region");raw["groups"].append(deepcopy(raw["groups"][0]))
        with self.assertRaises(SourceRejected):index_rows(raw,"kyiv-region",NOW)
    def test_malformed_slots_and_intervals(self):
        for value in (True,4,None):
            raw=group_data("kyiv-region","1.1");raw["days"][0]["slots"][0]=value
            with self.assertRaises(SourceRejected):group_plan(raw,"kyiv-region","1.1",VERSION,NOW)
        raw=group_data("kyiv-region","1.1");raw["days"][0]["outages"]=[]
        with self.assertRaisesRegex(SourceRejected,"svitlobot_interval_mismatch"):group_plan(raw,"kyiv-region","1.1",VERSION,NOW)
    def test_old_source_time_cannot_be_refreshed_by_index(self):
        raw=group_data("kyiv","1.1");raw["source_updated_at"]=(NOW-timedelta(hours=25)).isoformat()
        with self.assertRaisesRegex(SourceRejected,"stale_svitlobot_publication"):group_plan(raw,"kyiv","1.1",VERSION,NOW)
    def test_snapshot_race_and_wrong_week(self):
        raw=group_data("kyiv","1.1");raw["updated_at"]=NOW.isoformat()
        with self.assertRaisesRegex(SourceRejected,"svitlobot_snapshot_changed"):group_plan(raw,"kyiv","1.1",VERSION,NOW)
        raw=group_data("kyiv","1.1");raw["week_start"]="2026-12-21"
        with self.assertRaisesRegex(SourceRejected,"wrong_svitlobot_week"):group_plan(raw,"kyiv","1.1",VERSION,NOW)
    def test_explicit_yasno_excluded(self):
        raw=group_data("kyiv","1.1");raw["provider"]="YASNO"
        with self.assertRaisesRegex(SourceRejected,"excluded_source"):group_plan(raw,"kyiv","1.1",VERSION,NOW)
    def test_empty_plan_is_not_missing(self):
        raw=group_data("kyiv","1.1");raw["days"][0].update(slots=[0]*24,outages=[])
        rows,_=group_plan(raw,"kyiv","1.1",VERSION,NOW);self.assertEqual(set(rows[DAY].values()),{"s11"})
        raw["days"][0].update(slots=None,outages=None)
        rows,_=group_plan(raw,"kyiv","1.1",VERSION,NOW);self.assertNotIn(DAY,rows)
    def test_incomplete_today_rejected(self):
        r="kyiv-region";plans={g:group_plan(group_data(r,g),r,g,VERSION,NOW) for g in REGIONS[r][1]}
        plans["1.1"]=({},plans["1.1"][1])
        with self.assertRaisesRegex(SourceRejected,"incomplete_svitlobot_today"):combine(r,plans,NOW)
    def test_official_emergency_barrier(self):
        d=plan("kyiv-region")
        self.assertEqual(barrier(event(when=NOW),d),"official_emergency_active")
    def test_old_official_publication_not_overwritten(self):
        d=plan("kyiv-region");old=deepcopy(d)
        old["fact"]["update"]=NOW.strftime("%d.%m.%Y %H:%M")
        old["dayPublications"][day_key(NOW.date())]["publishedAt"]=int(NOW.timestamp())
        self.assertEqual(candidate_error(d,old,NOW),"older_than_cache")

class NetworkTests(unittest.IsolatedAsyncioTestCase):
    def setUp(self):CACHE.clear()
    def tearDown(self):CACHE.clear()
    async def test_full_city_fetch_and_index_cache(self):
        async def read(s,url):
            if url==INDEX:return index("kyiv")
            return group_data("kyiv",url.rsplit("/",1)[1][:-5])
        with patch("kyiv13.read_public",new=AsyncMock(side_effect=read)) as mock:
            self.assertEqual((await fetch(None,"kyiv",NOW))["sourceId"],SOURCE_ID)
            self.assertEqual(mock.await_count,61)
            await fetch(None,"kyiv",NOW)
            self.assertEqual(mock.await_count,62)
    async def test_fallback_integration_and_emergency_signal(self):
        with patch("feeds.fetch_legacy_mirror",new=AsyncMock(side_effect=ValueError("missing timestamp"))),patch("kyiv13.fetch",new=AsyncMock(return_value=plan("kyiv-region"))) as f:
            self.assertEqual((await fetch_mirror(None,"kyiv-region",NOW))["sourceId"],SOURCE_ID)
            f.assert_awaited_once()
        with patch("feeds.fetch_legacy_mirror",new=AsyncMock(side_effect=SourceRejected("mirror_operational_uncertain"))),patch("kyiv13.fetch",new=AsyncMock()) as f:
            with self.assertRaisesRegex(SourceRejected,"mirror_operational_uncertain"):await fetch_mirror(None,"kyiv-region",NOW)
            f.assert_not_awaited()
    async def test_no_map_or_arbitrary_url(self):
        with self.assertRaisesRegex(SourceRejected,"unknown_source"):await read_public(None,"https://api.svitlobot.in.ua/map")
