import asyncio
import json
import unittest
from datetime import datetime,timedelta
from aiohttp import web, ClientSession, ClientTimeout
from data_engine import (SourceRejected, read_bounded, parse_dtek, day_key, rank_candidates, half_pair, coverage,
                         fetch, ROBOTS, REFERENCE_CACHE, sources)
from normalize import KYIV, STAMP
from regional_adapters import (mk_queues,mk_times,parse_mykolaiv,parse_lviv,MK_QUEUES,MK_TIMES,MK_ACTIVE,
                               LV_TODAY,LV_TOMORROW,parse_chernivtsi)
from reliability import status_summary
NOW=datetime(2026,12,30,22,0,tzinfo=KYIV)
DAY=day_key(NOW.date())
GROUPS=["1.1","1.2"]
Q=json.dumps([{"id":14,"name":"1.1","type_id":3,"deleted":0},{"id":15,"name":"1.2","type_id":3,"deleted":0}])
def clock(i):return f"{i//2%24:02d}:{i%2*30:02d}:00"
T=json.dumps([{"id":i+1,"start":clock(i),"end":clock(i+1)} for i in range(48)])
def mk_row(slot=1,q=14,kind="OFF",stamp="2026-12-30T19:11:25Z"):
    return {"outage_schedule_id":243,"time_series_id":slot,"outage_queue_id":q,"type":kind,"updated_at":stamp}
def mk_active(rows,**kw):
    record={"id":243,"from":"2026-12-29T22:00:00Z","to":"2026-12-30T21:59:00Z","series":rows}
    record.update(kw)
    return json.dumps([record])
def lv(identifier,html):
    return json.dumps({"id":identifier,"rawHtml":html,"rawMobileHtml":""})
LV=lv(238,"<p>Інформація станом на 21:00 30.12.2026</p><p>Група 1.1. Електроенергії немає з 20:00 до 21:30.</p>")
class RegionalTests(unittest.TestCase):
    def mk(self,data):return parse_mykolaiv(data,mk_queues(Q,GROUPS),mk_times(T),NOW)
    def test_live_shape_missing_never_inferred_on(self):
        data=self.mk(mk_active([mk_row(),mk_row(2,kind="SURE_OFF"),mk_row(3,kind="PROBABLY_OFF"),mk_row(4,kind="POSSIBLE_OUTAGE"),mk_row(5,kind="ENABLE")]))
        row=data["fact"]["data"][DAY]["GPV1.1"]
        self.assertEqual([row[str(i)] for i in range(1,5)],["s22","s33","s10","s00"])
        self.assertEqual(coverage(data,GROUPS,NOW),5)
        data["checkedAt"]=int(NOW.timestamp())
        summary=status_summary(data,GROUPS,NOW)
        self.assertEqual(summary["knownHalfHoursToday"],5)
        self.assertEqual(summary["today"],"partial")
        self.assertEqual(summary["mode"],"scheduled")
    def test_registry_is_operator_defined_not_guessed(self):
        changed=json.loads(T);changed[0]["id"]=100
        data=parse_mykolaiv(mk_active([mk_row(100)]),mk_queues(Q,GROUPS),mk_times(json.dumps(changed)),NOW)
        self.assertEqual(data["fact"]["data"][DAY]["GPV1.1"]["1"],"s20")
    def test_conflicts_and_unknown_types(self):
        d=self.mk(mk_active([mk_row(kind="POSSIBLE_OUTAGE"),mk_row(kind="SURE_OFF"),mk_row(2,kind="NEW_STATE")]))
        self.assertEqual(d["fact"]["data"][DAY]["GPV1.1"]["1"],"s20")
    def test_wrong_date_empty_future_or_invalid_not_emergency(self):
        cases=(mk_active([]),mk_active([mk_row()],**{"from":"2026-12-28T22:00:00Z","to":"2026-12-29T21:59:00Z"}),
               mk_active([mk_row(stamp="2026-12-31T12:00:00Z")]),mk_active([mk_row(99)]))
        for payload in cases:
            with self.subTest(payload=payload),self.assertRaises(SourceRejected):self.mk(payload)
    def test_malformed_registry(self):
        with self.assertRaises(SourceRejected):mk_times("[]")
        with self.assertRaises(SourceRejected):mk_queues(json.dumps([{"id":1,"name":"1.1","type_id":3},{"id":1,"name":"1.2","type_id":3}]),GROUPS)
    def test_lviv_empty_and_wrong_date(self):
        with self.assertRaisesRegex(SourceRejected,"schedule_not_published"):
            parse_lviv(lv(238,""),lv(256,""),GROUPS,NOW)
        with self.assertRaisesRegex(SourceRejected,"wrong_schedule_day"):
            parse_lviv(lv(238,"<p>Графік на 29.12.2026</p><p>Інформація станом на 21:00 30.12.2026</p>"),None,GROUPS,NOW)
    def test_lviv_explicit_intervals_and_unknown_rest(self):
        data=parse_lviv(LV,lv(256,""),GROUPS,NOW)
        row=data["fact"]["data"][DAY]["GPV1.1"]
        self.assertEqual(row["21"],"s22")
        self.assertEqual(row["22"],"s20")
        self.assertEqual(row["1"],"s00")
        self.assertEqual(data["sourceId"],"engine:lviv")
    def test_chernivtsi_date_group_and_explicit_cells(self):
        page='<div id="gsv_t"><div><b>30.12.2026</b><a href="?next">31.12.2026</a></div></div><div id="gsv_a"><b>21:00</b></div>'
        page+='<div id="inf1" data-id="1">'+''.join('<u>'+v+'</u>' for v in ["з","в","мз","?"]+["з"]*44)+'</div>'
        data=parse_chernivtsi(page,page,["1","2"],NOW)
        self.assertEqual(data["fact"]["data"][DAY]["GPV1"]["1"],"s12")
        self.assertEqual(data["fact"]["data"][DAY]["GPV1"]["2"],"s30")
        self.assertEqual(list(data["fact"]["data"]),[DAY])
        with self.assertRaisesRegex(SourceRejected,"invalid_group_length"):
            parse_chernivtsi(page.replace("<u>?</u>",""),None,["1"],NOW)
    def test_chernivtsi_wrong_group_identity(self):
        page='<div id="gsv_t"><b>30.12.2026</b></div><div id="gsv_a"><b>21:00</b></div><div id="inf1" data-id="2">'+('<u>з</u>'*48)+'</div>'
        with self.assertRaisesRegex(SourceRejected,"schedule_not_published"):
            parse_chernivtsi(page,None,["1"],NOW)
    def test_publication_gap_does_not_trip_transport_breaker(self):
        from source_breaker import SourceBreaker
        clock=[0]
        breaker=SourceBreaker(clock=lambda:clock[0])
        for _ in range(5):breaker.record_result("lviv-oe","lviv","schedule_not_published")
        self.assertTrue(breaker.allowed("lviv-oe","lviv"))
        for _ in range(3):breaker.record_result("lviv-oe","lviv","http_503")
        self.assertFalse(breaker.allowed("lviv-oe","lviv"))
        clock[0]=901
        self.assertTrue(breaker.allowed("lviv-oe","lviv"))
        breaker.record_result("lviv-oe","lviv","incomplete_coverage")
        self.assertTrue(breaker.allowed("lviv-oe","lviv"))
    def test_lviv_tomorrow_bad_does_not_erase_today(self):
        d=parse_lviv(LV,lv(256,"<p>broken</p>"),GROUPS,NOW)
        self.assertEqual(list(d["fact"]["data"]),[DAY])

class HTTPScenarioTests(unittest.IsolatedAsyncioTestCase):
    async def asyncSetUp(self):
        self.calls=[]
        async def route(request):
            path=request.path;self.calls.append(path)
            if path=="/robots.txt":return web.Response(text="User-agent: *\nDisallow:")
            if path=="/redirect":raise web.HTTPFound("/forbidden")
            if path=="/forbidden":return web.Response(status=403)
            if path=="/limit":return web.Response(status=429)
            if path=="/large":return web.Response(body=b"x"*100)
            if path=="/bad-encoding":return web.Response(body=b"\xff")
            if path=="/slow":await asyncio.sleep(.2);return web.Response(text="ok")
            payload={"/api/outage-queue/by-type/3":Q,"/api/schedule/time-series":T,
                     "/api/v2/schedule/active":mk_active([mk_row()]),
                     "/api/menu_items/238":LV,"/api/menu_items/256":lv(256,"")}.get(path)
            return web.Response(text=payload) if payload is not None else web.Response(status=404)
        app=web.Application();app.router.add_get("/{tail:.*}",route)
        self.runner=web.AppRunner(app);await self.runner.setup()
        site=web.TCPSite(self.runner,"127.0.0.1",0);await site.start()
        port=site._server.sockets[0].getsockname()[1]
        self.base=f"http://127.0.0.1:{port}"
        self.session=ClientSession(timeout=ClientTimeout(total=.1))
        ROBOTS.clear();REFERENCE_CACHE.clear()
    async def asyncTearDown(self):
        await self.session.close();await self.runner.cleanup();ROBOTS.clear();REFERENCE_CACHE.clear()
    async def test_transport_failures_and_size(self):
        for path,code in (("/redirect","http_302"),("/forbidden","http_403"),("/limit","http_429"),("/large","oversized_response")):
            with self.assertRaisesRegex(SourceRejected,code):await read_bounded(self.session,self.base+path,32)
        self.assertEqual(self.calls.count("/forbidden"),1) # redirect was not followed
        with self.assertRaises(UnicodeError):await read_bounded(self.session,self.base+"/bad-encoding")
        with self.assertRaises(asyncio.TimeoutError):await read_bounded(self.session,self.base+"/slow")
    async def test_complete_adapter_path_through_real_http_and_cached_registry(self):
        from urllib.parse import urlsplit
        outer=self
        class FixtureSession:
            # Only tests redirect approved URLs to a local fixture server.
            def get(self,url,**kwargs):return outer.session.get(outer.base+urlsplit(url).path,**kwargs)
        session=FixtureSession()
        for region in ("mykolaiv-oe","lviv-oe"):
            key,_,url=sources(region)[0]
            data=await fetch(session,region,key,url,GROUPS,NOW)
            self.assertEqual(data["regionId"],region)
        key,_,url=sources("mykolaiv-oe")[0]
        await fetch(session,"mykolaiv-oe",key,url,GROUPS,NOW)
        self.assertEqual(self.calls.count("/api/outage-queue/by-type/3"),1)
        self.assertEqual(self.calls.count("/api/schedule/time-series"),1)
        self.assertEqual(self.calls.count("/api/v2/schedule/active"),2)
