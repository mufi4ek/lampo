"""Regression fixtures, not captured live operator responses."""
import json
import tempfile
import unittest
from datetime import datetime, timedelta
from pathlib import Path
from data_engine import parse_dtek, rank_candidates, candidate_error, day_key, SourceRejected
from reliability import confirmed_suspension, status_summary
from normalize import KYIV, STAMP, has_today
from regional_cache import RegionalCache
from feeds import convert

NOW=datetime(2026,12,30,12,0,tzinfo=KYIV)
DAY=day_key(NOW.date())
TOMORROW=day_key(NOW.date()+timedelta(days=1))
GROUPS=("5.1","5.2")
TEXT="Екстрені відключення. Графіки не діють."

def hours(value="yes"):
    return {str(i):value for i in range(1,25)}

def page(days, update=NOW, field="update"):
    return "DisconSchedule.fact = "+json.dumps({field:update.strftime(STAMP),"data":days})+";"

def notice(text=TEXT, update=NOW):
    return "DisconSchedule.attention = "+json.dumps({"text":text,"update":update.strftime(STAMP)})+";"

def full(region="kyiv-region"):
    data=parse_dtek(region,page({DAY:{"GPV"+g:hours() for g in GROUPS}}),GROUPS,NOW)
    data["checkedAt"]=int(NOW.timestamp())
    return data

def emergency():
    data=parse_dtek("kyiv-region",notice(),GROUPS,NOW)
    data["checkedAt"]=int(NOW.timestamp())
    return data

class Engine04Tests(unittest.TestCase):
    def test_both_kyiv_regions_and_alternative_timestamp(self):
        for region in ("kyiv","kyiv-region"):
            data=parse_dtek(region,page({DAY:{"GPV5.1":hours("s21")}},field="updateFact"),GROUPS,NOW)
            self.assertEqual(data["regionId"],region)
            self.assertEqual(data["fact"]["data"][DAY]["GPV5.1"]["1"],"s21")

    def test_notice_only_not_missing_schedule(self):
        data=emergency()
        self.assertEqual(data["fact"]["data"],{})
        self.assertTrue(confirmed_suspension(data,NOW))
        self.assertEqual(candidate_error(data,full(),NOW),"")
        self.assertEqual(status_summary(data,GROUPS,NOW)["mode"],"emergency")
        self.assertEqual(status_summary(data,GROUPS,NOW)["today"],"unavailable")

    def test_notice_only_priorities(self):
        data=emergency()
        previous=full()
        mirror={**previous,"sourceOrigin":"third-party-mirror"}
        self.assertEqual(rank_candidates([mirror,data],GROUPS,NOW,previous)[0],data)
        self.assertEqual(candidate_error(mirror,data,NOW),"official_emergency_active")

    def test_undated_or_expired_or_local_notice_never_emergency(self):
        for raw in ("DisconSchedule.attention = "+json.dumps({"text":TEXT}),
                    notice(update=NOW-timedelta(hours=7)),
                    notice("Екстрені відключення завершено. Графіки не скасовано."),
                    notice("У разі екстрених відключень графіки не діють."),
                    notice("Екстрені відключення. Графіки не діють на окремих вулицях.")):
            with self.assertRaises(SourceRejected):
                parse_dtek("kyiv-region",raw,GROUPS,NOW)

    def test_stale_mirror_attention_cannot_bypass_cache(self):
        previous=full()
        mirror={**previous,"sourceKind":"dtek-mirror","sourceOrigin":"third-party-mirror",
                "attention":{"text":TEXT},"fact":{"update":NOW.strftime(STAMP),"data":{DAY:{"GPV5.1":hours()}}}}
        self.assertFalse(confirmed_suspension(mirror,NOW))
        self.assertEqual(rank_candidates([mirror],GROUPS,NOW,previous),[])
        with tempfile.TemporaryDirectory() as tmp:
            Path(tmp,"kyiv-region.json").write_text(json.dumps(mirror))
            wire=json.loads(RegionalCache(tmp).wire("kyiv-region",GROUPS,NOW)[0])
            self.assertIsNone(wire["attention"])
            self.assertFalse(wire["scheduleSuspended"])

    def test_half_hour_known_data_not_erased(self):
        previous=full()
        previous["fact"]["data"][DAY]["GPV5.1"]["1"]="s01"
        candidate=full()
        candidate["fact"]["data"][DAY]["GPV5.1"]["1"]="s10"
        self.assertEqual(rank_candidates([candidate],GROUPS,NOW,previous),[])

    def test_status_and_etag_change_without_file_write(self):
        data=full()
        with tempfile.TemporaryDirectory() as tmp:
            Path(tmp,"kyiv-region.json").write_text(json.dumps(data))
            cache=RegionalCache(tmp)
            raw,etag,_=cache.wire("kyiv-region",GROUPS,NOW)
            self.assertEqual(json.loads(raw)["dataStatus"]["mode"],"scheduled")
            raw2,etag2,_=cache.wire("kyiv-region",GROUPS,NOW+timedelta(minutes=31))
            self.assertNotEqual(etag,etag2)
            self.assertEqual(json.loads(raw2)["dataStatus"]["freshness"],"stale")
            self.assertEqual(json.loads(raw2)["dataStatus"]["mode"],"unknown")

    def test_missing_not_emergency_and_partial_not_complete(self):
        data=full()
        self.assertEqual(status_summary(None,GROUPS,NOW)["mode"],"unknown")
        self.assertEqual(status_summary(None,GROUPS,NOW)["freshness"],"unavailable")
        data["fact"]["data"][DAY]["GPV5.1"]["2"]="s00"
        status=status_summary(data,GROUPS,NOW)
        self.assertEqual(status["knownHoursToday"],47)
        self.assertEqual(status["today"],"partial")
        self.assertEqual(status["tomorrow"],"unavailable")

    def test_midnight_drops_yesterday_availability(self):
        data=full()
        now=NOW+timedelta(hours=12,minutes=1)
        self.assertEqual(status_summary(data,GROUPS,now)["today"],"unavailable")
        self.assertEqual(status_summary(data,GROUPS,now)["mode"],"unknown")

    def test_notice_expiry_does_not_turn_into_normal_schedule(self):
        data=emergency()
        now=NOW+timedelta(hours=6)
        data["checkedAt"]=int(now.timestamp())
        self.assertFalse(confirmed_suspension(data,now))
        self.assertEqual(status_summary(data,GROUPS,now)["mode"],"unknown")

    def test_mirror_conversion_drops_advertisement(self):
        data=convert("kyiv-region",{"regionId":"kyiv-region","fact":{"update":NOW.strftime(STAMP),"data":{DAY:{"GPV5.1":hours()}}},"attention":{"text":"advertisement"}},NOW)
        self.assertEqual(data["sourceOrigin"],"third-party-mirror")
        self.assertIsNone(data["attention"])

    def test_bad_day_key_does_not_crash(self):
        self.assertFalse(has_today({"fact":{"data":{"invalid":{}}}},NOW))
        self.assertFalse(has_today(None,NOW))
