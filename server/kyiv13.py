"""Licensed Kyiv-only timetable fallback; no map API, no YASNO endpoint.
Source: https://github.com/Svitlobot-official/timetables (CC BY 4.0).
The dataset is derived, not an independent operator confirmation.
"""
import asyncio
import json
import re
import weakref
from datetime import datetime,timedelta
from collections import OrderedDict
from copy import deepcopy
from normalize import KYIV,STAMP
from regional09 import intervals

ROOT="https://raw.githubusercontent.com/Svitlobot-official/timetables/main/"
INDEX=ROOT+"index.json"
SOURCE_ID="mirror:svitlobot"
NAME="Світлобот · https://svitlobot.in.ua"
REGIONS={"kyiv":("kyiv",tuple(f"{i}.1" for i in range(1,61))),
         "kyiv-region":("kyiv_oblast",tuple(f"{i}.{j}" for i in range(1,7) for j in (1,2)))}
MAX_INDEX=256*1024
MAX_GROUP=16*1024
MAX_AGE=86400
CACHE=OrderedDict()
GATES=weakref.WeakKeyDictionary()
BACKOFF=weakref.WeakKeyDictionary()
# Explicit slot meanings documented by the dataset.
SLOT={0:"11",1:"22",2:"21",3:"12"}

def reject(code):
    from data_engine import SourceRejected
    raise SourceRejected(code)

def stamp(value,now,max_age=MAX_AGE):
    if not isinstance(value,str):reject("invalid_svitlobot_timestamp")
    try:dt=datetime.fromisoformat(value.replace("Z","+00:00"))
    except ValueError:reject("invalid_svitlobot_timestamp")
    if dt.tzinfo is None or not -300<=(now-dt).total_seconds()<max_age:reject("stale_svitlobot_publication")
    return dt.astimezone(KYIV)

def index_rows(raw,region,now,max_age=MAX_AGE):
    if region not in REGIONS:reject("unknown_region")
    upstream,groups=REGIONS[region]
    if not isinstance(raw,dict) or raw.get("source")!="https://svitlobot.in.ua" or raw.get("license")!="CC BY 4.0" or raw.get("timezone")!="Europe/Kyiv":
        reject("invalid_svitlobot_index")
    rows=raw.get("groups")
    if not isinstance(rows,list) or len(rows)>600:reject("invalid_svitlobot_index")
    result={}
    for row in rows:
        if not isinstance(row,dict):reject("invalid_svitlobot_index")
        if row.get("region")!=upstream:continue
        group=row.get("group")
        if group not in groups or group in result or row.get("file")!=f"{upstream}/{group}.json":reject("invalid_svitlobot_index")
        stamp(row.get("updated_at"),now,max_age)
        result[group]=row["updated_at"]
    if set(result)!=set(groups):reject("incomplete_svitlobot_index")
    return result

def group_plan(raw,region,group,index_version,now,max_age=MAX_AGE):
    upstream,groups=REGIONS[region]
    if not isinstance(raw,dict) or raw.get("region")!=upstream or raw.get("group")!=group or group not in groups:
        reject("wrong_svitlobot_group")
    if any("yasno" in str(raw.get(k,"")).casefold() or "ясно" in str(raw.get(k,"")).casefold() for k in ("source","source_name","source_url","provider")):
        reject("excluded_source")
    if raw.get("updated_at")!=index_version:reject("svitlobot_snapshot_changed")
    updated=stamp(index_version,now,max_age)
    published=stamp(raw.get("source_updated_at"),now,max_age)
    if published>updated+timedelta(minutes=5):reject("invalid_svitlobot_timestamp")
    week=now.date()-timedelta(days=now.weekday())
    # Monday may briefly retain Sunday's export with a published Monday row.
    # Allow that explicit eighth day only, never recycle the weekly template.
    previous_week=now.weekday()==0 and raw.get("week_start")== (week-timedelta(days=7)).isoformat()
    if previous_week:week-=timedelta(days=7)
    elif raw.get("week_start")!=week.isoformat():reject("wrong_svitlobot_week")
    days=raw.get("days")
    if not isinstance(days,list) or not 1<=len(days)<=8:reject("invalid_svitlobot_days")
    valid_dates={(week+timedelta(days=i)).isoformat() for i in range(8 if now.weekday()==6 or previous_week else 7)}
    wanted={now.date().isoformat(),(now.date()+timedelta(days=1)).isoformat()}
    out={};seen=set()
    for row in days:
        if not isinstance(row,dict):reject("invalid_svitlobot_days")
        day=row.get("date")
        if not isinstance(day,str) or day not in valid_dates or day in seen:reject("invalid_svitlobot_days")
        seen.add(day)
        if day not in wanted:continue
        cells,spans=row.get("slots"),row.get("outages")
        if cells is None and spans is None:continue
        if not isinstance(cells,list) or len(cells)!=24 or any(type(v) is not int or v not in SLOT for v in cells):
            reject("invalid_svitlobot_slots")
        if not isinstance(spans,list) or len(spans)>24:reject("invalid_svitlobot_intervals")
        if any(not isinstance(v,list) or len(v)!=2 or not all(isinstance(x,str) and re.fullmatch(r"\d{2}:\d{2}",x) for x in v) for v in spans):
            reject("invalid_svitlobot_intervals")
        expected="".join(SLOT[v] for v in cells)
        try:actual="".join(intervals(", ".join("-".join(v) for v in spans))) if spans else "1"*48
        except ValueError:reject("invalid_svitlobot_intervals")
        if expected!=actual:reject("svitlobot_interval_mismatch")
        out[day]={str(i+1):"s"+SLOT[v] for i,v in enumerate(cells)}
    return out,published

def combine(region,plans,now,max_age=MAX_AGE):
    from data_engine import day_key,VERSION
    upstream,groups=REGIONS[region]
    if set(plans)!=set(groups):reject("incomplete_svitlobot_groups")
    today=now.date();days={};publications={}
    for day in (today,today+timedelta(days=1)):
        key=day.isoformat()
        rows={f"GPV{g}":plans[g][0][key] for g in groups if key in plans[g][0]}
        # The complete regional set is mandatory. Partial tomorrow is omitted.
        if len(rows)!=len(groups):
            if day==today:reject("incomplete_svitlobot_today")
            continue
        publication=min(plans[g][1] for g in groups)
        stamp(publication.isoformat(),now,max_age)
        dk=day_key(day);days[dk]=rows
        publications[dk]={"kind":"published","publishedAt":int(publication.timestamp())}
    current=publications[day_key(today)]["publishedAt"]
    return {"regionId":region,"source":NAME,"sourceId":SOURCE_ID,"sourceKind":"dtek-mirror",
            "sourceOrigin":"third-party-mirror","dataEngine":VERSION,"sourceAttribution":{"name":"Світлобот","url":"https://svitlobot.in.ua","license":"CC BY 4.0","dataset":"https://github.com/Svitlobot-official/timetables","operatorVerified":False},
            "publicationKind":"published","fact":{"update":datetime.fromtimestamp(current,KYIV).strftime(STAMP),"data":days},
            "dayPublications":publications,"attention":None,"lastUpdateStatus":{"ok":True,"status":"parsed"}}

def check_backoff():
    loop=asyncio.get_running_loop()
    if loop.time()<BACKOFF.get(loop,0):reject("svitlobot_backoff")

def http_failure(status,headers):
    from data_engine import SourceRejected,retry_delay
    delay=retry_delay(headers.get("Retry-After"))
    if status in (403,429,503):
        loop=asyncio.get_running_loop()
        delay=max(delay,{403:900,429:60,503:60}[status])
        BACKOFF[loop]=max(BACKOFF.get(loop,0),loop.time()+delay)
    return SourceRejected("http_"+str(status),delay)

async def read_public(session,url):
    # Published GitHub dataset explicitly allows automated use. Never request
    # the separate restricted map API, arbitrary URLs, or redirects.
    allowed={ROOT+f"{upstream}/{g}.json" for upstream,groups in REGIONS.values() for g in groups}
    if url!=INDEX and url not in allowed:reject("unknown_source")
    limit=MAX_INDEX if url==INDEX else MAX_GROUP
    gate=GATES.setdefault(asyncio.get_running_loop(),asyncio.Semaphore(5))
    from data_engine import AGENT
    async with gate:
        check_backoff()
        async with session.get(url,headers={"User-Agent":AGENT,"Accept":"application/json"},allow_redirects=False) as response:
            if response.status!=200:
                raise http_failure(response.status,response.headers)
            data=bytearray()
            async for chunk in response.content.iter_chunked(8192):
                data.extend(chunk)
                if len(data)>limit:reject("oversized_response")
    try:return json.loads(data)
    except (ValueError,RecursionError):reject("invalid_svitlobot_json")

async def _snapshot(session,region,now,max_age):
    if region not in REGIONS:reject("unknown_region")
    now=now.astimezone(KYIV)
    upstream,groups=REGIONS[region]
    versions=index_rows(await read_public(session,INDEX),region,now,max_age)
    changed=any((region,g,versions[g],now.date()) not in CACHE for g in groups)
    async def one(group):
        key=(region,group,versions[group],now.date())
        hit=CACHE.get(key)
        if hit:
            CACHE.move_to_end(key)
            # Revalidate age against now; an unchanged index is not a refresh.
            stamp(hit[1].isoformat(),now,max_age)
            return group,deepcopy(hit)
        raw=await read_public(session,ROOT+f"{upstream}/{group}.json")
        plan=group_plan(raw,region,group,versions[group],now,max_age)
        CACHE[key]=deepcopy(plan)
        CACHE.move_to_end(key)
        while len(CACHE)>144:CACHE.popitem(last=False)
        return group,plan
    # Cancel outstanding requests on any invalid member or caller timeout.
    tasks=[asyncio.create_task(one(g)) for g in groups]
    try:
        plans=dict(await asyncio.gather(*tasks))
        if changed and index_rows(await read_public(session,INDEX),region,now,max_age)!=versions:
            reject("svitlobot_snapshot_changed")
        return combine(region,plans,now,max_age)
    finally:
        for task in tasks:
            if not task.done():task.cancel()
        await asyncio.gather(*tasks,return_exceptions=True)


async def fetch(session,region,now,*,max_age=MAX_AGE):
    """Retry a concurrent publication once, never retry a denied request here."""
    from data_engine import SourceRejected
    for attempt in range(2):
        try:return await _snapshot(session,region,now,max_age)
        except SourceRejected as exc:
            if exc.code!="svitlobot_snapshot_changed" or attempt:raise
