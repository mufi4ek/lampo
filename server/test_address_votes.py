import tempfile
import unittest
from pathlib import Path
from address_votes import AddressVotes,TTL

class AddressVotesTest(unittest.TestCase):
    def test_consensus_replacement_and_privacy(self):
        with tempfile.TemporaryDirectory() as folder:
            v=AddressVotes(Path(folder)/"votes.sqlite3")
            k=v.key("test","Тестове","вул. Тестова","12-А")
            self.assertNotEqual(k,v.key("test","Тестове","вул. Тестова","12"))
            self.assertNotEqual(k,v.key("test","Тестове","просп. Тестова","12-А"))
            for i in range(4):
                r=v.query(k,str(i),"vote","GPV5.2",now=100)
                self.assertEqual(r["counts"],{})
                self.assertIsNone(r["recommended"])
            r=v.query(k,"4","vote","GPV5.2",now=100)
            self.assertEqual(r["recommended"],"GPV5.2")
            r=v.query(k,"4","vote","GPV5.1",now=101)
            self.assertEqual(r["total"],5)
            self.assertEqual(r["recommended"],"GPV5.2")
            self.assertEqual(v.query(k,"3","vote","GPV5.1",now=102)["trust"],"conflict")
            self.assertEqual(v.query(k,"4","clear",now=103)["counts"],{})
            self.assertIsNone(v.query(k,None,now=100+TTL+5)["total"])
            with self.assertRaises(PermissionError):v.query(k,None,"vote","GPV5.2")
            self.assertEqual(AddressVotes(Path(folder)/"votes.sqlite3").key("test","Тестове","вул. Тестова","12-А"),k)

    def test_disambiguated_settlement(self):
        from types import SimpleNamespace
        with tempfile.TemporaryDirectory() as folder:
            v=AddressVotes(Path(folder)/"votes.sqlite3")
            c=SimpleNamespace(resolve=lambda city,area: {"id":"gn-123"} if city in ("Тестове","Testove") and area=="Київська область" else None)
            self.assertEqual(v.verified_key(c,"kyiv-region","Тестове","вул. Тестова","12"),v.verified_key(c,"kyiv-region","Testove","вул. Тестова","12"))
            with self.assertRaises(ValueError):v.verified_key(c,"kyiv-region","Неоднозначне","вул. Тестова","12")
