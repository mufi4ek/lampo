"""Optional FCM sender. Only region/group/preferences and opaque device tokens are stored."""
import asyncio, hashlib, hmac, json, logging, os, re, sqlite3, time
from datetime import datetime, timedelta
from normalize import KYIV, timestamp, has_today
from reliability import suspension, revision, checked_at
from aiohttp import web

LOG=logging.getLogger("lampo.push")
GROUP=re.compile(r"GPV[0-9]{1,4}(?:\.[0-9]{1,2})?")
TTL=45*86400
HALVES={"yes":"11","no":"22","maybe":"33","first":"21","second":"12","mfirst":"31","msecond":"13"}
def slots(data,group,date):
    key=str(int(datetime.combine(date,datetime.min.time(),KYIV).timestamp()))
    hours=data.get("fact",{}).get("data",{}).get(key,{}).get(group,{})
    result=""
    for h in range(1,25):
        v=hours.get(str(h),"")
        result+=v[1:] if isinstance(v,str) and re.fullmatch(r"s[0-3]{2}",v) else HALVES.get(v,"00")
    return result
def notice(data):
    a=data.get("attention")
    return str(a.get("text","")).strip() if isinstance(a,dict) else ""
def emergency(s):
    t=s.lower()
    return any(x in t for x in ("екстрен","аварійн","аварію","аварія")) and any(x in t for x in ("відключ","графіки не діють","знеструм"))
GENERIC_CHANGE="Графік змінився"
def change_time(i):return "00:00" if i==48 else f"{i//2:02d}:{i%2*30:02d}"
def change_duration(minutes):
    h,m=divmod(minutes,60)
    return f"{m} хв" if not h else f"{h} год"+(f" {m} хв" if m else "")
def compare_change(a,b,first):
    """Equivalent to Android ScheduleChanges150; do not infer missing cells."""
    if len(a)!=48 or len(b)!=48 or not 0<=first<=48:raise ValueError("Invalid slots")
    def definite(x):return x in ("1","2")
    def runs(cells,start,end):
        out=[];i=start
        while i<end:
            if cells[i]!="2":i+=1;continue
            j=i+1
            while j<end and cells[j]=="2":j+=1
            out.append((i,j));i=j
        return out
    def ranges(items):return ", ".join(change_time(i)+"–"+change_time(j) for i,j in items)
    notes=[];added=removed=0;uncertain=False
    for x,y in zip(a[first:],b[first:]):
        if x==y:continue
        if definite(x) and definite(y):
            if y=="2":added+=30
            else:removed+=30
        elif x!="0" and y!="0":uncertain=True
    i=0
    while i<48:
        if not definite(a[i]) or not definite(b[i]) or (a[i]!="2" and b[i]!="2"):
            i+=1;continue
        j=i+1
        while j<48 and definite(a[j]) and definite(b[j]) and (a[j]=="2" or b[j]=="2"):j+=1
        if any(a[k]!=b[k] for k in range(max(i,first),j)):
            before,after=runs(a,i,j),runs(b,i,j)
            incomplete=(i>0 and (not definite(a[i-1]) or not definite(b[i-1]))) or (j<48 and (not definite(a[j]) or not definite(b[j])))
            title="Час відключення змінено"
            if incomplete:title="Змінено відомі інтервали"
            elif not before:title="Додано відключення"
            elif not after:title="Відключення скасовано"
            elif len(before)==len(after)==1:
                x,y=before[0],after[0]
                if y[0]<=x[0] and y[1]>=x[1]:title="Відключення продовжено"
                elif y[0]>=x[0] and y[1]<=x[1]:title="Відключення скорочено"
                elif y[1]-y[0]==x[1]-x[0]:title="Відключення перенесено"
            if not before:body="Без світла за графіком: "+ranges(after)
            elif not after:body="Світло за графіком: "+ranges(before)
            else:body="Було: "+ranges(before)+"\nСтало: "+ranges(after)
            notes.append((title,body))
        i=j
    if uncertain:notes.append(("Уточнено графік","Змінено невизначені інтервали. Перевір графік."))
    if not notes:return None
    lines=[title+"\n"+body for title,body in notes[:3]]
    if len(notes)>3:lines.append("І ще змін: "+str(len(notes)-3))
    details="\n\n".join(lines)
    body=notes[0][1] if len(notes)==1 else details
    if added!=removed:
        delta="\nЗа графіком "+("менше" if added>removed else "більше")+" світла на "+change_duration(abs(added-removed))
        body+=delta;details+=delta
    return (notes[0][0] if len(notes)==1 else GENERIC_CHANGE,body,details)

def describe_change(a,b,first):
    result=compare_change(a,b,first)
    return result[2] if result else ""

def change_summary(old,new,group,now):
    notes=[]
    for day in range(2):
        date=now.date()+timedelta(days=day)
        first=now.hour*2+now.minute//30 if day==0 else 0
        change=compare_change(slots(old,group,date),slots(new,group,date),first)
        if change:notes.append((date.strftime("%d.%m"),change))
    if not notes:return None
    return (notes[0][1][0] if len(notes)==1 else GENERIC_CHANGE,
            "\n\n".join(date+"\n"+change[1 if len(notes)==1 else 2] for date,change in notes))
def changed(old,new,group,now):return bool(change_summary(old,new,group,now))
def bounded(value,default,minimum,maximum):
    return value if type(value) is int and minimum<=value<=maximum else default

def leads(p,restore=False):
    key="restoreLeads" if restore else "leads"
    fallback=bounded(p.get("restoreMinutes" if restore else "minutes"),15,1,180)
    raw=p.get(key)
    if not isinstance(raw,list):return [fallback]
    return sorted({x for x in raw[:30] if type(x) is int and 1<=x<=180})[:5] or [fallback]

def clean_pref(p):
    modern=p.get("multi") is True
    result={"region":p["region"],"group":p["group"],"before":p.get("before") is True,"changes":p.get("changes") is True,"emergency":p.get("emergency") is True,
            "minutes":30 if p.get("minutes")==30 else 15,"restore":p.get("restore") is True,"restoreMinutes":30 if p.get("restoreMinutes")==30 else 15,"refresh":p.get("refresh") is True}
    if modern:
        result.update(multi=True,leads=leads(p),restoreLeads=leads(p,True),cancel=p.get("cancel") is True,tomorrow=p.get("tomorrow") is True,charge=p.get("charge") is True,
                      chargeDuration=bounded(p.get("chargeDuration"),180,30,720),chargeLead=bounded(p.get("chargeLead"),60,1,180))
    return result

def fresh(data,now):
    if not data or not data.get("lastUpdateStatus",{}).get("ok") or not (suspension(data) or has_today(data,now)):return False
    checked=checked_at(data)
    if checked and not 0<=now.timestamp()-checked<=1800:return False
    stamp=timestamp(data)
    return 0<stamp<=now.timestamp()+300 and now.timestamp()-stamp<=86400

SNAPSHOT_EVENTS={"change":"changes","tomorrow":"tomorrow","cancel":"cancel"}

def day_summary(cells):
    counts={state:cells.count(state)*30 for state in "0123"}
    out="Зі світлом: "+change_duration(counts["1"])+" · Без світла: "+change_duration(counts["2"])
    if counts["3"]:out+="\nМожливі відключення: "+change_duration(counts["3"])
    if counts["0"]:out+="\nНевідомо: "+change_duration(counts["0"])
    periods=[];i=0
    while i<48:
        if cells[i]!="2":i+=1;continue
        j=i+1
        while j<48 and cells[j]=="2":j+=1
        periods.append(change_time(i)+"–"+change_time(j));i=j
    if periods:out+="\nБез світла: "+", ".join(periods[:3])+(" · ще "+str(len(periods)-3) if len(periods)>3 else "")
    return out

def events(data,old,p,now):
    group=p["group"]
    if not fresh(data,now):return
    t=notice(data)
    if p.get("emergency") and (suspension(data) or emergency(t)):
        yield ("emergency",hashlib.sha256(t.encode()).hexdigest(),"Повідомлення оператора",t[:700],1800)
    if suspension(data):return
    if suspension(old) and p.get("changes"):
        yield ("change",str(int(timestamp(data)*1000)),"Графіки відновлено","Знову доступний актуальний план оператора.",1800)
    if old and timestamp(old)>0 and not suspension(old) and old.get("lastUpdateStatus",{}).get("ok"):
        summary=change_summary(old,data,group,now) if p.get("changes") else ""
        if summary and (summary[0]!="Відключення скасовано" or p.get("cancel",True)):
            yield ("change",str(int(timestamp(data)*1000)),summary[0],summary[1],1800)
        tomorrow=now.date()+timedelta(days=1)
        if p.get("tomorrow") and set(slots(old,group,tomorrow))=={"0"} and set(slots(data,group,tomorrow))!={"0"}:
            yield ("tomorrow",tomorrow.isoformat(),"Графік на завтра опубліковано",tomorrow.strftime("%d.%m")+"\n"+day_summary(slots(data,group,tomorrow)),1800)
        if p.get("cancel") and not summary:
            for day in range(2):
                date=now.date()+timedelta(days=day)
                before,after=slots(old,group,date),slots(data,group,date)
                first=now.hour*2+now.minute//30+1 if day==0 else 0
                i=0
                while i<48:
                    j=i+1
                    while j<48 and before[j]==before[i]:j+=1
                    if i>=first and before[i]=="2" and after[i:j]=="1"*(j-i):
                        start=datetime.combine(date,datetime.min.time(),KYIV)+timedelta(minutes=i*30)
                        yield ("cancel",str(int(start.timestamp()*1000)),"Відключення скасовано",date.strftime("%d.%m")+"\nСвітло за графіком: "+change_time(i)+"–"+change_time(j)+"\nБільше світла на "+change_duration((j-i)*30),1800)
                    i=j
    last=slots(data,group,now.date()-timedelta(days=1))[-1]
    all_slots=slots(data,group,now.date())+slots(data,group,now.date()+timedelta(days=1))
    for i,state in enumerate(all_slots):
        kind="before" if state=="2" and last=="1" else "restore" if state=="1" and last=="2" else None
        last=state
        if not kind:continue
        outage=datetime.combine(now.date()+timedelta(days=i//48),datetime.min.time(),KYIV)+timedelta(minutes=i%48*30)
        seconds=int(outage.timestamp()-now.timestamp())
        if seconds<=0:continue
        value=str(int(outage.timestamp()*1000))
        if p.get(kind):
            lead=next((x for x in leads(p,kind=="restore") if seconds<=x*60),None)
            if lead:
                event=value+":"+str(lead) if p.get("multi") else value
                yield (kind,event,"Скоро увімкнення світла" if kind=="restore" else "Скоро відключення світла","За графіком — о "+outage.strftime("%H:%M"),seconds)
        if kind=="before" and p.get("charge"):
            end=i
            while end<96 and all_slots[end]=="2":end+=1
            lead=p.get("chargeLead",60)
            if (end-i)*30>=p.get("chargeDuration",180) and seconds<=lead*60:
                yield ("charge",value+":"+str(lead)+":"+str((end-i)*30),"Час зарядити пристрої","За графіком тривале відключення о "+outage.strftime("%H:%M"),seconds)
class Push:
    def __init__(self,path,read,regions):
        self.read=read;self.regions=set(regions);self.db=sqlite3.connect(path)
        self.db.executescript("""
        CREATE TABLE IF NOT EXISTS devices(id TEXT PRIMARY KEY,token TEXT UNIQUE NOT NULL,prefs TEXT NOT NULL,updated INTEGER NOT NULL);
        CREATE TABLE IF NOT EXISTS sent(device TEXT NOT NULL,event TEXT NOT NULL,expires INTEGER NOT NULL,PRIMARY KEY(device,event));
        CREATE INDEX IF NOT EXISTS sent_expiry ON sent(expires);
        CREATE INDEX IF NOT EXISTS devices_updated ON devices(updated);
        CREATE TABLE IF NOT EXISTS snapshots(region TEXT PRIMARY KEY,data TEXT NOT NULL);
        CREATE TABLE IF NOT EXISTS push_outbox(
            device TEXT NOT NULL,event TEXT NOT NULL,region TEXT NOT NULL,
            subgroup TEXT NOT NULL,kind TEXT NOT NULL,value TEXT NOT NULL,
            title TEXT NOT NULL,body TEXT NOT NULL,revision TEXT NOT NULL,
            expires INTEGER NOT NULL,next_try INTEGER NOT NULL,attempts INTEGER NOT NULL DEFAULT 0,
            PRIMARY KEY(device,event));
        CREATE INDEX IF NOT EXISTS push_outbox_due ON push_outbox(next_try,expires);
        """)
        self.db.execute("CREATE TABLE IF NOT EXISTS device_secrets(id TEXT PRIMARY KEY,hash TEXT NOT NULL)")
        self.db.commit()
        self.credentials=None;self.project=None
        self.credentials_lock=asyncio.Lock()
        filename=os.environ.get("GOOGLE_APPLICATION_CREDENTIALS","")
        if filename:
            try:
                from google.oauth2 import service_account
                self.credentials=service_account.Credentials.from_service_account_file(filename,scopes=["https://www.googleapis.com/auth/firebase.messaging"])
                self.project=self.credentials.project_id
            except Exception as exc:LOG.warning("FCM configuration unavailable (%s)",type(exc).__name__)
    async def register(self,request):
        try:
            body=await request.clone(client_max_size=32768).json()
            device=body["device"];token=body["token"];prefs=body["subscriptions"];secret=body["secret"]
            if not isinstance(secret,str) or not re.fullmatch(r"[A-Za-z0-9_-]{43}",secret):raise ValueError()
            if not isinstance(device,str) or not re.fullmatch(r"[a-f0-9-]{36}",device):raise ValueError()
            if not isinstance(token,str) or not re.fullmatch(r"[A-Za-z0-9_:\-.]{20,4096}",token):raise ValueError()
            if not isinstance(prefs,list) or len(prefs)>50:raise ValueError()
            clean=[]
            for p in prefs:
                if p["region"] not in self.regions or not GROUP.fullmatch(p["group"]):raise ValueError()
                clean.append(clean_pref(p))
        except (ValueError,KeyError,TypeError,AttributeError):
            return web.json_response({"error":"Invalid registration"},status=400)
        if not self.credentials:return web.json_response({"error":"Push not configured"},status=503)
        hashed=hashlib.sha256(secret.encode()).hexdigest()
        with self.db:
            existing=self.db.execute("SELECT hash FROM device_secrets WHERE id=?",(device,)).fetchone()
            if existing and not hmac.compare_digest(existing[0],hashed):return web.json_response({"error":"Forbidden"},status=403)
            other=self.db.execute("SELECT id FROM devices WHERE token=? AND id!=?",(token,device)).fetchone()
            if other:return web.json_response({"error":"Token already registered"},status=409)
            self.db.execute("INSERT OR IGNORE INTO device_secrets VALUES(?,?)",(device,hashed))
            if clean:self.db.execute("INSERT INTO devices VALUES(?,?,?,?) ON CONFLICT(id) DO UPDATE SET token=excluded.token,prefs=excluded.prefs,updated=excluded.updated",(device,token,json.dumps(clean),int(time.time())))
            else:
                self.db.execute("DELETE FROM devices WHERE id=?",(device,))
                self.db.execute("DELETE FROM push_outbox WHERE device=?",(device,))
        return web.json_response({"ok":True})
    async def test(self,request):
        try:
            body=await request.json()
            device,secret,nonce=(body[k] for k in ("device","secret","nonce"))
            if not re.fullmatch(r"[a-f0-9-]{36}",device) or not re.fullmatch(r"[A-Za-z0-9_-]{43}",secret) or not re.fullmatch(r"[a-f0-9]{32}",nonce):raise ValueError()
        except (ValueError,KeyError,TypeError,AttributeError):
            return web.json_response({"error":"Invalid test"},status=400)
        row=self.db.execute("SELECT devices.token,device_secrets.hash FROM devices JOIN device_secrets USING(id) WHERE id=?",(device,)).fetchone()
        if not row or not hmac.compare_digest(row[1],hashlib.sha256(secret.encode()).hexdigest()):return web.json_response({"error":"Not registered"},status=403)
        if not request.app["limits"].allow(("push-test",device),2,120):return web.json_response({"error":"Too many tests"},status=429)
        if not self.credentials:return web.json_response({"error":"Push not configured"},status=503)
        try:ok=await self.send(request.app["session"],row[0],{"kind":"test","event":nonce,"title":"Тест Firebase","body":"Тестове сповіщення"},120)
        except Exception:ok=False
        return web.json_response({"accepted":ok},status=200 if ok else 503)
    async def send(self,session,token,data,ttl):
        if not self.credentials.valid:
            async with self.credentials_lock:
                if not self.credentials.valid:
                    from google.auth.transport.requests import Request
                    await asyncio.to_thread(self.credentials.refresh,Request())
        payload={"message":{"token":token,"data":data,"android":{"priority":"NORMAL" if data.get("kind")=="revision" else "HIGH","ttl":f"{max(1,min(1800,ttl))}s","restricted_package_name":"ua.lampa.app"}}}
        url=f"https://fcm.googleapis.com/v1/projects/{self.project}/messages:send"
        async with session.post(url,json=payload,headers={"Authorization":"Bearer "+self.credentials.token},timeout=15) as r:
            if r.status==200:return True
            result=await r.json(content_type=None)
            if any(x.get("errorCode")=="UNREGISTERED" for x in result.get("error",{}).get("details",[]) if isinstance(x,dict)):
                with self.db:self.db.execute("DELETE FROM devices WHERE token=?",(token,))
            LOG.warning("FCM send returned %s",r.status)
            return False
    async def loop(self,session):
        if not self.credentials:return
        while True:
            try:await self.tick(session)
            except Exception as exc:LOG.warning("Push cycle failed (%s)",type(exc).__name__)
            await asyncio.sleep(30)
    def enqueue_snapshot(self,device,event,r,g,kind,value,title,body,rev,epoch,ttl):
        # Called inside the same transaction that advances regional snapshots.
        self.db.execute("""INSERT INTO push_outbox
            (device,event,region,subgroup,kind,value,title,body,revision,expires,next_try)
            VALUES(?,?,?,?,?,?,?,?,?,?,?)
            ON CONFLICT(device,event) DO UPDATE SET
                title=excluded.title,body=excluded.body,revision=excluded.revision,
                expires=excluded.expires,next_try=excluded.next_try,attempts=0
            WHERE push_outbox.revision!=excluded.revision""",
            (device,event,r,g,kind,value,title,body,rev,epoch+min(1800,ttl),epoch))

    def discard_pending(self,device,event):
        with self.db:
            self.db.execute("DELETE FROM push_outbox WHERE device=? AND event=?",(device,event))

    async def deliver_pending(self,session,row,data):
        device,event,r,g,kind,value,title,body,rev,expires,attempts=row
        now=datetime.now(KYIV);epoch=int(now.timestamp())
        registration=self.db.execute("SELECT token,prefs FROM devices WHERE id=?",(device,)).fetchone()
        if expires<=epoch or not registration:
            self.discard_pending(device,event);return
        token,raw=registration
        flag=SNAPSHOT_EVENTS.get(kind)
        if not flag or not any(p["region"]==r and p["group"]==g and p.get(flag)
                               and (kind!="change" or title!="Відключення скасовано" or p.get("cancel",True))
                               for p in json.loads(raw)):
            self.discard_pending(device,event);return
        if self.db.execute("SELECT 1 FROM sent WHERE device=? AND event=?",(device,event)).fetchone():
            self.discard_pending(device,event);return
        current=data.get(r)
        # Never send a superseded or suspended schedule notification.
        # A temporarily unavailable/stale source may recover before the event expires.
        if not fresh(current,now):
            with self.db:
                self.db.execute("UPDATE push_outbox SET next_try=? WHERE device=? AND event=?",
                                (epoch+60,device,event))
            return
        if suspension(current) or revision(current)!=rev:
            self.discard_pending(device,event);return
        try:
            ok=await self.send(session,token,{"region":r,"group":g,"kind":kind,
                "event":value,"title":title,"body":body},expires-epoch)
        except Exception as exc:
            LOG.warning("FCM queued delivery failed (%s)",type(exc).__name__);ok=False
        with self.db:
            if ok:
                self.db.execute("INSERT OR REPLACE INTO sent VALUES(?,?,?)",
                                (device,event,epoch+4*86400))
                self.db.execute("DELETE FROM push_outbox WHERE device=? AND event=?",(device,event))
            else:
                retry=int(datetime.now(KYIV).timestamp())+min(300,30*2**min(attempts,4))
                self.db.execute("UPDATE push_outbox SET next_try=?,attempts=attempts+1 WHERE device=? AND event=?",
                                (retry,device,event))

    async def drain_pending(self,session,data,epoch):
        rows=self.db.execute("""SELECT device,event,region,subgroup,kind,value,title,body,
            revision,expires,attempts FROM push_outbox WHERE next_try<=? AND expires>?
            ORDER BY next_try,expires,device,event LIMIT 512""",(epoch,epoch)).fetchall()
        for i in range(0,len(rows),8):
            await asyncio.gather(*(self.deliver_pending(session,row,data) for row in rows[i:i+8]))

    async def deliver_ordinary(self,session,row):
        device,token,event,payload,expires=row
        remaining=expires-int(datetime.now(KYIV).timestamp())
        if remaining<=0:return
        if self.db.execute("SELECT 1 FROM sent WHERE device=? AND event=?",(device,event)).fetchone():return
        current=self.db.execute("SELECT token,prefs FROM devices WHERE id=?",(device,)).fetchone()
        if not current or current[0]!=token:return
        r,g,kind=payload["region"],payload["group"],payload["kind"]
        flag="refresh" if kind=="revision" else kind
        if not any(p["region"]==r and (kind=="revision" or p["group"]==g) and p.get(flag)
                   for p in json.loads(current[1])):return
        try:
            ok=await self.send(session,token,payload,remaining)
        except Exception as exc:
            LOG.warning("FCM network error (%s)",type(exc).__name__);ok=False
        if ok:
            with self.db:self.db.execute("INSERT OR REPLACE INTO sent VALUES(?,?,?)",
                (device,event,int(datetime.now(KYIV).timestamp())+4*86400))

    async def tick(self,session):
        now=datetime.now(KYIV);epoch=int(now.timestamp())
        data={};old={};ordinary={};revisions={};signal_memo={}
        # No network awaits inside this transaction: outbox and snapshot are atomic.
        with self.db:
            self.db.execute("DELETE FROM devices WHERE updated<?",(epoch-TTL,))
            self.db.execute("DELETE FROM sent WHERE expires<?",(epoch,))
            self.db.execute("""DELETE FROM push_outbox WHERE expires<=? OR
                NOT EXISTS (SELECT 1 FROM devices WHERE devices.id=push_outbox.device)""",(epoch,))
            rows=self.db.execute("SELECT id,token,prefs FROM devices").fetchall()
            for device,token,raw in rows:
                for p in json.loads(raw):
                    r=p["region"];g=p["group"]
                    if r not in data:
                        data[r]=self.read(r)
                        row=self.db.execute("SELECT data FROM snapshots WHERE region=?",(r,)).fetchone()
                        old[r]=json.loads(row[0]) if row else None
                        revisions[r]=revision(data[r])
                    memo_key=json.dumps(p,sort_keys=True,separators=(",",":"))
                    signals=signal_memo.get(memo_key)
                    if signals is None:
                        signals=list(events(data[r],old[r],p,now))
                        if p.get("refresh") and revisions[r]:
                            signals.append(("revision",revisions[r],"","",900))
                        if len(signal_memo)<1024:
                            signal_memo[memo_key]=signals
                    for kind,value,title,body,ttl in signals:
                        event_value=":".join(value.split(":")[:2]) if kind=="charge" else value
                        event=hashlib.sha256(f"{r}|{g if kind!='revision' else ''}|{kind}|{event_value}".encode()).hexdigest()
                        if self.db.execute("SELECT 1 FROM sent WHERE device=? AND event=?",(device,event)).fetchone():continue
                        if kind in SNAPSHOT_EVENTS:
                            self.enqueue_snapshot(device,event,r,g,kind,value,title,body,revisions[r],epoch,ttl)
                        else:
                            ordinary.setdefault((device,event),(device,token,event,{"region":r,"group":g,"kind":kind,
                                "event":value,"title":title,"body":body},epoch+min(1800,ttl)))
            for r,d in data.items():
                if fresh(d,now) and d!=old[r]:
                    self.db.execute("INSERT OR REPLACE INTO snapshots VALUES(?,?)",(r,json.dumps(d,ensure_ascii=False)))
        # Earliest expiry first; deduplicate same-device events before dispatch.
        # Interleave ordinary batches and the bounded durable queue to avoid
        # starving change events behind a large number of reminder deliveries.
        pending=sorted(ordinary.values(),key=lambda row:row[4])
        for i in range(0,len(pending),8):
            await asyncio.gather(*(self.deliver_ordinary(session,row) for row in pending[i:i+8]))
            if i==0:
                await self.drain_pending(session,data,int(datetime.now(KYIV).timestamp()))
        if not pending:
            await self.drain_pending(session,data,int(datetime.now(KYIV).timestamp()))
