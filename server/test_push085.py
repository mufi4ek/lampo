import unittest
from datetime import datetime,timedelta
from normalize import KYIV,STAMP
from push import leads,clean_pref,events,describe_change,compare_change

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
    def test_cancel_preference_and_tomorrow_details(self):
        previous=data("1"*24+"2"*4+"1"*20)
        current=data("1"*48,"1"*28+"2"*4+"1"*16)
        result=list(events(current,previous,prefs(changes=True,cancel=False,tomorrow=True),NOW))
        self.assertFalse(any(x[0] in ("change","cancel") for x in result))
        note=next(x for x in result if x[0]=="tomorrow")
        self.assertIn("Зі світлом: 22 год",note[3])
        self.assertIn("Без світла: 2 год",note[3])
        self.assertIn("14:00–16:00",note[3])
        result=list(events(current,previous,prefs(changes=False,cancel=True),NOW))
        self.assertIn("Більше світла на 2 год",next(x[3] for x in result if x[0]=="cancel"))
    def test_stale_suspended(self):
        d=data("1"*22+"2"*6+"1"*20)
        d["checkedAt"]-=1900
        self.assertEqual(list(events(d,None,prefs(),NOW)),[])
        d["checkedAt"]=int(NOW.timestamp())
        d["attention"]={"text":"Через екстрені відключення графіки не діють."}
        self.assertEqual(list(events(d,None,prefs(),NOW)),[])

    def test_notice_only_and_recovery(self):
        d=data(None)
        d["attention"]={"text":"Екстрені відключення. Стабілізаційні графіки не діють."}
        result=list(events(d,None,prefs(emergency=True,changes=True),NOW))
        self.assertEqual([x[0] for x in result],["emergency"])
        recovered=data("1"*48)
        self.assertEqual([x[2] for x in events(recovered,d,prefs(changes=True),NOW)],["Графіки відновлено"])

    def test_detailed_change_and_combined_cancel(self):
        a="1"*28+"2"*4+"1"*16
        b="1"*28+"2"*8+"1"*12
        summary=describe_change(a,b,0)
        self.assertIn("продовжено",summary)
        self.assertIn("14:00–16:00",summary)
        self.assertIn("14:00–18:00",summary)
        self.assertIn("За графіком менше світла на 2 год",summary)
        self.assertIn("перенесено",describe_change(a,"1"*30+"2"*4+"1"*14,0))
        self.assertEqual(describe_change(a,"0"*48,0),"")
        self.assertEqual(describe_change(a,b,36),"")
        result=list(events(data("1"*48),data(a),prefs(changes=True,cancel=True),NOW))
        self.assertIn("change",[x[0] for x in result])
        self.assertNotIn("cancel",[x[0] for x in result])
        self.assertEqual("Відключення скасовано",next(x[2] for x in result if x[0]=="change"))
        self.assertIn("Світло за графіком:",next(x[3] for x in result if x[0]=="change"))

    def test_readable_notification_cases(self):
        def cells(a,b):return "1"*a+"2"*(b-a)+"1"*(48-b)
        cases=[
            (cells(28,32),cells(28,36),"Відключення продовжено","Було: 14:00–16:00\nСтало: 14:00–18:00\nЗа графіком менше світла на 2 год"),
            (cells(28,36),cells(28,32),"Відключення скорочено","Було: 14:00–18:00\nСтало: 14:00–16:00\nЗа графіком більше світла на 2 год"),
            (cells(28,32),cells(30,34),"Відключення перенесено","Було: 14:00–16:00\nСтало: 15:00–17:00"),
            (cells(46,48),"1"*48,"Відключення скасовано","Світло за графіком: 23:00–00:00\nЗа графіком більше світла на 1 год"),
            ("1"*48,cells(20,23),"Додано відключення","Без світла за графіком: 10:00–11:30\nЗа графіком менше світла на 1 год 30 хв"),
        ]
        for a,b,title,body in cases:
            with self.subTest(title=title):
                self.assertEqual(compare_change(a,b,0)[:2],(title,body))
        self.assertIsNone(compare_change(cells(28,32),"0"*48,0))
        self.assertIsNone(compare_change(cells(28,32),cells(28,36),36))
        multiple="1"*20+"21"*5+"1"*18
        title,body,_=compare_change("1"*48,multiple,0)
        self.assertEqual(title,"Графік змінився")
        self.assertIn("І ще змін: 2",body)
    def test_midnight_push_and_two_days(self):
        a="1"*46+"22"
        r=list(events(data("1"*48),data(a),prefs(changes=True,cancel=True),NOW))
        note=next(x for x in r if x[0]=="change")
        self.assertEqual(note[2],"Відключення скасовано")
        self.assertEqual(note[3],"08.12\nСвітло за графіком: 23:00–00:00\nЗа графіком більше світла на 1 год")
        self.assertNotIn("cancel",[x[0] for x in r])
        r=list(events(data("1"*48,"1"*48),data(a,a),prefs(changes=True,cancel=True),NOW))
        note=next(x for x in r if x[0]=="change")
        self.assertEqual(note[2],"Графік змінився")
        self.assertIn("08.12",note[3]);self.assertIn("09.12",note[3])


class PushOutboxTests(unittest.IsolatedAsyncioTestCase):
    async def asyncSetUp(self):
        import tempfile
        import json
        from unittest.mock import patch, AsyncMock
        from push import Push
        self.temp=tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.path=self.temp.name+"/push.sqlite3"
        self.now=NOW
        self.previous=data("1"*28+"2"*4+"1"*16)
        self.current=data("1"*48)
        self.make=lambda: Push(self.path,lambda region:self.current,["kyiv-region"])
        self.clock=patch("push.datetime",wraps=datetime)
        clock=self.clock.start()
        self.addCleanup(self.clock.stop)
        clock.now.side_effect=lambda tz=None:self.now
        self.push=self.make()
        self.addCleanup(lambda:self.push.db.close())
        self.push.send=AsyncMock(return_value=False)
        with self.push.db:
            self.push.db.execute("INSERT INTO devices VALUES(?,?,?,?)",
                ("device","token",json.dumps([{**prefs(changes=True,cancel=True),"before":False}]),int(NOW.timestamp())))
            self.push.db.execute("INSERT INTO snapshots VALUES(?,?)",("kyiv-region",json.dumps(self.previous)))

    def pending(self):
        return self.push.db.execute("SELECT COUNT(*) FROM push_outbox").fetchone()[0]

    async def test_retry_survives_restart_and_snapshot_advance(self):
        from unittest.mock import AsyncMock
        await self.push.tick(None)
        self.assertEqual(self.pending(),1)
        self.assertEqual(self.push.send.await_count,1)
        self.assertEqual(self.push.db.execute("SELECT attempts FROM push_outbox").fetchone()[0],1)
        await self.push.tick(None)
        self.assertEqual(self.push.send.await_count,1)
        self.push.db.close()
        self.push=self.make()
        self.push.send=AsyncMock(return_value=True)
        self.now+=timedelta(seconds=31)
        await self.push.tick(None)
        self.assertEqual(self.push.send.await_count,1)
        self.assertEqual(self.push.send.await_args.args[2]["kind"],"change")
        self.assertEqual(self.pending(),0)
        self.assertEqual(self.push.db.execute("SELECT COUNT(*) FROM sent").fetchone()[0],1)
        await self.push.tick(None)
        self.assertEqual(self.push.send.await_count,1)

    async def test_unsubscribe_discards_retry(self):
        import json
        await self.push.tick(None)
        with self.push.db:
            self.push.db.execute("UPDATE devices SET prefs=?",(json.dumps([{**prefs(changes=False),"before":False}]),))
        self.now+=timedelta(seconds=31)
        await self.push.tick(None)
        self.assertEqual(self.pending(),0)
        self.assertEqual(self.push.send.await_count,1)

    async def test_expired_retry_is_never_sent(self):
        await self.push.tick(None)
        self.now+=timedelta(minutes=31)
        await self.push.tick(None)
        self.assertEqual(self.pending(),0)
        self.assertEqual(self.push.send.await_count,1)

    async def test_superseded_revision_is_not_sent(self):
        await self.push.tick(None)
        self.now+=timedelta(seconds=31)
        self.current={**self.current,"attention":{"text":"Оновлено повідомлення оператора"}}
        await self.push.tick(None)
        self.assertEqual(self.pending(),0)
        self.assertEqual(self.push.send.await_count,1)

    async def test_stale_source_does_not_advance_baseline(self):
        import json
        self.current["checkedAt"]-=1900
        await self.push.tick(None)
        self.assertEqual(self.pending(),0)
        self.assertEqual(self.push.send.await_count,0)
        snapshot=self.push.db.execute("SELECT data FROM snapshots").fetchone()[0]
        self.assertEqual(json.loads(snapshot),self.previous)


    async def test_ordinary_duplicate_subscriptions_send_once(self):
        import json
        from unittest.mock import AsyncMock
        self.current=data("1"*22+"2"*6+"1"*20)
        sub=prefs()
        with self.push.db:
            self.push.db.execute("UPDATE devices SET prefs=?",(json.dumps([sub,sub]),))
        self.push.send=AsyncMock(return_value=True)
        await self.push.tick(None)
        self.assertEqual(self.push.send.await_count,1)
        self.assertEqual(self.push.send.await_args.args[2]["kind"],"before")

    async def test_ordinary_dispatch_is_bounded_and_parallel(self):
        import asyncio, json
        self.current=data("1"*22+"2"*6+"1"*20)
        with self.push.db:
            self.push.db.execute("DELETE FROM devices")
            self.push.db.executemany("INSERT INTO devices VALUES(?,?,?,?)",
                [(str(i),"token"+str(i),json.dumps([prefs()]),int(NOW.timestamp())) for i in range(17)])
        active=peak=sent=0
        async def fake_send(*args):
            nonlocal active,peak,sent
            active+=1;peak=max(peak,active)
            try:
                await asyncio.sleep(0)
                sent+=1
                return True
            finally:
                active-=1
        self.push.send=fake_send
        await self.push.tick(None)
        self.assertEqual(sent,17)
        self.assertEqual(peak,8)

    async def test_ordinary_disabled_before_send_is_skipped(self):
        import hashlib, json
        with self.push.db:
            self.push.db.execute("UPDATE devices SET prefs=?",(json.dumps([{**prefs(),"before":False}]),))
        payload={"region":"kyiv-region","group":GROUP,"kind":"before","event":"1","title":"test","body":"test"}
        await self.push.deliver_ordinary(None,("device","token",hashlib.sha256(b"event").hexdigest(),payload,int(NOW.timestamp())+60))
        self.assertEqual(self.push.send.await_count,0)


    async def test_identical_subscriptions_reuse_signal_computation(self):
        import json
        from unittest.mock import patch, AsyncMock
        from push import events as real_events
        self.current=data("1"*22+"2"*6+"1"*20)
        with self.push.db:
            self.push.db.execute("DELETE FROM devices")
            self.push.db.executemany("INSERT INTO devices VALUES(?,?,?,?)",
                [(str(i),"token"+str(i),json.dumps([prefs()]),int(NOW.timestamp())) for i in range(20)])
        self.push.send=AsyncMock(return_value=True)
        with patch("push.events",wraps=real_events) as compute:
            await self.push.tick(None)
            self.assertEqual(compute.call_count,1)
            self.assertEqual(self.push.send.await_count,20)

    async def test_different_preferences_not_shared(self):
        import json
        from unittest.mock import patch, AsyncMock
        from push import events as real_events
        self.current=data("1"*22+"2"*6+"1"*20)
        with self.push.db:
            self.push.db.execute("UPDATE devices SET prefs=?",(json.dumps([prefs(),{**prefs(),"before":False}]),))
        self.push.send=AsyncMock(return_value=True)
        with patch("push.events",wraps=real_events) as compute:
            await self.push.tick(None)
            self.assertEqual(compute.call_count,2)
            self.assertEqual(self.push.send.await_count,1)

    async def test_unchanged_snapshot_not_rewritten(self):
        import json
        with self.push.db:
            self.push.db.execute("UPDATE snapshots SET data=?",(json.dumps(self.current),))
            self.push.db.execute("CREATE TABLE snapshot_writes (n INTEGER)")
            self.push.db.execute("CREATE TRIGGER track_snapshot AFTER INSERT ON snapshots BEGIN INSERT INTO snapshot_writes VALUES(1); END")
        await self.push.tick(None)
        self.assertEqual(self.push.db.execute("SELECT COUNT(*) FROM snapshot_writes").fetchone()[0],0)
