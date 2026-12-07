"""Optional FCM sender. Only region/group/preferences and opaque device tokens are stored."""
import asyncio, hashlib, hmac, json, logging, os, re, sqlite3, time
from datetime import datetime, timedelta
from normalize import KYIV, timestamp, has_today
from reliability import suspension, revision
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
def changed(old,new,group,now):
    for day in range(2):
        date=now.date()+timedelta(days=day)
        a,b=slots(old,group,date),slots(new,group,date)
        start=now.hour*2+now.minute//30+1 if day==0 else 0
        if any(x!="0" and y!="0" and x!=y for x,y in zip(a[start:],b[start:])):return True
    return False
def events(data,old,p,now):
    region,group=p["region"],p["group"]
    if not data or not data.get("lastUpdateStatus",{}).get("ok") or not has_today(data,now):return
    t=notice(data)
    if p["emergency"] and emergency(t):
        yield ("emergency",hashlib.sha256(t.encode()).hexdigest(),"Повідомлення оператора",t[:700],1800)
    if p["changes"] and old and timestamp(old)>0 and changed(old,data,group,now):
        yield ("change",str(int(timestamp(data)*1000)),"Графік змінився","Перевір оновлені години у Лампо.",1800)
    if suspension(data):return
    last=slots(data,group,now.date()-timedelta(days=1))[-1]
    for day in range(2):
        date=now.date()+timedelta(days=day)
        for i,state in enumerate(slots(data,group,date)):
            kind="before" if state=="2" and last not in ("0","2") else "restore" if state=="1" and last=="2" else None
            last=state
            if not kind or not p.get(kind,False):continue
            outage=datetime.combine(date,datetime.min.time(),KYIV)+timedelta(minutes=i*30)
            seconds=int((outage-now).total_seconds())
            lead=p.get("restoreMinutes",15) if kind=="restore" else p["minutes"]
            if 0<seconds<=lead*60:
                yield (kind,str(int(outage.timestamp()*1000)),"Скоро увімкнення світла" if kind=="restore" else "Скоро відключення світла","За графіком — о "+outage.strftime("%H:%M"),seconds)
class Push:
    def __init__(self,path,read,regions):
        self.read=read;self.regions=set(regions);self.db=sqlite3.connect(path)
        self.db.executescript("""
        CREATE TABLE IF NOT EXISTS devices(id TEXT PRIMARY KEY,token TEXT UNIQUE NOT NULL,prefs TEXT NOT NULL,updated INTEGER NOT NULL);
        CREATE TABLE IF NOT EXISTS sent(device TEXT NOT NULL,event TEXT NOT NULL,expires INTEGER NOT NULL,PRIMARY KEY(device,event));
        CREATE TABLE IF NOT EXISTS snapshots(region TEXT PRIMARY KEY,data TEXT NOT NULL);
        """)
        self.db.execute("CREATE TABLE IF NOT EXISTS device_secrets(id TEXT PRIMARY KEY,hash TEXT NOT NULL)")
        self.db.commit()
        self.credentials=None;self.project=None
        filename=os.environ.get("GOOGLE_APPLICATION_CREDENTIALS","")
        if filename:
            try:
                from google.oauth2 import service_account
                self.credentials=service_account.Credentials.from_service_account_file(filename,scopes=["https://www.googleapis.com/auth/firebase.messaging"])
                self.project=self.credentials.project_id
            except Exception as exc:LOG.warning("FCM configuration unavailable (%s)",type(exc).__name__)
    async def register(self,request):
        try:
            body=await request.json()
            device=body["device"];token=body["token"];prefs=body["subscriptions"];secret=body["secret"]
            if not isinstance(secret,str) or not re.fullmatch(r"[A-Za-z0-9_-]{43}",secret):raise ValueError()
            if not isinstance(device,str) or not re.fullmatch(r"[a-f0-9-]{36}",device):raise ValueError()
            if not isinstance(token,str) or not re.fullmatch(r"[A-Za-z0-9_:\-.]{20,4096}",token):raise ValueError()
            if not isinstance(prefs,list) or len(prefs)>50:raise ValueError()
            clean=[]
            for p in prefs:
                if p["region"] not in self.regions or not GROUP.fullmatch(p["group"]):raise ValueError()
                clean.append({"region":p["region"],"group":p["group"],"before":p.get("before") is True,"changes":p.get("changes") is True,"emergency":p.get("emergency") is True,"minutes":30 if p.get("minutes")==30 else 15,"restore":p.get("restore") is True,"restoreMinutes":30 if p.get("restoreMinutes")==30 else 15,"refresh":p.get("refresh") is True})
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
            else:self.db.execute("DELETE FROM devices WHERE id=?",(device,))
        return web.json_response({"ok":True})
    async def send(self,session,token,data,ttl):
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
    async def tick(self,session):
        now=datetime.now(KYIV);epoch=int(now.timestamp())
        with self.db:
            self.db.execute("DELETE FROM devices WHERE updated<?",(epoch-TTL,))
            self.db.execute("DELETE FROM sent WHERE expires<?",(epoch,))
            self.db.execute("DELETE FROM device_secrets WHERE id NOT IN (SELECT id FROM devices)")
        rows=self.db.execute("SELECT id,token,prefs FROM devices").fetchall()
        data={};old={}
        for device,token,raw in rows:
            for p in json.loads(raw):
                r=p["region"];g=p["group"]
                if r not in data:
                    data[r]=self.read(r)
                    row=self.db.execute("SELECT data FROM snapshots WHERE region=?",(r,)).fetchone()
                    old[r]=json.loads(row[0]) if row else None
                signals=list(events(data[r],old[r],p,now))
                if p.get("refresh") and data[r] and revision(data[r])!=revision(old[r]):
                    signals.append(("revision",revision(data[r]),"","",900))
                for kind,value,title,body,ttl in signals:
                    event=hashlib.sha256(f"{r}|{g}|{kind}|{value}".encode()).hexdigest()
                    if self.db.execute("SELECT 1 FROM sent WHERE device=? AND event=?",(device,event)).fetchone():continue
                    try:
                        ok=await self.send(session,token,{"region":r,"group":g,"kind":kind,"event":value,"title":title,"body":body},ttl)
                    except Exception as exc:
                        LOG.warning("FCM network error (%s)",type(exc).__name__);ok=False
                    if ok:
                        with self.db:self.db.execute("INSERT OR REPLACE INTO sent VALUES(?,?,?)",(device,event,epoch+4*86400))
        with self.db:
            for r,d in data.items():
                if d and d.get("lastUpdateStatus",{}).get("ok") and has_today(d,now):
                    self.db.execute("INSERT OR REPLACE INTO snapshots VALUES(?,?)",(r,json.dumps(d,ensure_ascii=False)))
