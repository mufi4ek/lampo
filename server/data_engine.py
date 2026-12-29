"""First-party Lampo schedule adapters. No user addresses or authentication data."""
import json
import re
import time
from datetime import datetime, timedelta, time as midnight
from urllib.parse import urlsplit
from urllib.robotparser import RobotFileParser
from normalize import KYIV, STAMP

VERSION = "0.1"
AGENT = "LampoDataEngine/0.1 (+https://github.com/mufi4ek/lampo)"
YASNO = {"kyiv": (25, 902), "dnipro": (3, 301), "cek": (3, 303)}
DTEK = {"kyiv":"kem", "kyiv-region":"krem", "odesa":"oem", "dnipro":"dnem", "cek":"dnem"}
STATES = {"yes":"11","no":"22","first":"21","second":"12","maybe":"33","mfirst":"31","msecond":"13"}
MAX_BYTES = 2 * 1024 * 1024
ROBOTS = {}

class SourceRejected(ValueError):
    def __init__(self, code):
        super().__init__(code)
        self.code = code

def sources(region):
    result = []
    if region in YASNO:
        r,d = YASNO[region]
        result.append(("engine:yasno", "YASNO · Lampo", f"https://app.yasno.ua/api/blackout-service/public/shutdowns/regions/{r}/dsos/{d}/planned-outages"))
    if region in DTEK:
        result.append(("engine:dtek", "ДТЕК · Lampo", f"https://www.dtek-{DTEK[region]}.com.ua/ua/shutdowns"))
    return result

def day_key(day):
    return str(int(datetime.combine(day, midnight(), KYIV).timestamp()))

def envelope(region, source, days, update, now, notes=None):
    if day_key(now.date()) not in days:
        raise SourceRejected("missing_today")
    if not update or update.tzinfo is None:
        raise SourceRejected("missing_timestamp")
    age = (now-update).total_seconds()
    if not -300 <= age < 86400:
        raise SourceRejected("timestamp_out_of_range")
    return {"regionId":region,"source":source,"sourceKind":"operator","sourceOrigin":"official",
            "dataEngine":VERSION,"fact":{"update":update.astimezone(KYIV).strftime(STAMP),"data":days},
            "attention":{"text":notes} if notes else None,"lastUpdateStatus":{"ok":True,"status":"parsed"}}

def hours(cells):
    return {str(i+1):"s"+"".join(cells[i*2:i*2+2]) for i in range(24)}

def parse_dtek(region, page, groups, now):
    match = re.search(r"\bDisconSchedule\s*\.\s*fact\s*=\s*",page)
    if not match:
        raise SourceRejected("missing_schedule_payload")
    try:
        fact,_ = json.JSONDecoder().raw_decode(page,match.end())
        update=datetime.strptime(fact["update"],STAMP).replace(tzinfo=KYIV)
        raw=fact["data"]
    except (ValueError, KeyError, TypeError, RecursionError):
        raise SourceRejected("invalid_schedule_payload") from None
    if not isinstance(raw,dict) or len(raw)>7:
        raise SourceRejected("invalid_schedule_days")
    allowed=set(groups); days={}
    for day in (now.date(),now.date()+timedelta(days=1)):
        key=day_key(day)
        if key not in raw:continue
        block=raw[key]
        if not isinstance(block,dict) or len(block)>300:raise SourceRejected("invalid_groups")
        out={}
        for group in allowed:
            upstream="GPV"+group
            if region=="cek":
                n,sub=group.split(".")
                upstream=f"GPV{1000+int(n)}.{sub}"
            row=block.get(upstream)
            if not isinstance(row,dict):continue
            cells=[]
            for i in range(1,25):
                value=row.get(str(i))
                cells.extend(STATES.get(value,"00") if isinstance(value,str) else "00")
            if any(c!="0" for c in cells):out["GPV"+group]=hours(cells)
        if out:days[key]=out
    return envelope(region,"ДТЕК · Lampo",days,update,now)

def parse_time(value):
    if not isinstance(value,str) or len(value)>64:raise SourceRejected("invalid_timestamp")
    try:t=datetime.fromisoformat(value.replace("Z","+00:00"))
    except ValueError:raise SourceRejected("invalid_timestamp") from None
    if not t.tzinfo:raise SourceRejected("invalid_timestamp")
    return t.astimezone(KYIV)

def minute_slots(raw):
    """Require explicit coverage, never assume a missing interval is power-on."""
    if not isinstance(raw,list) or len(raw)>200:raise SourceRejected("invalid_slots")
    minute=["0"]*1440
    for slot in raw:
        if not isinstance(slot,dict):raise SourceRejected("invalid_slot")
        start,end,kind=slot.get("start"),slot.get("end"),slot.get("type")
        if type(start) is not int or type(end) is not int or not 0<=start<end<=1440:raise SourceRejected("invalid_interval")
        if kind=="NotPlanned":state="1"
        elif kind=="Definite":state="2"
        elif isinstance(kind,str) and kind.startswith(("Possib","Probab")):state="3"
        else:raise SourceRejected("unknown_slot_type")
        if any(c!="0" for c in minute[start:end]):raise SourceRejected("overlapping_intervals")
        minute[start:end]=[state]*(end-start)
    cells=[]
    for i in range(0,1440,30):
        values=set(minute[i:i+30])
        cells.append(values.pop() if len(values)==1 else "0" if "0" in values else "3")
    return cells

def parse_yasno(region, payload, groups, now):
    if not isinstance(payload,dict) or len(payload)>200:raise SourceRejected("invalid_groups")
    days={}; updates=[]; emergency=set()
    for group in groups:
        item=payload.get(group)
        if not isinstance(item,dict):continue
        for field,expected in (("today",now.date()),("tomorrow",now.date()+timedelta(days=1))):
            entry=item.get(field)
            if not isinstance(entry,dict) or entry.get("status")=="WaitingForSchedule":continue
            if parse_time(entry.get("date")).date()!=expected:continue
            status=entry.get("status")
            if status=="NoOutages":cells=["1"]*48
            elif status=="EmergencyShutdowns":
                cells=["0"]*48
                if field=="today":emergency.add(group)
            elif status=="ScheduleApplies":cells=minute_slots(entry.get("slots"))
            else:continue
            updates.append(parse_time(item.get("updatedOn")))
            days.setdefault(day_key(expected),{})["GPV"+group]=hours(cells)
    notes="Екстрені відключення: графіки не діють." if groups and emergency==set(groups) else None
    # Unknown-only or partial emergency rows cannot masquerade as confirmed power.
    return envelope(region,"YASNO · Lampo",days,min(updates) if updates else None,now,notes)

async def read_bounded(session,url,limit=MAX_BYTES):
    async with session.get(url,headers={"User-Agent":AGENT,"Accept":"application/json,text/html,text/plain"},allow_redirects=False) as response:
        if response.status==404 and url.endswith("/robots.txt"):return "User-agent: *\nDisallow:"
        if response.status!=200:raise SourceRejected("http_"+str(response.status))
        data=bytearray()
        async for part in response.content.iter_chunked(16384):
            data.extend(part)
            if len(data)>limit:raise SourceRejected("oversized_response")
        return data.decode("utf-8")

async def permitted(session,url):
    """Respect robots.txt; unavailable policy or explicit exclusion means do not crawl."""
    host=urlsplit(url).netloc
    now=time.monotonic()
    cached=ROBOTS.get(host)
    if not cached or now>=cached[0]:
        try:
            raw=await read_bounded(session,"https://"+host+"/robots.txt",65536)
            if "<html" in raw.lower() or not re.search(r"(?im)^\s*user-agent\s*:",raw):
                raise SourceRejected("robots_unavailable")
            parser=RobotFileParser();parser.parse(raw.splitlines())
        except (ValueError,OSError):
            ROBOTS[host]=(now+900,None)
        else:ROBOTS[host]=(now+3600,parser)
    parser=ROBOTS[host][1]
    return parser is not None and parser.can_fetch("LampoDataEngine",url) and not (
        (parser.crawl_delay("LampoDataEngine") or 0)>300 or parser.request_rate("LampoDataEngine") is not None)

async def fetch(session,region,key,url,groups,now):
    if not await permitted(session,url):raise SourceRejected("robots_unavailable_or_disallowed")
    raw=await read_bounded(session,url)
    if key=="engine:yasno":return parse_yasno(region,json.loads(raw),groups,now)
    if key=="engine:dtek":return parse_dtek(region,raw,groups,now)
    raise SourceRejected("unknown_source")

def regional_provider(provider,region):
    # Existing DTEK/YASNO classes duplicate our owned adapters; mirror has a
    # separate fallback path, never relabel it as official.
    name=type(provider).__name__
    return name not in ("OutageDataUa","AddressSource") and not (
        region in DTEK and name in ("DtekPage","Yasno")) and getattr(provider,"official",False)

def known(value):
    return isinstance(value,str) and (value in STATES or re.fullmatch(r"s[1-3]{2}",value) is not None)

def coverage(data,groups,now):
    current=data.get("fact",{}).get("data",{}).get(day_key(now.date()),{})
    return sum(known(current.get("GPV"+g,{}).get(str(h))) for g in groups for h in range(1,25))

def rank_candidates(candidates,groups,now,previous):
    from reliability import suspension
    from normalize import timestamp
    dates=[day_key(now.date()),day_key(now.date()+timedelta(days=1))]
    old=(previous or {}).get("fact",{}).get("data",{})
    def preserves(data):
        if suspension(data):return True
        new=data["fact"]["data"]
        for date in dates:
            for group,row in old.get(date,{}).items():
                if group not in {"GPV"+g for g in groups}:continue
                if any(known(value) and not known(new.get(date,{}).get(group,{}).get(hour)) for hour,value in row.items()):return False
        return True
    def score(data):
        return (suspension(data),coverage(data,groups,now)==24*len(groups),
                coverage(data,groups,now),data.get("sourceKind")=="operator",timestamp(data))
    return sorted((d for d in candidates if preserves(d) and (suspension(d) or coverage(d,groups,now)>0)),key=score,reverse=True)
