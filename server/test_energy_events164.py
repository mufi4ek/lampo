import unittest
from datetime import datetime,timezone
from energy_events164 import normalize,active_events

class EnergyTests(unittest.TestCase):
    def setUp(self):
        self.now=datetime(2020,1,2,tzinfo=timezone.utc)
        self.row=dict(id="fixture",source="ukrenergo",url="https://ua.energy/example",kind="restriction",title="Synthetic fixture",published="2020-01-01T12:00:00Z",expires="2020-01-03T00:00:00Z")
    def test_scope_and_dedup(self):
        events=active_events([self.row,self.row],now=self.now)
        self.assertEqual(len(events),1)
        self.assertFalse(events[0]["affectsHouseSchedule"])
        self.assertEqual(events[0]["scope"],"national")
    def test_invalid(self):
        for changes in [dict(url="https://ua.energy.example.org/x"),dict(published="2020-01-01T12:00:00"),dict(kind="other"),dict(expires="2020-02-01T00:00:00Z")]:
            with self.assertRaises(ValueError):normalize(dict(self.row,**changes),now=self.now)
        with self.assertRaises(ValueError):active_events([self.row,dict(self.row,title="conflict")],now=self.now)
    def test_expired(self):
        self.assertEqual(active_events([self.row],now=datetime(2020,1,4,tzinfo=timezone.utc)),[])
