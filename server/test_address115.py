import unittest
from types import SimpleNamespace as S
from address115 import resolve_exact,canonical

class Fake:
    steps=[S(prompt="Оберіть дільницю",in_label=False,browse=True,house=False),S(prompt="Населений пункт",in_label=True,browse=True,house=False),S(prompt="Назва вулиці",in_label=True,browse=True,house=False),S(prompt="Номер будинку",in_label=True,browse=True,house=True)]
    async def options(self,http,path,q):
        return [[S(id="d1",label="Дільниця")],[S(id="c1",label="Тестове")],[S(id="s1",label="вул. Тестова")],[S(id="h1",label="12-А"),S(id="h2",label="12")]][len(path)]
    async def resolve(self,http,path):
        assert path==["d1","c1","s1","h1"]
        return S(groups=("5.2",),reason=None)

class ExactTests(unittest.IsolatedAsyncioTestCase):
    async def test_district(self):
        fake=Fake()
        self.assertIn("districts",await resolve_exact(fake,None,"Тестове","Тестова","12-А"))
        result=await resolve_exact(fake,None,"Тестове","Тестова","12-А","d1")
        self.assertEqual(result["groups"],["5.2"])
        self.assertEqual(result["path"],["d1","c1","s1","h1"])
        self.assertIn("error",await resolve_exact(fake,None,"Тестове","Тестова","12А","d1"))
        self.assertIn("error",await resolve_exact(fake,None,"Тестове","Тестова","12-А","invalid"))
    def test_house_separator_not_guessed(self):
        self.assertNotEqual(canonical("12-А",True),canonical("12А",True))
