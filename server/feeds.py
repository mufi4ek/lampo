"""Public JSON feeds, validated without changing half-hour meanings."""
import json
import asyncio
import aiohttp
import re
from datetime import datetime, timedelta
from normalize import KYIV, STAMP, timestamp

DTEK = {"kyiv-region", "kyiv", "odesa", "dnipro"}
ROOT = "https://raw.githubusercontent.com/"
FEEDS = {r: (ROOT+"uapowerguardkit/outage-data-ua/main/data/"+r+".json", r, "ДТЕК · outage-data-ua") for r in DTEK}
for r, file, external in (
    ("cherkasy-oe","Cherkasyoblenergo","Cherkasy"),
    ("chernihiv-oe","Chernihivoblenergo","Chernihivoblenergo"),
    ("kharkiv-oe","Kharkivoblenerho","Kharkiv"),
    ("khmelnytskyi-oe","Khmelnytskoblenerho","Khmelnytskoblenerho"),
    ("lviv-oe","Lvivoblenerho","Lviv"),
    ("poltava-oe","Poltavaoblenergo","Poltava"),
    ("prykarpattia-oe","Prykarpattiaoblenerho","Ivano-Frankivsk"),
    ("rivne-oe","Rivneoblenergo","Rivne"),
    ("ternopil-oe","Ternopiloblenerho","Ternopil"),
    ("zakarpattia-oe","Zakarpattiaoblenerho","Uzhhorod"),
    ("zaporizhzhia-oe","Zaporizhzhiaoblenergo","Zaporizhzhia"),
    ("zhytomyr-oe","Zhytomyroblenergo","Zhytomyr"),
):
    FEEDS[r]=(ROOT+"yaroslav2901/OE_OUTAGE_DATA/main/data/"+file+".json",external,"Обленерго · OE_OUTAGE_DATA")
FEEDS["vinnytsia-oe"]=(ROOT+"vn-progr/gpv-voe-vinnytsia/main/data/Vinnytsiaoblenerho.json","vinnytsia","Вінницяобленерго · gpv-voe-vinnytsia")
FEEDS["cek"]=(ROOT+"szheliab/DNIPRO_CEK_PARSER/main/out/cek.json","dnipro","ЦЕК · DNIPRO_CEK_PARSER")
FEEDS["chernivtsi-oe"]=(ROOT+"ABovsh/svitlyachok-data/main/data/chernivtsi.json","chernivtsi","Чернівціобленерго · svitlyachok-data")
VALID={"yes","no","maybe","first","second","mfirst","msecond","unknown"}
GROUP=re.compile(r"GPV[0-9]{1,4}(?:\.[0-9]{1,2})?")
PAIR=re.compile(r"s[0-3]{2}")

def constrain_groups(data, region, groups):
    """Do not mix operators or old renumbered groups when switching sources."""
    allowed={"GPV"+g for g in groups}
    days=data["fact"]["data"]
    for day,values in list(days.items()):
        days[day]={g:h for g,h in values.items() if g in allowed}
        if not days[day]:del days[day]
    if isinstance(data.get("dayPublications"),dict):
        data["dayPublications"]={k:v for k,v in data["dayPublications"].items() if k in days}
    return data

def convert(region, raw, now):
    _, expected, source=FEEDS[region]
    if region=="chernivtsi-oe":
        if raw.get("region")!=expected: raise ValueError("region mismatch")
        days={}
        for day,groups in raw["days"].items():
            key=str(int(datetime.fromisoformat(day).replace(tzinfo=KYIV).timestamp()))
            out={}
            for group, cells in groups.items():
                if not re.fullmatch(r"(?:[1-9]|1[012])",group) or not re.fullmatch("[013]{48}",cells): continue
                cells=cells.translate(str.maketrans("013","213"))
                out["GPV"+group]={str(h+1):"s"+cells[2*h:2*h+2] for h in range(24)}
            days[key]=out
        raw={"regionId":expected,"fact":{"data":days,"update":datetime.fromisoformat(raw["updated"]).astimezone(KYIV).strftime(STAMP)}}
    if raw.get("regionId")!=expected: raise ValueError("region mismatch")
    status=raw.get("lastUpdateStatus") or {}
    if status.get("ok") is False or status.get("status")=="error": raise ValueError("upstream failed")
    fact=raw["fact"]
    days={}
    for key, groups in fact["data"].items():
        day=datetime.fromtimestamp(int(key),KYIV).date()
        if day not in (now.date(),now.date()+timedelta(days=1)): continue
        if not isinstance(groups,dict): continue
        out={}
        for group,hours in groups.items():
            if not GROUP.fullmatch(group) or not isinstance(hours,dict): continue
            if region=="dnipro" and not re.fullmatch(r"GPV(?:[1-9]|1[0-8])\.1",group): continue
            if region=="kyiv" and not re.fullmatch(r"GPV(?:[1-9]|[1-5][0-9]|60)\.1",group): continue
            normalized={}
            for h in range(1,25):
                value=hours.get(str(h))
                normalized[str(h)]=value if isinstance(value,str) and (value in VALID or PAIR.fullmatch(value)) else "s00"
            if any(v not in ("s00","unknown") for v in normalized.values()): out[group]=normalized
        if out: days[str(int(datetime.combine(day,datetime.min.time(),KYIV).timestamp()))]=out
    data={"regionId":region,"source":source,"sourceKind":"dtek-mirror" if region in DTEK else "public-mirror",
          "fact":{"update":fact.get("update") or fact.get("updateFact") or "","data":days},
          "sourceOrigin":"third-party-mirror","attention":None,"lastUpdateStatus":{"ok":True,"status":"parsed"}}
    today=str(int(datetime.combine(now.date(),datetime.min.time(),KYIV).timestamp()))
    if today not in days or not timestamp(data) or timestamp(data)>now.timestamp()+300: raise ValueError("invalid date or publication time")
    return data

async def fetch_legacy_mirror(session,region,now):
    url=FEEDS[region][0]
    priority=region in ("kyiv","kyiv-region")
    if priority:
        from kyiv13 import check_backoff,http_failure
        check_backoff()
    async with session.get(url,headers={"User-Agent":"Lampo/0.5 (+https://github.com/mufi4ek/lampo)","Accept":"application/json"},allow_redirects=False) as response:
        if priority and response.status!=200:raise http_failure(response.status,response.headers)
        response.raise_for_status()
        chunks=bytearray()
        async for chunk in response.content.iter_chunked(16384):
            chunks.extend(chunk)
            if len(chunks)>2*1024*1024: raise ValueError("oversized feed")
        raw=json.loads(chunks)
        if region in ("kyiv","kyiv-region"):
            from data_engine import SourceRejected
            meta=raw.get("meta") if isinstance(raw,dict) else None
            if isinstance(meta,dict) and ("emergency" in meta and meta["emergency"] is not False
                                          or meta.get("bulletin") in ("active","partial","disruption")):
                raise SourceRejected("mirror_operational_uncertain")
        return convert(region,raw,now)

async def fetch_mirror(session,region,now,previous=None,*,allow_stale=False):
    if region not in ("kyiv","kyiv-region"):return await fetch_legacy_mirror(session,region,now)
    from data_engine import SourceRejected,candidate_error,coverage,rank_candidates
    from adaptive_core import validate,select
    import kyiv13
    groups=kyiv13.REGIONS[region][1]
    def eligible(candidate):
        candidate=constrain_groups(candidate,region,groups)
        return not (validate(candidate,region,groups,now) or candidate_error(candidate,previous,now))
    legacy=None
    try:
        candidate=await asyncio.wait_for(fetch_legacy_mirror(session,region,now),8)
        if eligible(candidate):
            legacy=candidate
            # No need to fetch a second dataset if both days are complete and
            # the legacy snapshot does not regress the known publication.
            if (coverage(candidate,groups,now)==48*len(groups)
                and coverage(candidate,groups,now+timedelta(days=1))==48*len(groups)
                and rank_candidates([candidate],groups,now,previous)):
                return candidate
    except (ValueError,OSError,TimeoutError,aiohttp.ClientError) as exc:
        if isinstance(exc,SourceRejected) and exc.code in ("mirror_operational_uncertain","http_403","http_429","http_503","svitlobot_backoff"):raise
    try:
        if allow_stale:
            from stale17 import MAX_AGE
            alternate=await kyiv13.fetch(session,region,now,max_age=MAX_AGE)
        else:alternate=await kyiv13.fetch(session,region,now)
    except (ValueError,OSError,TimeoutError,aiohttp.ClientError):
        if legacy is not None and rank_candidates([legacy],groups,now,previous):return legacy
        raise
    candidates=([legacy] if legacy is not None else [])+([alternate] if eligible(alternate) else [])
    ranked,quality=select(region,candidates,groups,now,previous)
    if ranked:return ranked[0]
    if allow_stale:
        from stale17 import can_bootstrap,preview
        if can_bootstrap(region,previous,now):
            stale=preview(alternate,region,groups,now)
            if stale is not None:return stale
    raise SourceRejected("mirror_source_conflict" if quality["quarantined"] else "no_usable_mirror")
