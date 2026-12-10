import unittest
from datetime import datetime, timedelta
from types import SimpleNamespace as S
from normalize import KYIV, normalize, slots, should_replace, observation_stamp, timestamp

NOW=datetime(2026,12,7,10,0,tzinfo=KYIV)
DAY=NOW.date()
class ScheduleTests(unittest.TestCase):
    def test_empty_published_day(self):
        self.assertEqual(set(slots(DAY,[]).values()),{"s11"})
    def test_half_hour(self):
        start=NOW
        self.assertEqual(slots(DAY,[S(start=start,end=start+timedelta(minutes=30),possible=False)])["11"],"s21")
    def test_mixed(self):
        self.assertEqual(slots(DAY,[S(start=NOW,end=NOW+timedelta(minutes=30),possible=False),S(start=NOW+timedelta(minutes=30),end=NOW+timedelta(hours=1),possible=True)])["11"],"s23")
    def test_partial_is_not_power_on(self):
        self.assertEqual(slots(DAY,[S(start=NOW,end=NOW+timedelta(minutes=15),possible=False)])["11"],"s31")
    def test_unknown(self):
        day=S(groups={},unknown={"1.1":"Emergency"},notes=[],image_url=None,updated_at=None)
        d=normalize("test",{DAY:day},"test",NOW)
        self.assertEqual(next(iter(d["fact"]["data"].values()))["GPV1.1"]["1"],"s00")
        self.assertEqual(d["fact"]["update"],"")
    def test_older_rejected(self):
        def make(dt):
            day=S(groups={"1.1":()},unknown={},notes=[],image_url=None,updated_at=dt)
            return normalize("test",{DAY:day},"test",NOW)
        self.assertFalse(should_replace(make(NOW),make(NOW-timedelta(hours=1)),NOW))
    def test_observation_for_untimestamped_operator(self):
        day=S(groups={"1.1":()},unknown={},notes=[],image_url=None,updated_at=None)
        first=observation_stamp(normalize("mykolaiv-oe",{DAY:day},"official",NOW),None,NOW)
        self.assertEqual(first["publicationKind"],"observed")
        self.assertEqual(timestamp(first),NOW.timestamp())
        later=NOW+timedelta(minutes=5)
        second=observation_stamp(normalize("mykolaiv-oe",{DAY:day},"official",later),first,later)
        self.assertEqual(timestamp(second),timestamp(first))
        changed=S(groups={"1.1":(S(start=NOW,end=NOW+timedelta(hours=1),possible=False),)},unknown={},notes=[],image_url=None,updated_at=None)
        third=observation_stamp(normalize("mykolaiv-oe",{DAY:changed},"official",later),second,later)
        self.assertEqual(timestamp(third),later.timestamp())
    def test_explicit_publication_preserved(self):
        day=S(groups={"1.1":()},unknown={},notes=[],image_url=None,updated_at=NOW-timedelta(minutes=20))
        result=observation_stamp(normalize("test",{DAY:day},"official",NOW),None,NOW)
        self.assertNotIn("publicationKind",result)
        self.assertEqual(timestamp(result),(NOW-timedelta(minutes=20)).timestamp())
    def test_no_fabricated_tomorrow(self):
        day=S(groups={"1.1":()},unknown={},notes=[],image_url=None,updated_at=NOW)
        d=normalize("test",{DAY:day},"test",NOW)
        self.assertEqual(len(d["fact"]["data"]),1)

if __name__=="__main__":
    unittest.main()
