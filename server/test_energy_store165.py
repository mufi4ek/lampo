import tempfile
import unittest
from pathlib import Path
from datetime import datetime,timezone,timedelta
from energy_store165 import EnergyStore

class StoreTests(unittest.TestCase):
    def test_persistence_stale_and_failure(self):
        with tempfile.TemporaryDirectory() as tmp:
            p=Path(tmp)/"energy.sqlite"; store=EnergyStore(p)
            now=datetime(2020,1,2,tzinfo=timezone.utc)
            row=dict(id="fixture",source="ukrenergo",url="https://ua.energy/example",kind="restriction",title="Synthetic",published="2020-01-01T12:00:00Z",expires="2020-01-03T00:00:00Z")
            store.replace("ukrenergo",[row],now=now)
            with self.assertRaises(ValueError):store.replace("ukrenergo",[dict(row,url="https://example.invalid")],now=now)
            state=EnergyStore(p).status(now=now)
            self.assertEqual(len(state["events"]),1)
            self.assertEqual(state["sources"]["minenergy"]["state"],"unknown")
            self.assertEqual(store.status(now=now+timedelta(hours=7))["events"],[])
            self.assertEqual(store.status(now=now+timedelta(hours=7))["sources"]["ukrenergo"]["state"],"stale")
            with self.assertRaises(ValueError):store.replace("ukrenergo",[],now=now-timedelta(minutes=1))
            store.replace("ukrenergo",[],now=now+timedelta(minutes=1))
            self.assertEqual(store.status(now=now+timedelta(minutes=1))["events"],[])
