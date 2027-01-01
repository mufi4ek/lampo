"""Cold-start stale preview tests: no manufactured timestamps, no emergency bypass."""
import unittest
import tempfile
from copy import deepcopy
from datetime import timedelta
from unittest.mock import AsyncMock,patch
from test_kyiv13 import NOW,plan,REGIONS,group_data,VERSION
from normalize import STAMP
from data_engine import day_key,SourceRejected
from reliability import status_summary
from stale17 import preview,can_bootstrap
from feeds import fetch_mirror
from kyiv13 import group_plan
import test_adaptive06
from test_engine04 import NOW as COLLECTOR_NOW,GROUPS,full

REGION="kyiv-region"

def old_snapshot(now=NOW):
    data=plan(REGION)
    t=now-timedelta(hours=25)
    data["fact"]["update"]=t.strftime(STAMP)
    data["dayPublications"][day_key(now.date())]["publishedAt"]=int(t.timestamp())
    return data

class PreviewTests(unittest.TestCase):
    def test_full_stale_preview_is_never_current(self):
        data=old_snapshot()
        d=preview(data,REGION,REGIONS[REGION][1],NOW)
        self.assertEqual(d["fact"]["update"],data["fact"]["update"])
        self.assertFalse(d["lastUpdateStatus"]["ok"])
        self.assertEqual(d["checkedAt"],0)
        self.assertEqual(status_summary(d,REGIONS[REGION][1],NOW)["mode"],"unknown")
        self.assertEqual(status_summary(d,REGIONS[REGION][1],NOW)["todayFreshness"],"stale")
        self.assertEqual(status_summary(d,REGIONS[REGION][1],NOW)["knownHalfHoursToday"],576)
        self.assertTrue(data["lastUpdateStatus"]["ok"])
    def test_expired_partial_wrong_origin_no_preview(self):
        d=old_snapshot();d["sourceOrigin"]="official"
        self.assertIsNone(preview(d,REGION,REGIONS[REGION][1],NOW))
        d=old_snapshot();d["fact"]["data"][day_key(NOW.date())].pop("GPV1.1")
        self.assertIsNone(preview(d,REGION,REGIONS[REGION][1],NOW))
        d=old_snapshot()
        self.assertIsNone(preview(d,REGION,REGIONS[REGION][1],NOW+timedelta(hours=24)))
        self.assertIsNone(preview(plan(REGION),REGION,REGIONS[REGION][1],NOW))
    def test_cold_start_only_and_no_event(self):
        self.assertTrue(can_bootstrap(REGION,None,NOW))
        self.assertFalse(can_bootstrap(REGION,old_snapshot(),NOW))
        self.assertFalse(can_bootstrap(REGION,None,NOW,{"kind":"emergency"}))
        self.assertFalse(can_bootstrap(REGION,{"operationalEvent":{"kind":"uncertain"}},NOW))
        self.assertFalse(can_bootstrap("odesa",None,NOW))
    def test_expanded_age_only_when_explicit(self):
        raw=group_data(REGION,"1.1")
        stamp=(NOW-timedelta(hours=25)).isoformat()
        raw["updated_at"]=stamp;raw["source_updated_at"]=stamp
        with self.assertRaisesRegex(SourceRejected,"stale_svitlobot_publication"):group_plan(raw,REGION,"1.1",stamp,NOW)
        self.assertTrue(group_plan(raw,REGION,"1.1",stamp,NOW,48*3600)[0])

class MirrorPreviewTests(unittest.IsolatedAsyncioTestCase):
    async def test_explicit_opt_in_only(self):
        with patch("feeds.fetch_legacy_mirror",new=AsyncMock(side_effect=ValueError("invalid"))),patch("kyiv13.fetch",new=AsyncMock(return_value=old_snapshot())) as f:
            with self.assertRaisesRegex(SourceRejected,"no_usable_mirror"):await fetch_mirror(None,REGION,NOW)
            d=await fetch_mirror(None,REGION,NOW,allow_stale=True)
            self.assertTrue(d["stalePreview"])
            self.assertEqual(f.await_args.kwargs["max_age"],48*3600)
    async def test_no_preview_on_existing_today_or_emergency(self):
        with patch("feeds.fetch_legacy_mirror",new=AsyncMock(side_effect=ValueError("invalid"))),patch("kyiv13.fetch",new=AsyncMock(return_value=old_snapshot())):
            with self.assertRaises(SourceRejected):
                await fetch_mirror(None,REGION,NOW,plan(REGION),allow_stale=True)
        with patch("feeds.fetch_legacy_mirror",new=AsyncMock(side_effect=SourceRejected("mirror_operational_uncertain"))),patch("kyiv13.fetch",new=AsyncMock()) as alt:
            with self.assertRaisesRegex(SourceRejected,"mirror_operational_uncertain"):await fetch_mirror(None,REGION,NOW,allow_stale=True)
            alt.assert_not_awaited()

class CollectorPreviewTests(unittest.IsolatedAsyncioTestCase):
    setup_refresh=test_adaptive06.RefreshScenarioTests.setup_refresh
    async def test_cold_start_persists_preview_and_recovers(self):
        d=full();d.update(sourceId="mirror:svitlobot",sourceOrigin="third-party-mirror",sourceKind="dtek-mirror",attention=None,operationalNotice=None)
        stamp=COLLECTOR_NOW-timedelta(hours=25)
        d["fact"]["update"]=stamp.strftime(STAMP)
        d["dayPublications"]={day_key(COLLECTOR_NOW.date()):{"kind":"published","publishedAt":int(stamp.timestamp())}}
        backup=preview(d,REGION,GROUPS,COLLECTOR_NOW)
        with tempfile.TemporaryDirectory() as tmp:
            refresh,saved,mirror,op=self.setup_refresh(tmp,None,backup)
            self.assertFalse(await refresh(None,REGION,op))
            self.assertTrue(saved[-1]["stalePreview"])
            self.assertFalse(saved[-1]["lastUpdateStatus"]["ok"])
            self.assertEqual(saved[-1]["checkedAt"],0)
            cached=saved[-1]
            refresh,saved,mirror,op=self.setup_refresh(tmp,full(),None,cached)
            self.assertTrue(await refresh(None,REGION,op))
            self.assertFalse(saved[-1].get("stalePreview",False))

class RecoveryTests(unittest.TestCase):
    def test_bounded_retry_only_priority(self):
        from recovery17 import next_poll
        self.assertEqual([next_poll(REGION,300,n) for n in range(6)],[300,60,120,240,300,300])
        self.assertEqual(next_poll("kyiv",315,1,15),75)
        self.assertEqual(next_poll("lviv-oe",300,1),300)
    def test_timeout_marks_previous_not_newly_published(self):
        from recovery17 import failed_snapshot
        old=full()
        snapshot=failed_snapshot(REGION,old,deepcopy(old))
        self.assertEqual(snapshot["fact"],old["fact"])
        self.assertFalse(snapshot["lastUpdateStatus"]["ok"])
        self.assertTrue(old["lastUpdateStatus"]["ok"])
        newer=deepcopy(old);newer["checkedAt"]+=1
        self.assertIsNone(failed_snapshot(REGION,old,newer))
        self.assertIsNone(failed_snapshot("odesa",old,old))
