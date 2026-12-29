import tempfile, unittest
from pathlib import Path
from reports import Reports, WINDOW
class PublicCountsTests(unittest.TestCase):
    def test_counts_and_trust(self):
        with tempfile.TemporaryDirectory() as d:
            r=Reports(Path(d)/'votes.sqlite',public_counts=True)
            def check(res,on,off,enough):
                self.assertEqual((res['on'],res['off'],res['enough']),(on,off,enough))
                if not enough:self.assertEqual(res['trust'],'insufficient')
            check(r.counts('region','GPV1',100),0,0,False)
            check(r.record('region','GPV1','a'*32,'on',101),1,0,False)
            check(r.record('region','GPV1','a'*32,'on',102),1,0,False)
            check(r.record('region','GPV1','b'*32,'off',103),1,1,False)
            check(r.record('region','GPV1','a'*32,'off',104),0,2,False)
            check(r.record('region','GPV1','c'*32,'off',105),0,3,True)
            check(r.counts('region','GPV2',105),0,0,False)
            check(r.counts('other','GPV1',105),0,0,False)
            check(r.clear('region','GPV1','c'*32,106),0,2,False)
            check(r.counts('region','GPV1',107,epoch='new'),0,0,False)
            r.record('region','GPV1','a'*32,'on',108)
            check(r.counts('region','GPV1',108+WINDOW),0,0,False)
    def test_private_counts_still_hidden(self):
        with tempfile.TemporaryDirectory() as d:
            r=Reports(Path(d)/'house.sqlite',threshold=5)
            self.assertIsNone(r.record('room','GPV1','a'*32,'on',100)['on'])
            self.assertIsNone(r.counts('room','GPV1',101)['off'])
    def test_period_lifetime(self):
        with tempfile.TemporaryDirectory() as d:
            r=Reports(Path(d)/'votes.sqlite',public_counts=True)
            r.record('region','GPV1','a'*32,'off',100,epoch='period',expires=5000)
            self.assertEqual(r.counts('region','GPV1',2000,epoch='period',token='a'*32,expires=5000)['myExpiresAt'],5000)
            self.assertEqual(r.counts('region','GPV1',2000,epoch='period',expires=5000)['off'],1)
            self.assertEqual(r.counts('region','GPV1',5000,epoch='period',expires=5000)['off'],0)
