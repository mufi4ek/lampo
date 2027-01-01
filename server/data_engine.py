"""First-party Lampo schedule adapters. No user addresses or authentication data."""
import asyncio
import aiohttp
import json
import weakref
from email.utils import parsedate_to_datetime
import re
import time
from datetime import datetime, date, timedelta, time as midnight
from urllib.parse import urlsplit
from urllib.robotparser import RobotFileParser
from normalize import KYIV, STAMP, timestamp, has_today, should_replace, day_publication
from reliability import confirmed_suspension, notice_suspends
import regional_adapters as regional
import regional09
import regional11
from adaptive_decoder import decode, decode_all
from source_registry import DTEK, sources, get as source_spec

VERSION = "0.16"
AGENT = f"LampoDataEngine/{VERSION} (+https://github.com/mufi4ek/lampo)"
STATES = {"yes":"11","no":"22","first":"21","second":"12","maybe":"33","mfirst":"31","msecond":"13"}
MAX_BYTES = 2 * 1024 * 1024
ROBOTS = {}
HOST_BACKOFF = {}
LOOP_GATES = weakref.WeakKeyDictionary()

class SourceRejected(ValueError):
    def __init__(self, code, retry_after=0):
        super().__init__(code)
        self.code = code
        self.retry_after = retry_after

def day_key(day):
    return str(int(datetime.combine(day, midnight(), KYIV).timestamp()))

def envelope(region, source, days, update, now, notice=None, source_id="engine:dtek"):
    if not update or update.tzinfo is None:
        raise SourceRejected("missing_timestamp")
    age = (now-update).total_seconds()
    if not -300 <= age < 86400:
        raise SourceRejected("timestamp_out_of_range")
    data = {"regionId":region,"source":source,"sourceKind":"operator","sourceOrigin":"official",
            "sourceId":source_id,"dataEngine":VERSION,"publicationKind":"published" if days else "notice",
            "fact":{"update":update.astimezone(KYIV).strftime(STAMP),"data":days},
            "attention":{"text":notice["text"]} if notice else None,
            "operationalNotice":notice,"lastUpdateStatus":{"ok":True,"status":"parsed"}}
    if day_key(now.date()) not in days and not confirmed_suspension(data,now):
        raise SourceRejected("missing_today")
    return data

def dated_envelope(region,source,days,publications,now,source_id):
    """Independent publication clocks: tomorrow never refreshes today."""
    today=day_key(now.date())
    if today not in days or today not in publications:
        raise SourceRejected("missing_today")
    data=envelope(region,source,days,publications[today],now,source_id=source_id)
    data["dayPublications"]={k:{"kind":"published","publishedAt":int(v.timestamp())}
                             for k,v in publications.items() if k in days}
    return data

def hours(cells):
    return {str(i+1):"s"+"".join(cells[i*2:i*2+2]) for i in range(24)}

def assignment(page,name):
    return decode(page,name)

def parsed_notice(page, now, decoded=None):
    # Accept only a structured, dated operator notice; undated banners/HTML
    # cannot establish the regional operating mode.
    try:
        raw=assignment(page,"attention") if decoded is None else decoded.get("attention")
        if not isinstance(raw,dict):
            return None
        text=raw.get("text")
        if not isinstance(text,str) or not 0<len(text)<=2400 or "<" in text:
            return None
        published=datetime.strptime(raw["update"],STAMP).replace(tzinfo=KYIV)
        if not -300 <= (now-published).total_seconds() < 21600:
            return None
        if not notice_suspends(text):
            return None
        return {"text":text,"publishedAt":int(published.timestamp()),"scope":"region","kind":"emergency"}
    except (ValueError,KeyError,TypeError,RecursionError):
        return None

def parse_dtek(region, page, groups, now):
    if region not in DTEK:
        raise SourceRejected("unknown_region")
    now=now.astimezone(KYIV)
    try:decoded,broken=decode_all(page)
    except (ValueError,RecursionError):raise SourceRejected("invalid_schedule_payload") from None
    notice=parsed_notice(page,now,decoded)
    try:
        fact=decoded.get("fact")
        if not isinstance(fact,dict):
            raise ValueError()
        update=datetime.strptime(fact.get("update") or fact.get("updateFact"),STAMP).replace(tzinfo=KYIV)
        raw=fact["data"]
    except (ValueError, KeyError, TypeError, RecursionError):
        if notice:
            return envelope(region,"ДТЕК · Lampo",{},datetime.fromtimestamp(notice["publishedAt"],KYIV),now,notice)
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
                pair=STATES.get(value,"00") if isinstance(value,str) else "00"
                if isinstance(value,str) and re.fullmatch(r"s[0-3]{2}",value):
                    pair=value[1:]
                cells.extend(pair)
            if any(c!="0" for c in cells):out["GPV"+group]=hours(cells)
        if out:days[key]=out
    if notice and (day_key(now.date()) not in days or not -300<=(now-update).total_seconds()<86400):
        days={}
        update=datetime.fromtimestamp(notice["publishedAt"],KYIV)
    return envelope(region,"ДТЕК · Lampo",days,update,now,notice)

def retry_delay(value):
    try:
        seconds=int(value)
    except (TypeError,ValueError):
        try:seconds=int(parsedate_to_datetime(value).timestamp()-time.time())
        except (TypeError,ValueError,OverflowError,AttributeError):seconds=0
    return max(0,min(3600,seconds))

async def read_bounded(session,url,limit=MAX_BYTES,*,schedule_day=None,binary=False):
    if binary and (schedule_day is not None or not regional11.IMAGE.fullmatch(url)):raise SourceRejected("unknown_source")
    options={"headers":{"User-Agent":AGENT,"Accept":"application/json,text/html,text/plain"},"allow_redirects":False}
    if binary:options["headers"]["Accept"]="image/png"
    if schedule_day is not None:
        # This public form only reads a date-based regional schedule. Never
        # permit arbitrary POST bodies, URLs, identity or address parameters.
        if url!=regional09.POE_URL or type(schedule_day) is not date:raise SourceRejected("unknown_source")
        options["data"]={"seldate":json.dumps({"date_in":schedule_day.strftime("%d-%m-%Y")})}
        request=session.post(url,**options)
    else:request=session.get(url,**options)
    async with request as response:
        if response.status==404 and url.endswith("/robots.txt"):return "User-agent: *\nDisallow:"
        if response.status!=200:raise SourceRejected("http_"+str(response.status),retry_delay(response.headers.get("Retry-After")))
        if binary and response.headers.get("Content-Type","").split(";")[0].strip().lower()!="image/png":raise SourceRejected("invalid_image_content_type")
        data=bytearray()
        async for part in response.content.iter_chunked(16384):
            data.extend(part)
            if len(data)>limit:raise SourceRejected("oversized_response")
        return bytes(data) if binary else data.decode("utf-8")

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
        except (ValueError,OSError) as exc:
            code=exc.code if isinstance(exc,SourceRejected) else "network_or_io"
            ROBOTS[host]=(now+900,None,"robots_"+code if not code.startswith("robots_") else code)
        else:ROBOTS[host]=(now+3600,parser,"")
    parser=ROBOTS[host][1]
    return parser is not None and parser.can_fetch("LampoDataEngine",url) and not (
        (parser.crawl_delay("LampoDataEngine") or 0)>300 or parser.request_rate("LampoDataEngine") is not None)

REFERENCE_CACHE={}
async def approved_read(session,url,*,schedule_day=None,binary=False):
    if binary and (schedule_day is not None or not regional11.IMAGE.fullmatch(url)):raise SourceRejected("unknown_source")
    if schedule_day is not None and (url!=regional09.POE_URL or type(schedule_day) is not date):raise SourceRejected("unknown_source")
    host=urlsplit(url).netloc.lower()
    loop=asyncio.get_running_loop()
    gates=LOOP_GATES.setdefault(loop,{})
    gate=gates.setdefault(host,{"lock":asyncio.Lock(),"last":0.0})
    async with gate["lock"]:
        now=time.monotonic()
        blocked=HOST_BACKOFF.get(host)
        if blocked and now<blocked[0]:raise SourceRejected(blocked[1])
        if not await permitted(session,url):
            policy=ROBOTS.get(host)
            reason=policy[2] if policy and len(policy)>2 and policy[2] else "robots_disallowed_or_rate_limited"
            if policy:ROBOTS[host]=(policy[0],policy[1],reason)
            raise SourceRejected(reason)
        policy=ROBOTS.get(host)
        if policy and policy[1]:
            delay=policy[1].crawl_delay("LampoDataEngine") or 0
            wait=gate["last"]+delay-time.monotonic()
            if wait>0:await asyncio.sleep(wait)
        gate["last"]=time.monotonic()
        try:
            return await read_bounded(session,url,schedule_day=schedule_day) if schedule_day is not None else await read_bounded(session,url,binary=True) if binary else await read_bounded(session,url)
        except SourceRejected as exc:
            if exc.code in ("http_403","http_429","http_503"):
                minimum=900 if exc.code=="http_403" else 300
                HOST_BACKOFF[host]=(time.monotonic()+max(minimum,exc.retry_after),exc.code)
            raise

async def reference(session,url,parse):
    value=REFERENCE_CACHE.get(url)
    if value and time.monotonic()<value[0]:
        return parse(value[1])
    raw=await approved_read(session,url)
    parsed=parse(raw)
    REFERENCE_CACHE[url]=(time.monotonic()+3600,raw)
    return parsed

async def fetch(session,region,key,url,groups,now):
    spec=source_spec(region,key,url)
    if spec is None:raise SourceRejected("unknown_source")
    async def read(url):
        if not spec.allows(url):raise SourceRejected("unknown_source")
        return await approved_read(session,url)
    async def ref(url,parse):
        if not spec.allows(url):raise SourceRejected("unknown_source")
        return await reference(session,url,parse)
    if key=="engine:mykolaiv":
        queues=await ref(regional.MK_QUEUES,lambda raw:regional.mk_queues(raw,groups))
        times=await ref(regional.MK_TIMES,regional.mk_times)
        return regional.parse_mykolaiv(await read(url),queues,times,now)
    if key=="engine:lviv":
        today=await read(url)
        try:tomorrow=await read(regional.LV_TOMORROW)
        except (ValueError,OSError,TimeoutError,aiohttp.ClientError):tomorrow=None
        return regional.parse_lviv(today,tomorrow,groups,now)
    if key=="engine:chernivtsi":
        today=await read(url)
        try:tomorrow=await read(regional.CV_TOMORROW)
        except (ValueError,OSError,TimeoutError,aiohttp.ClientError):tomorrow=None
        return regional.parse_chernivtsi(today,tomorrow,groups,now)
    if key==regional11.KEY:return await regional11.fetch(session,groups,now)
    if key=="engine:zaporizhzhia":return regional09.parse_zoe(await read(url),groups,now)
    if key=="engine:rivne":return regional09.parse_rivne(await read(url),groups,now)
    if key=="engine:poltava":
        today=await approved_read(session,url,schedule_day=now.astimezone(KYIV).date())
        try:tomorrow=await approved_read(session,url,schedule_day=now.astimezone(KYIV).date()+timedelta(days=1))
        except (ValueError,OSError,TimeoutError,aiohttp.ClientError):tomorrow=None
        return regional09.parse_poltava(today,tomorrow,groups,now)
    return parse_dtek(region,await read(url),groups,now)

def excluded_schedule(data):
    """Do not publish legacy YASNO schedules; address lookup is not affected."""
    return isinstance(data,dict) and any(
        "yasno" in str(data.get(field,"")).casefold() or "ясно" in str(data.get(field,"")).casefold()
        for field in ("source","sourceOrigin","sourceKind")
    )

def policy_blocked_hosts(provider):
    """Do not let a legacy adapter bypass a recent denial from an owned source."""
    now=time.monotonic()
    for host in getattr(provider,"hosts",()) or ():
        host=str(host).lower()
        blocked=HOST_BACKOFF.get(host)
        if blocked and now<blocked[0]:return True
        cached=ROBOTS.get(host)
        if cached and now<cached[0] and (cached[1] is None or len(cached)>2 and cached[2]):return True
    return False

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
    return sum(c!="0" for g in groups for h in range(1,25) for c in half_pair(current.get("GPV"+g,{}).get(str(h))))

def candidate_error(data,previous,now):
    if excluded_schedule(data):return "excluded_source"
    emergency=confirmed_suspension(data,now)
    if not has_today(data,now) and not emergency:return "missing_today"
    stamp=timestamp(data)
    if not stamp:return "missing_timestamp"
    if not -300<=now.timestamp()-stamp<86400:return "timestamp_out_of_range"
    prior_emergency=confirmed_suspension(previous,now)
    if prior_emergency and data.get("sourceOrigin")!="official":
        return "official_emergency_active"
    def effective_stamp(value):
        notice=(value or {}).get("operationalNotice")
        published=notice.get("publishedAt",0) if isinstance(notice,dict) else 0
        return max(timestamp(value),published if isinstance(published,int) else 0)
    if emergency:
        if previous and effective_stamp(previous)>effective_stamp(data):
            return "older_than_cache"
    elif not should_replace(previous,data,now):return "older_than_cache"
    if not emergency and previous:
        for day in (now.date(),now.date()+timedelta(days=1)):
            key=day_key(day)
            a,ak=day_publication(previous,key)
            b,bk=day_publication(data,key)
            if ak==bk=="published" and a and b and b<a:
                return "older_than_cache"
    if prior_emergency and not emergency and stamp<effective_stamp(previous):
        return "older_than_cache"
    return ""

def half_pair(value):
    if not isinstance(value,str):return "00"
    if re.fullmatch(r"s[0-3]{2}",value):return value[1:]
    return STATES.get(value,"00")

def rank_candidates(candidates,groups,now,previous):
    dates=[day_key(now.date()),day_key(now.date()+timedelta(days=1))]
    old=(previous or {}).get("fact",{}).get("data",{})
    allowed={"GPV"+g for g in groups}
    from rollover15 import protects_cached_day
    def preserves(data):
        if confirmed_suspension(data,now):return True
        new=data["fact"]["data"]
        for date in dates:
            if not protects_cached_day(data.get("regionId"),previous,date,now):continue
            for group,row in old.get(date,{}).items():
                if group not in allowed:continue
                if any(a!="0" and b=="0" for hour,value in row.items()
                       for a,b in zip(half_pair(value),half_pair(new.get(date,{}).get(group,{}).get(hour)))):return False
        return True
    def score(data):
        return (confirmed_suspension(data,now),coverage(data,groups,now)==48*len(groups),
                coverage(data,groups,now),data.get("sourceOrigin")=="official",timestamp(data),
                day_publication(data,dates[1])[0])
    return sorted((d for d in candidates if not candidate_error(d,previous,now) and preserves(d) and (confirmed_suspension(d,now) or coverage(d,groups,now)>0)),key=score,reverse=True)

