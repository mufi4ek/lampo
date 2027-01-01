"""Explicit opt-in transport for an operator-authorized HTTPS JSON export.

No built-in private endpoint, impersonation, guessed credentials or website bypass.
An operator must grant access and agree the export schema before enabling this.
"""
import asyncio
import json
import os
import re
import time
from datetime import datetime,timedelta
from urllib.parse import urlsplit
from normalize import KYIV

KEY="engine:dtek-partner"
NAME="ДТЕК · погоджений канал"
REGIONS={"kyiv":"KYIV","kyiv-region":"KYIV_REGION"}
BACKOFF={}
MAX_BYTES=512*1024

def config(region):
    suffix=REGIONS.get(region)
    if not suffix:return None
    prefix="LAMPO_DTEK_"+suffix+"_"
    if os.environ.get(prefix+"AUTHORIZED")!="1":return None
    url=os.environ.get(prefix+"URL","")
    token=os.environ.get(prefix+"TOKEN","")
    try:
        p=urlsplit(url)
        if (p.scheme!="https" or not p.hostname or p.username or p.password or
            p.port not in (None,443) or p.fragment or p.query or not p.path or
            not re.fullmatch(r"[A-Za-z0-9.-]+",p.hostname) or
            "." not in p.hostname or any(c in url for c in "\r\n\\") or
            any(c in token for c in "\r\n") or len(token)>4096):
            return None
    except ValueError:return None
    return url,token

def reject(code):
    from data_engine import SourceRejected
    raise SourceRejected(code)

def publication(value,now,age=86400):
    if not isinstance(value,str) or len(value)>40:reject("partner_timestamp")
    try:stamp=datetime.fromisoformat(value.replace("Z","+00:00"))
    except ValueError:reject("partner_timestamp")
    if stamp.tzinfo is None or not -300<=(now-stamp).total_seconds()<age:
        reject("partner_timestamp")
    return stamp.astimezone(KYIV)

def parse(raw,region,groups,now):
    from data_engine import day_key,dated_envelope,envelope,hours
    if not isinstance(raw,dict) or raw.get("schema")!="lampo-official-schedule-v1" or raw.get("region")!=region:
        reject("partner_schema")
    if raw.get("timezone")!="Europe/Kyiv":reject("partner_timezone")
    mode=raw.get("mode")
    if mode=="emergency":
        if raw.get("scope")!="region" or raw.get("days") not in (None,[]):
            reject("partner_emergency_scope")
        stamp=publication(raw.get("publishedAt"),now,21600)
        notice={"kind":"emergency","scope":"region","publishedAt":int(stamp.timestamp()),
                "text":"Екстрені відключення. Графіки не діють."}
        return envelope(region,NAME,{},stamp,now,notice,KEY)
    if mode!="scheduled":reject("partner_mode")
    rows=raw.get("days"); expected=set(groups)
    if not expected or not isinstance(rows,list) or not 1<=len(rows)<=2:
        reject("partner_days")
    dates={now.date().isoformat():now.date(),(now.date()+timedelta(days=1)).isoformat():now.date()+timedelta(days=1)}
    days={};stamps={}
    for row in rows:
        if not isinstance(row,dict) or not isinstance(row.get("date"),str) or row["date"] not in dates:
            reject("partner_day")
        key=day_key(dates[row["date"]])
        if key in days:reject("partner_duplicate_day")
        stamp=publication(row.get("publishedAt"),now)
        cells=row.get("groups")
        if not isinstance(cells,dict) or set(cells)!=expected:reject("partner_groups")
        if any(not isinstance(v,str) or not re.fullmatch("[123]{48}",v) for v in cells.values()):
            reject("partner_slots")
        days[key]={"GPV"+g:hours(v) for g,v in cells.items()}
        stamps[key]=stamp
    return dated_envelope(region,NAME,days,stamps,now,KEY)

def loads(raw):
    def unique(pairs):
        out={}
        for k,v in pairs:
            if k in out:reject("partner_duplicate_key")
            out[k]=v
        return out
    try:return json.loads(raw,object_pairs_hook=unique,parse_constant=lambda v:reject("partner_json"))
    except (ValueError,UnicodeError,RecursionError) as exc:
        from data_engine import SourceRejected
        if isinstance(exc,SourceRejected):raise
        reject("partner_json")

async def fetch(session,region,groups,now):
    from data_engine import AGENT,SourceRejected,retry_delay
    setting=config(region)
    if not setting:reject("partner_not_configured")
    url,token=setting
    if time.monotonic()<BACKOFF.get(region,0):reject("partner_backoff")
    headers={"User-Agent":AGENT,"Accept":"application/json"}
    if token:headers["Authorization"]="Bearer "+token
    # This endpoint is supplied and explicitly approved by the operator, not
    # discovered by scraping; do not follow redirects or send credentials elsewhere.
    async with session.get(url,headers=headers,allow_redirects=False) as response:
        if response.status!=200:
            delay=retry_delay(response.headers.get("Retry-After"))
            if response.status in (401,403,429,503):
                delay=max(delay,900 if response.status in (401,403) else 300)
                BACKOFF[region]=time.monotonic()+delay
            raise SourceRejected("partner_http_"+str(response.status),delay)
        if response.headers.get("Content-Type","").split(";")[0].strip().lower()!="application/json":
            reject("partner_content_type")
        data=bytearray()
        async for chunk in response.content.iter_chunked(16384):
            data.extend(chunk)
            if len(data)>MAX_BYTES:reject("partner_size")
    return parse(loads(data),region,groups,now)
