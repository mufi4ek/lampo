"""Regression tests for independent day versions, not live operator fixtures."""
import unittest
from copy import deepcopy
from datetime import timedelta
from types import SimpleNamespace as S
from test_engine04 import NOW, DAY, TOMORROW, GROUPS, full
from normalize import normalize, observation_stamp, timestamp, STAMP, should_replace
from adaptive_core import compare, select, validate
from data_engine import candidate_error, dated_envelope, SourceRejected
from operational_events import barrier

def candidate(today, tomorrow):
    d=full()
    d["fact"]["data"][TOMORROW]=deepcopy(d["fact"]["data"][DAY])
    d["fact"]["update"]=today.strftime(STAMP)
    d["dayPublications"]={key:{"kind":"published","publishedAt":int(stamp.timestamp())}
                          for key,stamp in ((DAY,today),(TOMORROW,tomorrow))}
    return d

class IndependentDayTests(unittest.TestCase):
    def test_legacy_normalizer_does_not_borrow_tomorrow_timestamp(self):
        def schedule(stamp):
            return S(groups={"5.1":()},unknown={},notes=[],image_url=None,updated_at=stamp)
        d=normalize("kyiv-region",{NOW.date():schedule(NOW-timedelta(hours=2)),
                    NOW.date()+timedelta(days=1):schedule(NOW)},"operator",NOW)
        self.assertEqual(timestamp(d),(NOW-timedelta(hours=2)).timestamp())
        self.assertEqual(d["dayPublications"][TOMORROW]["publishedAt"],int(NOW.timestamp()))
    def test_undated_today_stays_observed(self):
        def schedule(stamp):
            return S(groups={"5.1":()},unknown={},notes=[],image_url=None,updated_at=stamp)
        d=normalize("kyiv-region",{NOW.date():schedule(None),NOW.date()+timedelta(days=1):schedule(NOW)},"operator",NOW)
        self.assertEqual(timestamp(d),0)
        self.assertEqual(observation_stamp(d,None,NOW)["publicationKind"],"observed")
    def test_dated_envelope_uses_today(self):
        today=NOW-timedelta(hours=3)
        rows=candidate(today,NOW)["fact"]["data"]
        d=dated_envelope("kyiv-region","test",rows,{DAY:today,TOMORROW:NOW},NOW,"test")
        self.assertEqual(timestamp(d),today.timestamp())
        with self.assertRaises(SourceRejected):
            dated_envelope("kyiv-region","test",rows,{TOMORROW:NOW},NOW,"test")
    def test_older_tomorrow_revision_rejected(self):
        old=candidate(NOW-timedelta(minutes=5),NOW)
        new=candidate(NOW,NOW-timedelta(minutes=10))
        self.assertEqual(candidate_error(new,old,NOW),"older_than_cache")
    def test_migration_from_global_max(self):
        old=candidate(NOW-timedelta(hours=2),NOW)
        old["fact"]["update"]=NOW.strftime(STAMP)
        new=candidate(NOW-timedelta(hours=1),NOW)
        self.assertTrue(should_replace(old,new,NOW))
        self.assertEqual(candidate_error(new,old,NOW),"")
    def test_equal_tomorrow_only_compared(self):
        a=candidate(NOW-timedelta(hours=2),NOW)
        b=candidate(NOW-timedelta(hours=1),NOW)
        b["fact"]["data"][DAY]["GPV5.1"]["1"]="s22"
        b["fact"]["data"][TOMORROW]["GPV5.1"]["1"]="s22"
        self.assertEqual(compare(a,b,GROUPS,NOW),(96,2))
    def test_different_tomorrow_revision_not_conflict(self):
        a=candidate(NOW,NOW-timedelta(hours=1))
        b=candidate(NOW,NOW)
        b["fact"]["data"][TOMORROW]["GPV5.1"]["1"]="s22"
        self.assertEqual(compare(a,b,GROUPS,NOW),(96,0))
        self.assertEqual(select("kyiv-region",[a,b],GROUPS,NOW,None)[0][0],b)
    def test_reject_invalid_day_metadata(self):
        d=candidate(NOW,NOW)
        d["dayPublications"][DAY]["publishedAt"]=True
        self.assertEqual(validate(d,"kyiv-region",GROUPS,NOW),"invalid_day_publication")
    def test_observation_cannot_clear_uncertain_transition(self):
        d=full();d["publicationKind"]="observed"
        event={"kind":"uncertain","publishedAt":int(NOW.timestamp())-60}
        self.assertEqual(barrier(event,d),"before_operational_transition")
    def test_new_tomorrow_does_not_refresh_unchanged_observed_today(self):
        a=full();a["fact"]["update"]=""
        first=observation_stamp(a,None,NOW)
        b=deepcopy(a);b["fact"]["update"]=""
        b["fact"]["data"][TOMORROW]=deepcopy(b["fact"]["data"][DAY])
        second=observation_stamp(b,first,NOW+timedelta(minutes=5))
        self.assertEqual(timestamp(first),timestamp(second))
    def test_pruning_groups_prunes_orphan_metadata(self):
        from feeds import constrain_groups
        d=candidate(NOW,NOW)
        d["fact"]["data"][TOMORROW]={"GPV9.9":{}}
        constrain_groups(d,"kyiv-region",GROUPS)
        self.assertNotIn(TOMORROW,d["dayPublications"])
        self.assertEqual(validate(d,"kyiv-region",GROUPS,NOW),"")
