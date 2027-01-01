import unittest
from types import SimpleNamespace as S
from reliability import suspension,revision,checked_at,source_matrix

class ReliabilityTests(unittest.TestCase):
    def test_suspension_explicit(self):
        self.assertTrue(suspension({"attention":{"text":"Через екстрені відключення графіки не діють."}}))
        self.assertFalse(suspension({"attention":{"text":"Аварійні відключення у кількох будинках."}}))
        self.assertFalse(suspension({"attention":{"text":"У разі аварійних відключень графіки можуть не діяти."}}))
        self.assertFalse(suspension({"attention":{"text":"Екстрені відключення завершено. Графіки не скасовано."}}))
    def test_revision(self):
        data={"regionId":"kyiv-region","fact":{"data":{"1":{"GPV5.2":{"1":"yes"}}}},"lastUpdateStatus":{"ok":True},"checkedAt":100}
        rev=revision(data)
        data["checkedAt"]=200
        self.assertEqual(revision(data),rev)
        self.assertEqual(checked_at(data),200)
        data["lastUpdateStatus"]={"ok":False}
        self.assertNotEqual(revision(data),rev)
    def test_same_operator_only(self):
        op=S(sources=[S(name="official",fetch=lambda:None,official=True)])
        feeds={"kyiv":("url","kyiv","DTEK")}
        self.assertEqual(source_matrix("kyiv",op,feeds,{"kyiv"}),[{"kind":"operator","name":"ДТЕК · Lampo"},{"kind":"operator","name":"official"},{"kind":"notice","name":"ДТЕК · офіційний Telegram"},{"kind":"mirror","name":"DTEK"},{"kind":"mirror","name":"Світлобот · https://svitlobot.in.ua"}])
        self.assertEqual(source_matrix("other",op,feeds,{"kyiv"}),[{"kind":"operator","name":"official"}])
        self.assertEqual(source_matrix("crimea",op,feeds,{"kyiv"}),[])
    def test_no_data(self):
        self.assertFalse(suspension(None))
        self.assertEqual(checked_at(None),0)
        self.assertEqual(revision(None),"")

