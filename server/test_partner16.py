import unittest
from copy import deepcopy
from unittest.mock import patch,AsyncMock,Mock
from datetime import timedelta
from test_engine04 import NOW,GROUPS,full
from data_engine import SourceRejected
from adaptive_core import validate
from reliability import confirmed_suspension
import partner16 as partner
import koda16
from operational_events import newer,emergency_data
from test_operational07 import event
from email.utils import format_datetime
from xml.sax.saxutils import escape
import test_adaptive06

REGION="kyiv-region"
def document(region=REGION):
    return {"schema":"lampo-official-schedule-v1","region":region,"timezone":"Europe/Kyiv","mode":"scheduled",
            "days":[{"date":NOW.date().isoformat(),"publishedAt":(NOW-timedelta(minutes=5)).isoformat(),
                     "groups":{g:"12"*24 for g in GROUPS}}]}

def rss(title,when=NOW,guid="https://koda.gov.ua/?p=123",link="https://koda.gov.ua/test/"):
    return f'<rss version="2.0"><channel><link>https://koda.gov.ua/</link><item><title>{escape(title)}</title><guid>{escape(guid)}</guid><link>{escape(link)}</link><pubDate>{format_datetime(when)}</pubDate></item></channel></rss>'

class PartnerTests(unittest.TestCase):
    def test_disabled_default_and_no_unsafe_url(self):
        with patch.dict("os.environ",{},clear=True):self.assertIsNone(partner.config(REGION))
        env={"LAMPO_DTEK_KYIV_REGION_AUTHORIZED":"1","LAMPO_DTEK_KYIV_REGION_URL":"https://data.example.org/export"}
        with patch.dict("os.environ",env,clear=True):
            self.assertEqual(partner.config(REGION),("https://data.example.org/export",""))
            for url in ("http://data.example.org/export","https://a:b@data.example.org/export","https://data.example.org/export?token=x","https://localhost/export"):
                with patch.dict("os.environ",{"LAMPO_DTEK_KYIV_REGION_URL":url}):self.assertIsNone(partner.config(REGION))
            self.assertIsNone(partner.config("kyiv"))
    def test_schedule_full_and_dated(self):
        d=partner.parse(document(),REGION,GROUPS,NOW)
        self.assertEqual(validate(d,REGION,GROUPS,NOW),"")
        self.assertEqual(d["sourceOrigin"],"official")
        self.assertEqual(d["sourceId"],partner.KEY)
    def test_wrong_region_partial_stale_duplicate(self):
        for mutate in (lambda d:d.update(region="kyiv"),lambda d:d["days"][0]["groups"].pop(GROUPS[0]),
                       lambda d:d["days"][0].update(publishedAt=(NOW-timedelta(hours=25)).isoformat()),
                       lambda d:d["days"].append(deepcopy(d["days"][0]))):
            d=document();mutate(d)
            with self.assertRaises(SourceRejected):partner.parse(d,REGION,GROUPS,NOW)
        with self.assertRaisesRegex(SourceRejected,"partner_duplicate_key"):partner.loads('{"region":1,"region":2}')
    def test_emergency_requires_explicit_scope_and_recent_timestamp(self):
        raw=document();raw.update(mode="emergency",scope="region",publishedAt=NOW.isoformat(),days=[])
        self.assertTrue(confirmed_suspension(partner.parse(raw,REGION,GROUPS,NOW),NOW))
        raw["scope"]="local"
        with self.assertRaisesRegex(SourceRejected,"partner_emergency_scope"):partner.parse(raw,REGION,GROUPS,NOW)

class PartnerTransport(unittest.IsolatedAsyncioTestCase):
    async def test_no_redirect_and_auth_only_on_configured_endpoint(self):
        session=Mock()
        cm=session.get.return_value
        cm.__aenter__=AsyncMock(return_value=Mock(status=302,headers={"Location":"https://other.example"}))
        cm.__aexit__=AsyncMock(return_value=False)
        with patch("partner16.config",return_value=("https://data.example.org/export","test-token")):
            with self.assertRaisesRegex(SourceRejected,"partner_http_302"):await partner.fetch(session,REGION,GROUPS,NOW)
        session.get.assert_called_once()
        self.assertFalse(session.get.call_args.kwargs["allow_redirects"])
        self.assertEqual(session.get.call_args.kwargs["headers"]["Authorization"],"Bearer test-token")
    async def test_actual_collector_uses_authorized_export(self):
        import tempfile
        with tempfile.TemporaryDirectory() as tmp:
            refresh,saved,mirror,op=test_adaptive06.RefreshScenarioTests.setup_refresh(self,tmp,None,None)
            direct=partner.parse(document(),REGION,GROUPS,NOW)
            with patch("partner16.config",return_value=("https://data.example.org/export","")),patch("partner16.fetch",new=AsyncMock(return_value=direct)):
                self.assertTrue(await refresh(None,REGION,op))
            self.assertEqual(saved[-1]["sourceId"],partner.KEY)
            refresh.__globals__["data_engine"].fetch.assert_not_awaited()

class KodaTests(unittest.TestCase):
    def test_strict_headline_and_time(self):
        d=koda16.parse(rss("Для Київщини застосовано екстрені відключення електроенергії"),NOW)
        self.assertEqual(d["kind"],"emergency")
        self.assertEqual(d["sourceId"],koda16.KEY)
        self.assertTrue(confirmed_suspension(emergency_data(REGION,d,NOW),NOW))
        for t in ("Чому під час екстрених відключень неможливо дотримуватися графіків світла",
                  "В окремих районах Київщини застосовані аварійні відключення електроенергії",
                  "Київщина: можливі екстрені відключення","Київщина: повернення до графіків залежить від ситуації"):
            self.assertIsNone(koda16.parse(rss(t),NOW))
        self.assertIsNone(koda16.parse(rss("Для Київщини застосовано екстрені відключення",NOW-timedelta(hours=7)),NOW))
        self.assertIsNone(koda16.parse(rss("Для Київщини застосовано екстрені відключення",guid="https://fake.example/?p=123"),NOW))
    def test_restoration_and_cross_source_ties(self):
        d=koda16.parse(rss("Для Київщини застосовано стабілізаційні відключення електроенергії за графіками"),NOW)
        self.assertEqual(d["kind"],"restored")
        self.assertFalse(newer(d,{"operationalEvent":event()}))
        self.assertTrue(newer(event(),{"operationalEvent":d}))
    def test_xml_entities_rejected(self):
        with self.assertRaises(ValueError):koda16.parse('<!DOCTYPE rss [<!ENTITY x "test">]><rss/>',NOW)

class KodaCollector(unittest.IsolatedAsyncioTestCase):
    async def test_independent_rss_notice_after_telegram_failure(self):
        import tempfile
        with tempfile.TemporaryDirectory() as tmp:
            refresh,saved,mirror,op=test_adaptive06.RefreshScenarioTests.setup_refresh(self,tmp,None,None)
            notice=koda16.parse(rss("Для Київщини застосовано екстрені відключення електроенергії"),NOW)
            with patch("koda16.enabled",return_value=True),patch("koda16.fetch",new=AsyncMock(return_value=notice)),patch("operational_events.fetch",new=AsyncMock(side_effect=SourceRejected("robots_http_403"))):
                self.assertTrue(await refresh(None,REGION,op))
            self.assertEqual(saved[-1]["sourceId"],koda16.KEY)
            self.assertEqual(saved[-1]["operationalEvent"]["sourceId"],koda16.KEY)
            self.assertTrue(saved[-1]["scheduleSuspended"])
            mirror.assert_not_awaited()
