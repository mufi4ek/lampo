"""Caching, publication integrity and midnight regression tests."""
import unittest
from copy import deepcopy
from datetime import timedelta
from unittest.mock import patch
from regional11 import cached_decode,DECODE_CACHE,publications
from test_regional11 import post,page,NOW as SUMY_NOW,DAY as SUMY_DAY,GROUPS as SUMY_GROUPS
from test_engine04 import NOW,DAY,TOMORROW,GROUPS,full
from test_freshness10 import candidate
from data_engine import SourceRejected
from reliability import status_summary
from adaptive_core import validate
from operator_monitor import SCHEMA_ERRORS

class OcrCacheTests(unittest.TestCase):
    def setUp(self):DECODE_CACHE.clear()
    def tearDown(self):DECODE_CACHE.clear()
    def test_identical_fresh_bytes_reuse_verified_decode(self):
        with patch("regional11.decode_image",return_value={"GPV1.1":{"1":"s22"}}) as decode:
            result=cached_decode(b"same",SUMY_DAY,SUMY_GROUPS)
            result["GPV1.1"]["1"]="s11"
            self.assertEqual(cached_decode(b"same",SUMY_DAY,SUMY_GROUPS)["GPV1.1"]["1"],"s22")
            decode.assert_called_once()
            cached_decode(b"changed",SUMY_DAY,SUMY_GROUPS)
            cached_decode(b"same",SUMY_DAY+timedelta(days=1),SUMY_GROUPS)
            cached_decode(b"same",SUMY_DAY,("1.1",))
            self.assertEqual(decode.call_count,4)
    def test_failed_images_not_cached(self):
        with patch("regional11.decode_image",side_effect=SourceRejected("image_layout_changed")) as decode:
            for _ in range(2):
                with self.assertRaises(SourceRejected):cached_decode(b"same",SUMY_DAY,SUMY_GROUPS)
            self.assertEqual(decode.call_count,2)
            self.assertFalse(DECODE_CACHE)
    def test_bounded_cache(self):
        with patch("regional11.decode_image",return_value={}):
            for i in range(20):cached_decode(str(i).encode(),SUMY_DAY,SUMY_GROUPS)
        self.assertEqual(len(DECODE_CACHE),8)
    def test_conflicting_duplicate_post(self):
        a=post();b=deepcopy(a);b["content"]["content"]=b["content"]["content"].replace("a"*32,"b"*32)
        with self.assertRaisesRegex(SourceRejected,"invalid_sumy_news"):publications(page([a,b]),SUMY_NOW)
    def test_hidden_date_does_not_count(self):
        a=post();a["content"]["content"]=a["content"]["content"].replace("<p>ГПВ на 01-01-2027.</p>","<style>01-01-2027</style>")
        with self.assertRaisesRegex(SourceRejected,"invalid_sumy_article"):publications(page([a]),SUMY_NOW)
    def test_schema_diagnosis(self):
        self.assertIn("image_layout_changed",SCHEMA_ERRORS)
        self.assertIn("invalid_sumy_news",SCHEMA_ERRORS)
        self.assertNotIn("image_ocr_unavailable",SCHEMA_ERRORS)
        self.assertNotIn("robots_http_403",SCHEMA_ERRORS)

class DailyFreshnessTests(unittest.TestCase):
    def test_stale_tomorrow_independent_of_today(self):
        d=candidate(NOW,NOW-timedelta(hours=25))
        s=status_summary(d,GROUPS,NOW)
        self.assertEqual(s["todayFreshness"],"current")
        self.assertEqual(s["tomorrowFreshness"],"stale")
        self.assertEqual(s["mode"],"scheduled")
    def test_midnight_todays_publication_not_yesterdays(self):
        midnight=NOW+timedelta(hours=12,minutes=5)
        d=candidate(NOW-timedelta(hours=13),NOW+timedelta(hours=10))
        d["checkedAt"]=int(midnight.timestamp())
        s=status_summary(d,GROUPS,midnight)
        self.assertEqual(s["todayFreshness"],"current")
        self.assertEqual(s["tomorrowFreshness"],"unavailable")
        self.assertEqual(s["mode"],"scheduled")
    def test_midnight_observation_not_inherited(self):
        midnight=NOW+timedelta(hours=12,minutes=5)
        d=candidate(NOW,NOW)
        d["publicationKind"]="observed"
        d["observedDay"]=DAY
        d["dayPublications"]={DAY:{"kind":"observed"},TOMORROW:{"kind":"observed"}}
        d["checkedAt"]=int(midnight.timestamp())
        self.assertEqual(status_summary(d,GROUPS,midnight)["mode"],"unknown")
    def test_incomplete_metadata_rejected_and_not_fresh(self):
        d=candidate(NOW,NOW);del d["dayPublications"][DAY]
        self.assertEqual(validate(d,"kyiv-region",GROUPS,NOW),"invalid_day_publication")
        self.assertEqual(status_summary(d,GROUPS,NOW)["todayFreshness"],"stale")
    def test_legacy_without_metadata(self):
        s=status_summary(full(),GROUPS,NOW)
        self.assertEqual(s["todayFreshness"],"current")
        self.assertEqual(s["tomorrowFreshness"],"unavailable")

class DiscoveryTests(unittest.IsolatedAsyncioTestCase):
    async def test_reachable_never_claims_coverage(self):
        from unittest.mock import AsyncMock
        from probe_discovery12 import probe
        with patch("probe_discovery12.approved_read",new=AsyncMock(return_value="<html>private sentinel</html>")):
            d=await probe(None,"volyn-site")
        self.assertFalse(d["scheduleVerified"])
        self.assertEqual(d["state"],"reachable-unverified")
        self.assertNotIn("sentinel",str(d))
    async def test_policy_and_unknown_endpoint(self):
        from unittest.mock import AsyncMock
        from probe_discovery12 import probe
        with patch("probe_discovery12.approved_read",new=AsyncMock(side_effect=SourceRejected("robots_http_403"))):
            d=await probe(None,"vinnytsia")
            self.assertEqual(d["state"],"policy-unavailable")
            with self.assertRaises(ValueError):await probe(None,"custom-url")
