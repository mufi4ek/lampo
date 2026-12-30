"""First-party Lampo schedule adapters. No user addresses or authentication data."""
import json
import re
import time
from datetime import datetime, timedelta, time as midnight
from urllib.parse import urlsplit
from urllib.robotparser import RobotFileParser
from normalize import KYIV, STAMP

VERSION = "0.3"
AGENT = "LampoDataEngine/0.3 (+https://github.com/mufi4ek/lampo)"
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
    if not any(key==k and url==u for k,_,u in sources(region)):
        raise SourceRejected("unknown_source")
    if not await permitted(session,url):raise SourceRejected("robots_unavailable_or_disallowed")
    return parse_dtek(region,await read_bounded(session,url),groups,now)

def excluded_schedule(data):
    """Do not publish legacy YASNO schedules; address lookup is not affected."""
    return isinstance(data,dict) and any(
        "yasno" in str(data.get(field,"")).casefold() or "ясно" in str(data.get(field,"")).casefold()
        for field in ("source","sourceOrigin","sourceKind")
    )

def regional_provider(provider,region):
    # YASNO is excluded from schedules globally, including future library entries.
    # Its AddressLookup remains available through the existing address API.
    name=type(provider).__name__
    label=str(getattr(provider,"name",""))
    hosts=getattr(provider,"hosts",()) or ()
    if "yasno" in (name+" "+label).casefold() or "ясно" in label.casefold():
        return False
    if any(str(host).casefold()=="yasno.ua" or str(host).casefold().endswith(".yasno.ua") for host in hosts):
        return False
    return name not in ("OutageDataUa","AddressSource") and not (
        region in DTEK and name=="DtekPage") and getattr(provider,"official",False)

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
        return (suspension(data) and data.get("sourceOrigin")=="official",coverage(data,groups,now)==24*len(groups),
                coverage(data,groups,now),data.get("sourceKind")=="operator",timestamp(data))
    return sorted((d for d in candidates if not excluded_schedule(d) and preserves(d) and (suspension(d) or coverage(d,groups,now)>0)),key=score,reverse=True)
