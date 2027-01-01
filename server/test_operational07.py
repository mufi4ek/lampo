"""Replay tests from representative public announcement formats; no live assertion."""
import unittest
from copy import deepcopy
from datetime import timedelta
from pathlib import Path
import tempfile
from unittest.mock import AsyncMock,patch
from test_engine04 import NOW,GROUPS,full,emergency
from normalize import STAMP
from reliability import confirmed_suspension,status_summary
from operational_events import classify,parse,barrier,newer,emergency_data
import test_adaptive06

def widget(post,text,when=NOW,handle="dtek_ua",forwarded=False):
    return (f'<div class="tgme_widget_message" data-post="{handle}/{post}">'
            + ('<div class="tgme_widget_message_forwarded_from">X</div>' if forwarded else '')
            + f'<div class="tgme_widget_message_text">{text}</div>'
            + f'<a><time datetime="{when.isoformat()}">12:00</time></a></div>')

def event(kind="emergency",when=NOW,post=501):
    return {"kind":kind,"scope":"region","region":"kyiv-region","publishedAt":int(when.timestamp()),
            "sourceId":"notice:dtek","postId":post,"url":f"https://t.me/dtek_ua/{post}"}

class NoticeTests(unittest.TestCase):
    def test_regions_and_qualified_scope(self):
        self.assertEqual(classify("‼️Київ та Київська область: за командою Укренерго тривають екстрені відключення. Графіки не діють."),(("kyiv","kyiv-region"),"emergency"))
        self.assertEqual(classify("Київщина: у Броварському районі застосовані екстрені відключення"),(("kyiv-region",),"uncertain"))
        self.assertEqual(classify("Київ, а також Броварський та Бучанський райони області: застосовані екстрені відключення"),(("kyiv","kyiv-region"),"uncertain"))
        self.assertEqual(classify("Київ: повертаємось до графіків, екстрені відключення скасовано"),(("kyiv",),"restored"))
        self.assertNotEqual(classify("Київ: можливі екстрені відключення")[1],"emergency")
        self.assertNotEqual(classify("Київ: не повертаємось до графіків")[1],"restored")
        self.assertNotEqual(classify("Київ: екстрені відключення не діють")[1],"emergency")
        self.assertEqual(classify("Інший регіон: екстрені відключення діють"),((),None))
    def test_latest_event_independent_for_each_region(self):
        page=widget(500,"Київ та Київська область: тривають екстрені відключення",NOW-timedelta(minutes=15))
        page+=widget(501,"💡<b>Київ: повертаємось до графіків</b><br>Деталі",NOW)
        events=parse(page,NOW)
        self.assertEqual(events["kyiv"]["kind"],"restored")
        self.assertEqual(events["kyiv-region"]["kind"],"emergency")
    def test_wrong_handle_forward_and_old_future_ignored(self):
        text="Київ: застосовані екстрені відключення"
        page=widget(1,text,NOW-timedelta(hours=7))+widget(2,text,NOW+timedelta(minutes=6))+widget(3,text,forwarded=True)+widget(4,text,handle="fake")+widget(5,"Новини")
        self.assertEqual(parse(page,NOW),{})
        with self.assertRaises(ValueError):parse("<html>access denied</html>",NOW)
    def test_no_replay_after_restoration(self):
        old=event("restored",NOW,502)
        self.assertFalse(newer(event(when=NOW-timedelta(minutes=5)),{"operationalEvent":old}))
        self.assertFalse(newer(event(),{"operationalEvent":{**event(),"kind":"superseded","supersededAt":int(NOW.timestamp())+60}}))
        self.assertTrue(newer(event(post=503),{"operationalEvent":old}))
    def test_emergency_data_and_expiry(self):
        data=emergency_data("kyiv-region",event(),NOW)
        data["checkedAt"]=int(NOW.timestamp())
        self.assertTrue(confirmed_suspension(data,NOW))
        self.assertEqual(status_summary(data,GROUPS,NOW)["mode"],"emergency")
        self.assertFalse(data["fact"]["data"])
        self.assertEqual(status_summary(data,GROUPS,NOW+timedelta(hours=6))["mode"],"unknown")
    def test_restoration_barrier(self):
        old=emergency()
        self.assertEqual(barrier(event("restored"),old),"before_operational_transition")
        data=full();data["fact"]["update"]=(NOW-timedelta(minutes=1)).strftime(STAMP)
        self.assertEqual(barrier(event("restored"),data),"before_operational_transition")
        data["fact"]["update"]=(NOW+timedelta(minutes=1)).strftime(STAMP)
        self.assertEqual(barrier(event("restored"),data),"")
        data["sourceOrigin"]="third-party-mirror"
        self.assertEqual(barrier(event(),data),"official_emergency_active")

class CollectorNoticeTests(unittest.IsolatedAsyncioTestCase):
    setup_refresh=test_adaptive06.RefreshScenarioTests.setup_refresh
    async def test_notice_works_when_all_schedules_fail(self):
        with tempfile.TemporaryDirectory() as root:
            refresh,saved,mirror,op=self.setup_refresh(root,None,None)
            with patch("operational_events.fetch",new=AsyncMock(return_value=event())):
                self.assertTrue(await refresh(None,"kyiv-region",op))
            self.assertTrue(saved[-1]["scheduleSuspended"])
            self.assertEqual(saved[-1]["operationalEvent"]["postId"],501)
            self.assertEqual(mirror.await_count,0)
    async def test_restoration_persisted_even_without_schedule(self):
        with tempfile.TemporaryDirectory() as root:
            prev=emergency_data("kyiv-region",event(when=NOW-timedelta(minutes=10)),NOW)
            refresh,saved,mirror,op=self.setup_refresh(root,None,None,prev)
            with patch("operational_events.fetch",new=AsyncMock(return_value=event("restored",post=502))):
                self.assertFalse(await refresh(None,"kyiv-region",op))
            self.assertFalse(saved[-1]["scheduleSuspended"])
            self.assertEqual(saved[-1]["operationalEvent"]["kind"],"restored")
            self.assertEqual(status_summary(saved[-1],GROUPS,NOW)["mode"],"unknown")
    async def test_restoration_without_previous_snapshot(self):
        with tempfile.TemporaryDirectory() as root:
            refresh,saved,mirror,op=self.setup_refresh(root,None,None)
            with patch("operational_events.fetch",new=AsyncMock(return_value=event("restored"))):
                self.assertFalse(await refresh(None,"kyiv-region",op))
            self.assertEqual(saved[-1]["publicationKind"],"notice")
            self.assertEqual(saved[-1]["operationalEvent"]["kind"],"restored")
            self.assertEqual(status_summary(saved[-1],GROUPS,NOW)["mode"],"unknown")
    async def test_failed_notice_poll_cannot_clear_emergency_with_mirror(self):
        with tempfile.TemporaryDirectory() as root:
            prev=emergency_data("kyiv-region",event(when=NOW-timedelta(minutes=10)),NOW)
            refresh,saved,mirror,op=self.setup_refresh(root,None,full(),prev)
            with patch("operational_events.fetch",new=AsyncMock(side_effect=ValueError("blocked"))):
                self.assertFalse(await refresh(None,"kyiv-region",op))
            self.assertEqual(saved[-1]["operationalEvent"]["kind"],"emergency")
            self.assertFalse(saved[-1]["lastUpdateStatus"]["ok"])
    async def test_newer_restoration_rejects_replayed_old_emergency(self):
        with tempfile.TemporaryDirectory() as root:
            prev=full();prev["operationalEvent"]=event("restored",post=502)
            refresh,saved,mirror,op=self.setup_refresh(root,full(),full(),prev)
            with patch("operational_events.fetch",new=AsyncMock(return_value=event(post=501))):
                self.assertTrue(await refresh(None,"kyiv-region",op))
            self.assertFalse(saved[-1]["scheduleSuspended"])
            self.assertEqual(saved[-1]["operationalEvent"]["kind"],"restored")
