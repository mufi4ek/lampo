"""New owned adapters exercised with synthetic structures, not captured schedules."""
import unittest
from datetime import datetime,timedelta
from unittest.mock import AsyncMock,patch
from normalize import KYIV,observation_stamp
from data_engine import SourceRejected,day_key,fetch,approved_read
from regional09 import *
from coverage09 import coverage,area_index,AREA
from reliability import status_summary

NOW=datetime(2027,1,1,17,30,tzinfo=KYIV)
DAY=day_key(NOW.date())
def article(ident,headline,rows):
    return f'<article id="post-{ident}"><h2>{headline}</h2><div class="content"><p>{MARKER}</p><p>{rows}</p></div></article>'
def zoe(ident,clock,rows,day="1 СІЧНЯ"):
    return article(ident,f"ОНОВЛЕНО ГПВ НА {day} ПО ЗАПОРІЗЬКІЙ ОБЛАСТІ (оновлено {clock})",rows)
def rivne(values,day="01.01.2027"):
    return '<table><tr><th>Підчерга</th>'+''.join(f"<th>{g}</th>" for g in GROUPS)+'</tr><tr><td>'+day+'</td>'+''.join(f"<td>{x}</td>" for x in values)+'</tr></table><p>Оновлено: 01.01.2027 16:30</p>'
def poe(day="1 січня 2027 року",update="1 січня 2027 16:32",change=False):
    def cell(tag,g,i,state):
        def c(j):return f"{j//2:02d}:{j%2*30:02d}"
        return f'<{tag} class="gpv-c gpv-s{state}" title="{g}: {c(i)}–{c(i+1)} — {POE_LABELS[state]}"></{tag}>'
    horizontal=''.join(cell("td",g,i,"2" if i==0 else "1") for g in GROUPS for i in range(48))
    vertical=''.join(cell("div",g,i,"3" if change and i==0 and g=="1.1" else "2" if i==0 else "1") for g in GROUPS for i in range(48))
    return f'<div class="gpvinfodetail"><b>{day}</b><table class="gpv-table">{horizontal}</table><table class="gpv-vtable">{vertical}</table><div>Оновлено: {update}</div></div>'

class Regional09(unittest.TestCase):
    def test_zoe_latest_full_list(self):
        d=parse_zoe(zoe(5,"16:44","1.2: 20:30–24:00")+zoe(4,"15:00","1.1: 02:00–05:00"),GROUPS,NOW)
        self.assertEqual(d["fact"]["data"][DAY]["GPV1.1"]["3"],"s11")
        self.assertEqual(d["fact"]["data"][DAY]["GPV1.2"]["21"],"s12")
        self.assertEqual(d["dayPublications"][DAY]["postId"],5)
        self.assertEqual(d["fact"]["update"],"01.01.2027 16:44")
    def test_zoe_no_fallback_to_older_malformed_latest(self):
        for body in ("1.1: 13:99–15:00","1.1: 13:00–15:00<br>1.1: 16:00–17:00","1.1: 13:00–15:00<br>неочікуваний текст"):
            with self.subTest(body=body),self.assertRaises(SourceRejected):
                parse_zoe(zoe(4,"15:00","1.1: 02:00–05:00")+zoe(5,"16:44",body),GROUPS,NOW)
    def test_zoe_partial_or_forecast_not_confused(self):
        page=zoe(5,"16:44","1.2: 20:30–24:00")+article(6,"ПРОГНОЗ ГПВ НА 2 СІЧНЯ 2027 РОКУ","1.1: 00:00–24:00")
        page+=article(7,"ОНОВЛЕНО ГПВ НА 1 СІЧНЯ ПО ЗАПОРІЗЬКІЙ ОБЛАСТІ (для частини області)","1.1: 00:00–24:00")
        d=parse_zoe(page,GROUPS,NOW);self.assertEqual(list(d["fact"]["data"]),[DAY])
        self.assertEqual(d["dayPublications"][DAY]["postId"],5)
    def test_zoe_initial_observed_stamp_not_fabricated(self):
        raw=article(5,"1 СІЧНЯ ПО ЗАПОРІЗЬКІЙ ОБЛАСТІ ДІЯТИМУТЬ ГПВ","1.2: 20:30–24:00")
        d=parse_zoe(raw,GROUPS,NOW);self.assertEqual(d["fact"]["update"],"")
        first=observation_stamp(d,None,NOW)
        second=observation_stamp(parse_zoe(raw,GROUPS,NOW),first,NOW+timedelta(minutes=5))
        self.assertEqual(first["fact"]["update"],second["fact"]["update"])
        self.assertEqual(second["publicationKind"],"observed")
    def test_rivne_waiting_is_unknown(self):
        d=parse_rivne(rivne(["01:00–03:30","Очікується"]+["Очікується"]*10),GROUPS,NOW)
        self.assertEqual(d["fact"]["data"][DAY]["GPV1.1"]["4"],"s21")
        self.assertNotIn("GPV1.2",d["fact"]["data"][DAY])
        with self.assertRaisesRegex(SourceRejected,"schedule_not_published"):parse_rivne(rivne(["Очікується"]*12),GROUPS,NOW)
    def test_rivne_wrong_date_and_malformed_rows(self):
        with self.assertRaises(SourceRejected):parse_rivne(rivne(["01:00–03:30"]*12,"31.12.2026"),GROUPS,NOW)
        with self.assertRaises(SourceRejected):parse_rivne(rivne(["01:00–03:30"]*11),GROUPS,NOW)
    def test_poltava_both_grids_complete(self):
        d=parse_poltava(poe(),None,GROUPS,NOW)
        self.assertEqual(d["fact"]["data"][DAY]["GPV1.1"]["1"],"s21")
        self.assertEqual(d["fact"]["update"],"01.01.2027 16:32")
        d["checkedAt"]=int(NOW.timestamp())
        self.assertEqual(status_summary(d,GROUPS,NOW)["knownHalfHoursToday"],576)
    def test_poltava_conflict_and_incomplete_rejected(self):
        for raw in (poe(change=True),poe().replace("1.1: 00:00–00:30","1.1: 00:30–01:00",1)):
            with self.assertRaises(SourceRejected):parse_poltava(raw,None,GROUPS,NOW)
    def test_poltava_tomorrow_block_never_today(self):
        tomorrow=poe(day="2 січня 2027 року")
        with self.assertRaises(SourceRejected):parse_poltava(tomorrow,None,GROUPS,NOW)
        d=parse_poltava(poe()+tomorrow,tomorrow,GROUPS,NOW)
        self.assertEqual(len(d["fact"]["data"]),2)
    def test_area_is_not_operator_coverage(self):
        self.assertNotEqual(AREA["kyiv"],AREA["kyiv-region"])
        self.assertEqual(area_index(["dnipro","cek"]),[{"areaKey":"UA-12","operators":["cek","dnipro"]}])
        self.assertEqual(coverage("kyiv",GROUPS,None,NOW,True,True)["state"],"configured-unverified")
        self.assertEqual(coverage("crimea",GROUPS,None,NOW,False,False)["state"],"not-configured")
        self.assertIsNone(coverage("unknown",GROUPS,None,NOW,False,False)["areaKey"])
    def test_interval_reject_overlap_and_ambiguous_midnight(self):
        for value in ("00:00–00:00","01:00–03:00,02:30–04:00","24:00–01:00"):
            with self.assertRaises(ValueError):intervals(value)

class Transport09(unittest.IsolatedAsyncioTestCase):
    async def test_post_exact_endpoint_only(self):
        with self.assertRaisesRegex(SourceRejected,"unknown_source"):
            await approved_read(None,ZOE_URL,schedule_day=NOW.date())
    async def test_poltava_fetch_queries_two_dates(self):
        with patch("data_engine.approved_read",new=AsyncMock(side_effect=[poe(),poe(day="2 січня 2027 року")])) as read:
            data=await fetch(None,"poltava-oe","engine:poltava",POE_URL,GROUPS,NOW)
            self.assertEqual([c.kwargs["schedule_day"] for c in read.await_args_list],[NOW.date(),NOW.date()+timedelta(days=1)])
            self.assertEqual(len(data["fact"]["data"]),2)
