"""Calendar boundary and failure regressions for the priority Kyiv operators."""
import unittest
import tempfile
from copy import deepcopy
from datetime import datetime,timedelta
from unittest.mock import AsyncMock,patch
from normalize import KYIV,STAMP,timestamp
from data_engine import day_key,rank_candidates,SourceRejected
from adaptive_core import validate
from rollover15 import reconcile,poll_delay
from reliability import status_summary
from source_policy200 import complete_operator_day
from test_engine04 import full,GROUPS
import test_adaptive06
from test_kyiv13 import group_data
from kyiv13 import group_plan

BEFORE=datetime(2027,1,3,23,59,55,tzinfo=KYIV)
AFTER=BEFORE+timedelta(seconds=15)
TODAY=day_key(BEFORE.date())
NEXT=day_key(AFTER.date())
TUESDAY=day_key(AFTER.date()+timedelta(days=1))

def fixture(region="kyiv-region"):
    d=full(region)
    rows={"GPV"+g:{str(h):"s11" for h in range(1,25)} for g in GROUPS}
    d["fact"]={"update":(BEFORE-timedelta(hours=1)).strftime(STAMP),"data":{TODAY:rows,NEXT:deepcopy(rows)}}
    d["dayPublications"]={TODAY:{"kind":"published","publishedAt":int((BEFORE-timedelta(hours=1)).timestamp())},
                          NEXT:{"kind":"published","publishedAt":int((BEFORE-timedelta(minutes=30)).timestamp())}}
    d["checkedAt"]=int(BEFORE.timestamp())
    return d

class RolloverTests(unittest.TestCase):
    def test_promote_published_tomorrow_only(self):
        for region in ("kyiv","kyiv-region"):
            data=fixture(region)
            d=reconcile(data,BEFORE,AFTER)
            self.assertEqual(set(d["fact"]["data"]),{NEXT})
            self.assertEqual(set(d["dayPublications"]),{NEXT})
            self.assertEqual(d["fact"]["update"],(BEFORE-timedelta(minutes=30)).strftime(STAMP))
            self.assertEqual(validate(d,region,GROUPS,AFTER),"")
            self.assertTrue(status_summary(d,GROUPS,AFTER)["today"]=="complete")
            self.assertEqual(status_summary(d,GROUPS,AFTER)["tomorrow"],"unavailable")
            self.assertEqual(set(data["fact"]["data"]),{TODAY,NEXT})
    def test_missing_future_or_observed_not_promoted(self):
        data=fixture()
        data["dayPublications"][NEXT]={"kind":"observed"}
        self.assertIsNone(reconcile(data,BEFORE,AFTER))
        data["dayPublications"][NEXT]={"kind":"published","publishedAt":int((AFTER-timedelta(hours=25)).timestamp())}
        self.assertIsNone(reconcile(data,BEFORE,AFTER))
        del data["fact"]["data"][NEXT]
        self.assertIsNone(reconcile(data,BEFORE,AFTER))
    def test_expired_tomorrow_does_not_block_today_but_fresh_does(self):
        candidate=reconcile(fixture(),BEFORE,AFTER)
        old=deepcopy(candidate)
        old["fact"]["data"][TUESDAY]=deepcopy(candidate["fact"]["data"][NEXT])
        old["dayPublications"][TUESDAY]={"kind":"published","publishedAt":int((AFTER-timedelta(hours=25)).timestamp())}
        self.assertEqual(rank_candidates([candidate],GROUPS,AFTER,old),[candidate])
        self.assertTrue(complete_operator_day(candidate,GROUPS,AFTER,old))
        old["dayPublications"][TUESDAY]["publishedAt"]=int((AFTER-timedelta(hours=1)).timestamp())
        self.assertEqual(rank_candidates([candidate],GROUPS,AFTER,old),[])
        self.assertFalse(complete_operator_day(candidate,GROUPS,AFTER,old))
    def test_midnight_poll_priority(self):
        self.assertEqual(poll_delay("kyiv",BEFORE,300),7)
        self.assertEqual(poll_delay("kyiv-region",BEFORE,300),7)
        self.assertEqual(poll_delay("lviv-oe",BEFORE,300),300)
        self.assertEqual(poll_delay("kyiv",AFTER,300),300)
    def test_previous_week_explicit_monday_only(self):
        raw=group_data("kyiv-region","1.1")
        raw["week_start"]="2026-12-28"
        v=(AFTER-timedelta(minutes=1)).isoformat()
        raw["updated_at"]=v;raw["source_updated_at"]=v
        raw["days"]=[dict(raw["days"][0],date="2027-01-04")]
        days,_=group_plan(raw,"kyiv-region","1.1",v,AFTER)
        self.assertEqual(set(days),{"2027-01-04"})
        tuesday=AFTER+timedelta(days=1)
        v=tuesday.isoformat();raw["updated_at"]=v;raw["source_updated_at"]=v
        with self.assertRaisesRegex(SourceRejected,"wrong_svitlobot_week"):
            group_plan(raw,"kyiv-region","1.1",v,tuesday)

class CollectorRolloverTests(unittest.IsolatedAsyncioTestCase):
    setup_refresh=test_adaptive06.RefreshScenarioTests.setup_refresh
    async def test_refresh_crosses_midnight_and_publishes_new_day(self):
        with tempfile.TemporaryDirectory() as tmp:
            refresh,saved,backup,op=self.setup_refresh(tmp,fixture(),None)
            refresh.__globals__["now_kyiv"]=lambda: BEFORE
            clock=iter([BEFORE,AFTER,AFTER])
            refresh.__globals__["now_kyiv"]=lambda:next(clock,AFTER)
            self.assertTrue(await refresh(None,"kyiv-region",op))
            self.assertEqual(set(saved[-1]["fact"]["data"]),{NEXT})
    async def test_crossing_without_new_day_leaves_last_good_stale(self):
        previous=fixture();candidate=fixture()
        del candidate["fact"]["data"][NEXT];del candidate["dayPublications"][NEXT]
        with tempfile.TemporaryDirectory() as tmp:
            refresh,saved,backup,op=self.setup_refresh(tmp,candidate,None,previous)
            clock=iter([BEFORE,AFTER,AFTER])
            refresh.__globals__["now_kyiv"]=lambda:next(clock,AFTER)
            self.assertFalse(await refresh(None,"kyiv-region",op))
            self.assertEqual(saved[-1]["fact"],previous["fact"])
            self.assertEqual(status_summary(saved[-1],GROUPS,AFTER)["todayFreshness"],"stale")

class MirrorSelectionTests(unittest.IsolatedAsyncioTestCase):
    async def test_older_complete_legacy_does_not_hide_newer_alternate(self):
        from feeds import fetch_mirror
        from test_kyiv13 import plan,NOW
        current=plan("kyiv-region")
        old=deepcopy(current)
        stamp=NOW-timedelta(hours=1)
        old["fact"]["update"]=stamp.strftime(STAMP)
        old["dayPublications"][day_key(NOW.date())]["publishedAt"]=int(stamp.timestamp())
        with patch("feeds.fetch_legacy_mirror",new=AsyncMock(return_value=old)),patch("kyiv13.fetch",new=AsyncMock(return_value=current)) as alt:
            self.assertEqual(await fetch_mirror(None,"kyiv-region",NOW,current),current)
            alt.assert_awaited_once()
    async def test_same_version_alternate_adds_tomorrow(self):
        from feeds import fetch_mirror
        from test_kyiv13 import plan,NOW
        old=plan("kyiv-region")
        new=deepcopy(old)
        today=day_key(NOW.date());tomorrow=day_key(NOW.date()+timedelta(days=1))
        new["fact"]["data"][tomorrow]=deepcopy(new["fact"]["data"][today])
        new["dayPublications"][tomorrow]=deepcopy(new["dayPublications"][today])
        with patch("feeds.fetch_legacy_mirror",new=AsyncMock(return_value=old)),patch("kyiv13.fetch",new=AsyncMock(return_value=new)):
            self.assertEqual(await fetch_mirror(None,"kyiv-region",NOW),new)
