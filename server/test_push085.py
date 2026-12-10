import unittest
from datetime import datetime,timedelta
from normalize import KYIV,STAMP
from push import leads,clean_pref,events,describe_change

NOW=datetime(2026,12,8,10,0,tzinfo=KYIV)
GROUP="GPV5.2"
def data(today,tomorrow=None):
    days={}
    for n,cells in enumerate((today,tomorrow)):
        if cells is None:continue
        date=NOW.date()+timedelta(days=n)
        key=str(int(datetime.combine(date,datetime.min.time(),KYIV).timestamp()))
        days[key]={GROUP:{str(i+1):"s"+cells[i*2:i*2+2] for i in range(24)}}
    return {"regionId":"kyiv-region","fact":{"update":NOW.strftime(STAMP),"data":days},"lastUpdateStatus":{"ok":True},"checkedAt":int(NOW.timestamp())}
def prefs(**kw):
    return clean_pref({"region":"kyiv-region","group":GROUP,"multi":True,"before":True,"minutes":15,"leads":[5,15,60],**kw})
class Push085Tests(unittest.TestCase):
    def test_leads_and_legacy(self):
        self.assertEqual(leads({"leads":[60,5,15,15,-1,181,True,"10"]}),[5,15,60])
        self.assertEqual(leads({"minutes":30}),[30])
        self.assertEqual(leads({"leads":[1,2,3,4,5,6]}),[1,2,3,4,5])
        self.assertNotIn("multi",clean_pref({"region":"x","group":GROUP,"minutes":30}))
    def test_multi_and_charge(self):
        today="1"*22+"2"*6+"1"*20
        result=list(events(data(today),None,prefs(charge=True,chargeDuration=180,chargeLead=60),NOW))
        self.assertIn("before",[x[0] for x in result])
        self.assertIn("charge",[x[0] for x in result])
        before=next(x for x in result if x[0]=="before")
        self.assertTrue(before[1].endswith(":60"))
        later=NOW+timedelta(minutes=45)
        self.assertTrue(next(x for x in events({**data(today),"checkedAt":int(later.timestamp())},None,prefs(),later) if x[0]=="before")[1].endswith(":15"))
    def test_cancel_and_tomorrow(self):
        old=data("1"*24+"2"*4+"1"*20)
        updated=data("1"*48,"1"*48)
        kinds=[x[0] for x in events(updated,old,prefs(cancel=True,tomorrow=True),NOW)]
        self.assertIn("cancel",kinds)
        self.assertIn("tomorrow",kinds)
        uncertain=data("1"*24+"0"*4+"1"*20)
        self.assertNotIn("cancel",[x[0] for x in events(uncertain,old,prefs(cancel=True),NOW)])
        self.assertNotIn("tomorrow",[x[0] for x in events(updated,updated,prefs(tomorrow=True),NOW)])
    def test_stale_suspended(self):
        d=data("1"*22+"2"*6+"1"*20)
        d["checkedAt"]-=1900
        self.assertEqual(list(events(d,None,prefs(),NOW)),[])
        d["checkedAt"]=int(NOW.timestamp())
        d["attention"]={"text":"Через екстрені відключення графіки не діють."}
        self.assertEqual(list(events(d,None,prefs(),NOW)),[])

    def test_detailed_change_and_combined_cancel(self):
        a="1"*28+"2"*4+"1"*16
        b="1"*28+"2"*8+"1"*12
        summary=describe_change(a,b,0)
        self.assertIn("продовжено",summary)
        self.assertIn("14:00–16:00",summary)
        self.assertIn("14:00–18:00",summary)
        self.assertIn("+120",summary)
        self.assertIn("перенесено",describe_change(a,"1"*30+"2"*4+"1"*14,0))
        self.assertEqual(describe_change(a,"0"*48,0),"")
        self.assertEqual(describe_change(a,b,36),"")
        result=list(events(data("1"*48),data(a),prefs(changes=True,cancel=True),NOW))
        self.assertIn("change",[x[0] for x in result])
        self.assertNotIn("cancel",[x[0] for x in result])
        self.assertIn("скасовано",next(x[3] for x in result if x[0]=="change"))
