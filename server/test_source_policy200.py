import unittest
from datetime import datetime, timedelta
from normalize import KYIV
from source_policy200 import complete_operator_day

class SourcePolicyTests(unittest.TestCase):
    def test_only_complete_direct_day(self):
        now=datetime(2026,12,29,10,tzinfo=KYIV)
        key=str(int(now.replace(hour=0).timestamp()))
        hours={str(h):"s11" for h in range(1,25)}
        data={"sourceKind":"operator","fact":{"data":{key:{"GPV5.2":dict(hours)}}}}
        self.assertTrue(complete_operator_day(data,["5.2"],now))
        self.assertFalse(complete_operator_day(data,["5.2","5.1"],now))
        data["fact"]["data"][key]["GPV5.2"]["8"]="s00"
        self.assertFalse(complete_operator_day(data,["5.2"],now))
        data["fact"]["data"][key]["GPV5.2"]=hours
        tomorrow=str(int((now.replace(hour=0)+timedelta(days=1)).timestamp()))
        previous={"fact":{"data":{tomorrow:{"GPV5.2":dict(hours)}}}}
        self.assertFalse(complete_operator_day(data,["5.2"],now,previous))
        data["fact"]["data"][tomorrow]={"GPV5.2":dict(hours)}
        self.assertTrue(complete_operator_day(data,["5.2"],now,previous))
        data["sourceKind"]="public-mirror"
        self.assertFalse(complete_operator_day(data,["5.2"],now))
        self.assertFalse(complete_operator_day(data,[],now))
