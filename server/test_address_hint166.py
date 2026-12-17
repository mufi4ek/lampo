import unittest
import tempfile
from pathlib import Path
from datetime import date
from address_index160 import AddressIndex
from address_hint166 import historical_hint

class HistoricalHintTests(unittest.TestCase):
    def test_hint_never_verified(self):
        with tempfile.TemporaryDirectory() as tmp:
            p=Path(tmp)/"index.sqlite"; ix=AddressIndex(p);ix.initialize()
            row=dict(city="Носівка",street="Тестова",house="1-А",locality_id="fixture",group="GPV3.2")
            ix.replace_region("chernihiv-oe",[row],source="https://example.invalid/fixture",verified="2020-01-01",expires="2020-02-01")
            def hint(house="1-А",day=date(2020,3,1)):
                return historical_hint(p,"chernihiv-oe","Носівка","Тестова",house,today=day)
            self.assertEqual(hint()["suggestedGroup"],"GPV3.2")
            self.assertTrue(hint()["requiresConfirmation"])
            self.assertFalse(hint()["addressChecked"])
            self.assertNotIn("group",hint())
            self.assertEqual(hint("1А")["status"],"unknown")
            self.assertEqual(hint(day=date(2020,1,15))["status"],"unknown")
            self.assertEqual(ix.lookup("chernihiv-oe","Носівка","Тестова","1-А",today=date(2020,3,1))["status"],"unknown")
