"""Conservative event adapter for the verified DTEK public Telegram preview.

A publication is an operational assertion, not a schedule or household power state.
"""
import asyncio
import re
import time
import weakref
from datetime import datetime
from html.parser import HTMLParser

URL = "https://t.me/s/dtek_ua"
KEY = "notice:dtek"
NAME = "ДТЕК · офіційний Telegram"
MAX_AGE = 6 * 3600
REGIONS = {
    "київ": ("kyiv",),
    "київська область": ("kyiv-region",),
    "київщина": ("kyiv-region",),
    "київ та київська область": ("kyiv", "kyiv-region"),
    "київ і київська область": ("kyiv", "kyiv-region"),
    "київ, київська та дніпропетровська області": ("kyiv", "kyiv-region", "dnipro"),
    "дніпропетровщина": ("dnipro",),
    "дніпропетровська область": ("dnipro",),
    "одещина": ("odesa",),
    "одеська область": ("odesa",),
}
SUPPORTED = frozenset(r for regions in REGIONS.values() for r in regions)
LOCAL = re.compile(r"район|вулиц|будин|окрем|частин|громад|населен|адрес")
UNCERTAIN = re.compile(r"можлив|можуть|може |якщо|у разі|не введен|не застосован|не скасован|не припинен|не діють|не тривають|не поверта|планує|очіку")
EMERGENCY = re.compile(r"екстрен\w* відключен|аварійн\w* відключен")
ACTIVE = re.compile(r"застосован|запроваджен|введен|тривають|діють|розпочат")
RESTORE = re.compile(r"поверта[єе]мось|поверта[єе]мося|повернення до графіків|екстрен\w* відключен\w* (?:скасован|завершен|припинен)|перехід .*стабілізаційн")
VOID = {"br","img","input","meta","link","hr","wbr","source","area","embed","param","col","base","track"}

class Preview(HTMLParser):
    def __init__(self):
        super().__init__(convert_charrefs=True)
        self.stack=[]; self.msg=None; self.rows=[]
    def handle_starttag(self,tag,attrs):
        a=dict(attrs); classes=set(a.get("class","").split())
        if "tgme_widget_message" in classes and tag=="div":
            post=a.get("data-post","")
            if self.msg is None and re.fullmatch(r"dtek_ua/[1-9][0-9]{0,11}",post):
                self.msg={"depth":len(self.stack),"id":int(post.split("/")[1]),"text":[],"date":[],"forwarded":False}
        capture=bool(self.msg and ("tgme_widget_message_text" in classes or any(x[1] for x in self.stack[self.msg["depth"]:])))
        if self.msg:
            if any("forwarded" in c or "reply" in c for c in classes): self.msg["forwarded"]=True
            if tag=="time" and a.get("datetime"):self.msg["date"].append(a["datetime"])
            if capture and tag=="br":self.msg["text"].append("\n")
        if tag not in VOID:self.stack.append((tag,capture))
    def handle_endtag(self,tag):
        if tag in VOID:return
        idx=next((i for i in range(len(self.stack)-1,-1,-1) if self.stack[i][0]==tag),None)
        if idx is None:return
        del self.stack[idx:]
        if self.msg and idx<=self.msg["depth"]:
            if not self.msg["forwarded"] and len(self.msg["date"])==1:
                self.rows.append((self.msg["id"],self.msg["date"][0],"".join(self.msg["text"])[:2400]))
            self.msg=None
    def handle_data(self,data):
        if self.msg and self.stack and self.stack[-1][1] and sum(map(len,self.msg["text"]))<2400:
            self.msg["text"].append(data)

def classify(text):
    # Exact regional heading, then immediate operational assertion. No implied scope.
    if not isinstance(text,str):return (),None
    lines=[line.strip() for line in text.splitlines() if line.strip()]
    if not lines:return (),None
    headline=re.sub(r"^[^а-яіїєґ]+","",lines[0].casefold().replace("’","'"))
    location,sep,statement=headline.partition(":")
    regions=REGIONS.get(location.strip(),())
    if not sep:return (),None
    if not regions:
        # A district-qualified headline is evidence of limited/uncertain scope only.
        if LOCAL.search(location) and EMERGENCY.search(statement):
            if re.search(r"київщин|київськ.*област|район.*област",location):
                regions=("kyiv-region",)
                if location.startswith("київ,"):regions=("kyiv","kyiv-region")
                return regions,"uncertain"
        return (),None
    statement=statement.strip()
    assertion=statement.split(".",1)[0]
    if LOCAL.search(statement) or UNCERTAIN.search(assertion):return regions,"uncertain" if EMERGENCY.search(statement) else None
    if RESTORE.search(statement):return regions,"restored"
    if EMERGENCY.search(statement) and ACTIVE.search(statement):return regions,"emergency"
    return (),None

def parse(page,now):
    if not isinstance(page,str) or len(page)>2*1024*1024:raise ValueError("invalid preview")
    parser=Preview();parser.feed(page);parser.close()
    if not parser.rows:raise ValueError("preview layout unavailable")
    events={}
    for post,date,text in parser.rows:
        try:
            dt=datetime.fromisoformat(date.replace("Z","+00:00"))
            if dt.tzinfo is None:continue
            stamp=int(dt.timestamp())
        except (ValueError,OverflowError):continue
        if not -300<=now.timestamp()-stamp<MAX_AGE:continue
        regions,kind=classify(text)
        if not kind:continue
        for region in regions:
            event={"kind":kind,"scope":"region" if kind!="uncertain" else "unknown","region":region,
                   "publishedAt":stamp,"sourceId":KEY,"postId":post,"url":f"https://t.me/dtek_ua/{post}"}
            old=events.get(region)
            if not old or (stamp,post)>(old["publishedAt"],old["postId"]):events[region]=event
    return events

_CACHE=weakref.WeakKeyDictionary()
async def fetch(session,region,now):
    if region not in SUPPORTED:return None
    from data_engine import approved_read,SourceRejected
    loop=asyncio.get_running_loop()
    state=_CACHE.setdefault(loop,{"gate":asyncio.Lock(),"until":0,"events":{},"error":None})
    async with state["gate"]:
        if time.monotonic()>=state["until"]:
            try:
                page=await asyncio.wait_for(approved_read(session,URL),12)
                try:state["events"]=parse(page,now)
                except (ValueError,RecursionError):raise SourceRejected("notice_layout_changed") from None
                state["error"]=None
                state["until"]=time.monotonic()+180
            except Exception as exc:
                state["events"]={};state["error"]=exc
                state["until"]=time.monotonic()+120
        if state["error"] is not None:raise state["error"]
        event=state["events"].get(region)
        return dict(event) if event and -300<=now.timestamp()-event["publishedAt"]<MAX_AGE else None

def newer(event,previous):
    """Never replay a publication that precedes a persisted transition."""
    if not event:return False
    old=(previous or {}).get("operationalEvent") or {}
    notice=(previous or {}).get("operationalNotice") or {}
    if old.get("kind")=="superseded" and event["publishedAt"]<=old.get("supersededAt",0):return False
    if event["publishedAt"]<max(old.get("publishedAt",0),notice.get("publishedAt",0)):return False
    if event["publishedAt"]==old.get("publishedAt") and event.get("sourceId")!=old.get("sourceId"):
        # Different publishers have incomparable post numbers. At the exact
        # same second conservatively prefer emergency, then uncertainty.
        return event_tie(event)>event_tie(old)
    return (event["publishedAt"],event["postId"]) >= (old.get("publishedAt",0),old.get("postId",0))

def event_tie(event):
    return ({"restored":1,"uncertain":2,"emergency":3,"superseded":4}.get(event.get("kind"),0),
            event.get("sourceId")==KEY)

def event_name(event):
    if event.get("sourceId")=="notice:koda":
        from koda16 import NAME as koda_name
        return koda_name
    return NAME

def emergency_data(region,event,now):
    from data_engine import envelope
    from normalize import KYIV
    # A generated minimal description, not copied channel text or schedule.
    notice={"kind":"emergency","scope":"region","publishedAt":event["publishedAt"],
            "text":"Екстрені відключення. Графіки не діють."}
    data=envelope(region,event_name(event),{},datetime.fromtimestamp(event["publishedAt"],KYIV),now,notice,event["sourceId"])
    data["operationalEvent"]=event
    return data

def barrier(event,data):
    """After restoration/uncertain notice do not republish earlier emergency or stale plans."""
    from normalize import timestamp
    if not event:return ""
    if event["kind"]=="emergency":
        # A failed notice poll is not cancellation. Only a newer explicitly
        # published official schedule/notice can supersede the cached event.
        if data.get("sourceOrigin")!="official" or data.get("publicationKind")=="observed":
            return "official_emergency_active"
        if timestamp(data)<=event["publishedAt"]:return "before_operational_transition"
        return ""
    if event["kind"]=="uncertain" and data.get("sourceOrigin")!="official":
        return "official_scope_uncertain"
    notice=data.get("operationalNotice") or {}
    if notice.get("publishedAt",0)>event["publishedAt"]:return ""
    if (notice.get("kind")=="emergency" or data.get("publicationKind")=="observed"
        or timestamp(data)<event["publishedAt"]):return "before_operational_transition"
    return ""
