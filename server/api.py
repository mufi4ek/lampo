"""Lampa API: one bounded collector, static regional cache and open address directories."""
import asyncio
import hashlib
import hmac
import json
import logging
import os
import re
import random
import tempfile
from pathlib import Path

from aiohttp import web
from ua_outages import OPERATORS, AddressSource, Fetcher, now_kyiv
from ua_outages.http import new_session, CachingFetcher, ResponseCache, Throttle
from normalize import normalize, has_today, should_replace, timestamp, observation_stamp
from feeds import FEEDS, DTEK, fetch_mirror, constrain_groups
from push import Push
from access import Devices, Limits, AppCheck
from reports import Reports, TOKEN, GROUP
from usage import Usage
from shares import Shares
from weather150 import Weather
from settlements108 import Settlements
from address115 import resolve_exact
from address_votes import AddressVotes
from reliability import confirmed_suspension, revision, checked_at, source_matrix, status_summary
from regional_cache import RegionalCache
from operator_alerts import OperatorAlerts
from source_breaker import SourceBreaker
from operator_monitor import Monitor, REGION, configuration, dashboard, error_code
from source_policy200 import complete_operator_day
import data_engine
import adaptive_core
import adaptive_history
import coverage09
import time

ALIASES = {"dtek-krem":"kyiv-region", "dtek-kem":"kyiv", "dtek-oem":"odesa", "dtek-dnem":"dnipro"}
OPS = {ALIASES.get(op.id,op.id):op for op in OPERATORS}
CACHE = Path(os.environ.get("LAMPA_CACHE","/var/lib/lampa"))
CACHE.mkdir(parents=True,exist_ok=True)
REGIONAL_CACHE = RegionalCache(CACHE)
LOG = logging.getLogger("lampa")
POLL = 300
SOURCE_BREAKER = SourceBreaker()
QUALITY_SAMPLE = {}
QUALITY_INTERVAL = 1800

def path_for(region):
    return CACHE / (region+".json")

def read(region):
    return REGIONAL_CACHE.read(region)

def store(region,data):
    raw=json.dumps(data,ensure_ascii=False,separators=(",",":"))
    path=path_for(region)
    if path.exists() and path.read_text(encoding="utf-8")==raw:
        return
    with tempfile.NamedTemporaryFile("w",dir=CACHE,encoding="utf-8",delete=False) as f:
        f.write(raw)
        name=f.name
    try:
        os.replace(name,path)
        REGIONAL_CACHE.invalidate(region)
    finally:
        if os.path.exists(name):
            os.unlink(name)

candidate_error = data_engine.candidate_error

async def refresh(session,region,op,monitor=None):
    started=time.monotonic()
    now=now_kyiv()
    started_day=now
    def remaining():return max(0,105-(time.monotonic()-started))
    from collector_policy14 import official_budget
    previous=read(region)
    candidates=[]
    stale_backup=None
    from stale17 import can_bootstrap,preview
    import operational_events as events
    event=None
    def start(key):
        if monitor:monitor.start(region,key)
    def finish(key,ok,code="",publication=0):
        if monitor:monitor.finish(region,key,ok,code,publication)
    def source_result(key,reason,publication):
        # Empty/partial/stale publications are not transport outages. Keep
        # polling the operator at its normal interval, without opening the breaker.
        SOURCE_BREAKER.record_result(region,key,reason)
        finish(key,not reason,reason,publication)
    def source_exception(key,exc):
        code=error_code(exc)
        source_result(key,code,0)
        return code
    async def publish(data,quality):
        data["quality"]=quality
        data["checkedAt"]=int(now_kyiv().timestamp())
        data["scheduleSuspended"]=confirmed_suspension(data,now)
        data["revision"]=revision(data)
        store(region,data)
        try:
            await asyncio.to_thread(adaptive_history.record,CACHE/"schedule-history.sqlite3",region,data)
        except Exception as exc:
            LOG.warning("%s: revision journal unavailable (%s)",region,type(exc).__name__)
        finish(REGION,True,publication=timestamp(data))
        return True
    if region in events.SUPPORTED:
        key=events.KEY
        # Read a shared, bounded official channel preview independently of schedule access.
        if SOURCE_BREAKER.allowed(region,key):
            start(key)
            try:
                incoming=await events.fetch(session,region,now)
                source_result(key,"",incoming["publishedAt"] if incoming else 0)
                if events.newer(incoming,previous):event=incoming
            except Exception as exc:
                source_exception(key,exc)
        import koda16
        if koda16.enabled(region) and SOURCE_BREAKER.allowed(region,koda16.KEY):
            key=koda16.KEY
            start(key)
            try:
                incoming=await koda16.fetch(session,now)
                source_result(key,"",incoming["publishedAt"] if incoming else 0)
                if events.newer(incoming,previous) and events.newer(incoming,{"operationalEvent":event}):
                    event=incoming
            except Exception as exc:
                source_exception(key,exc)
        if event and event["kind"]=="emergency":
            key=event["sourceId"]
            data=events.emergency_data(region,event,now)
            return await publish(data,{"state":"official-notice","selectedSource":key,
                                      "candidates":1,"valid":1,"quarantined":0})
        # Persisted restoration/uncertainty is a watermark even after a failed poll.
        old_event=(previous or {}).get("operationalEvent")
        if not event and old_event and old_event.get("kind") in ("emergency","restored","uncertain"):
            event=old_event
        if event and event.get("kind") in ("restored","uncertain") and previous:
            previous["operationalEvent"]=event
            old_notice=previous.get("operationalNotice") or {}
            if old_notice.get("publishedAt",0)<=event["publishedAt"]:
                previous["operationalNotice"]=None
                previous["attention"]=None
                previous["scheduleSuspended"]=False
                previous["lastUpdateStatus"]={"ok":False,"status":"operational_transition"}
                if not previous.get("fact",{}).get("data"):
                    from normalize import KYIV, STAMP
                    from datetime import datetime
                    previous["fact"]["update"]=datetime.fromtimestamp(event["publishedAt"],KYIV).strftime(STAMP)
                    previous["publicationKind"]="notice"
    def reject(data):
        return adaptive_core.validate(data,region,op.groups,now) or events.barrier(event,data) or candidate_error(data,previous,now)
    async def mirror():
        nonlocal stale_backup
        if remaining()<3 or region not in FEEDS or not SOURCE_BREAKER.allowed(region,"mirror"):return
        QUALITY_SAMPLE[region]=time.monotonic()
        start("mirror")
        try:
            data=await asyncio.wait_for(fetch_mirror(session,region,now,previous,allow_stale=can_bootstrap(region,previous,now,event)),min(45 if region in ("kyiv","kyiv-region") else 25,remaining()))
            data=constrain_groups(data,region,op.groups)
            if data.get("stalePreview"):
                stale_backup=preview(data,region,op.groups,now)
                source_result("mirror","stale_svitlobot_publication",timestamp(data))
                return
            if data.get("sourceId")!="mirror:svitlobot":data["sourceId"]="mirror"
            data["sourceOrigin"]="third-party-mirror"
            data["attention"]=None
            reason=reject(data)
            source_result("mirror",reason,timestamp(data))
            if not reason:candidates.append(data)
        except Exception as exc:
            source_exception("mirror",exc)
            LOG.info("%s: mirror unavailable (%s)",region,type(exc).__name__)
    # Lampo-owned official adapters first, then existing official operator adapters.
    # Mirrors provide fallback coverage, with a low-frequency cross-check when official data is complete.
    def complete(data):
        return confirmed_suspension(data,now) or complete_operator_day(data,op.groups,now,previous)
    # Explicit operator-approved data exchange, when configured, precedes
    # public website parsing; no probing or access attempts when disabled.
    import partner16
    if partner16.config(region) and SOURCE_BREAKER.allowed(region,partner16.KEY):
        budget=official_budget(region,remaining(),20)
        if budget>=3:
            start(partner16.KEY)
            try:
                data=await asyncio.wait_for(partner16.fetch(session,region,op.groups,now),budget)
                reason=reject(data)
                source_result(partner16.KEY,reason,timestamp(data))
                if not reason:candidates.append(data)
            except Exception as exc:
                source_exception(partner16.KEY,exc)
    for key,name,url in data_engine.sources(region):
        if any(complete(d) for d in candidates):break
        budget=official_budget(region,remaining(),25)
        if budget<3:break
        if not SOURCE_BREAKER.allowed(region,key):continue
        start(key)
        try:
            data=await asyncio.wait_for(data_engine.fetch(session,region,key,url,op.groups,now),budget)
            data=observation_stamp(data,previous,now)
            reason=reject(data)
            if not reason and not complete(data):reason="incomplete_coverage"
            source_result(key,reason,timestamp(data))
            if reason in ("","incomplete_coverage"):
                candidates.append(data)
                if complete(data):break
        except Exception as exc:
            source_exception(key,exc)
            LOG.info("%s: %s unavailable (%s)",region,name,error_code(exc))
    if region not in ("crimea","sevastopol") and not any(complete(d) for d in candidates):
        for i,src in enumerate(op.sources):
            budget=official_budget(region,remaining(),20)
            if budget<3:break
            if isinstance(src,AddressSource) or not data_engine.regional_provider(src,region):continue
            key="operator:"+str(i)
            if data_engine.policy_blocked_hosts(src):
                start(key);finish(key,False,"robots_policy");continue
            if not SOURCE_BREAKER.allowed(region,key):continue
            start(key)
            try:
                result=await asyncio.wait_for(src.fetch(Fetcher(session,src.hosts),now),budget)
                data=normalize(region,result,op.name+" · "+src.name,now)
                data=constrain_groups(data,region,op.groups)
                data=observation_stamp(data,previous,now)
                data["sourceId"]=key
                data["sourceKind"]="operator"
                data["sourceOrigin"]="official" if getattr(src,"official",False) else "operator-feed"
                reason=reject(data)
                if not reason and not complete(data):reason="incomplete_coverage"
                source_result(key,reason,timestamp(data))
                if reason in ("","incomplete_coverage"):
                    candidates.append(data)
                    if complete(data):break
            except Exception as exc:
                source_exception(key,exc)
                LOG.info("%s: %s unavailable (%s)",region,src.name,error_code(exc))
    if not any(complete(d) for d in candidates):
        await mirror()
    elif (not any(confirmed_suspension(d,now) for d in candidates)
          and time.monotonic()-started<85
          and time.monotonic()-QUALITY_SAMPLE.get(region,float("-inf"))>=QUALITY_INTERVAL):
        # Optional bounded audit; do not require an external mirror for success.
        await mirror()
    # Prefer complete official results; otherwise pick the best coverage without
    # replacing known current slots or tomorrow with missing/unknown values.
    now=now_kyiv()
    from rollover15 import reconcile
    candidates=[rolled for data in candidates if (rolled:=reconcile(data,started_day,now)) is not None]
    # The post-midnight publication timestamp may differ; reapply the notice watermark.
    candidates=[data for data in candidates if not events.barrier(event,data)]
    candidates,quality=adaptive_core.select(region,candidates,op.groups,now,previous)
    for data in candidates:
        if not candidate_error(data,previous,now):
            if not event and ((previous or {}).get("operationalEvent") or {}).get("kind")=="superseded":
                data["operationalEvent"]=previous["operationalEvent"]
            if event:
                data["operationalEvent"]=event if event["kind"]!="emergency" else {**event,"kind":"superseded","supersededAt":int(timestamp(data))}
            return await publish(data,quality)
    if stale_backup is not None and can_bootstrap(region,previous,now,event):
        stale=preview(stale_backup,region,op.groups,now)
        if stale is not None:
            stale["quality"]={**quality,"state":"stale-preview","selectedSource":stale["sourceId"]}
            stale["revision"]=revision(stale)
            store(region,stale)
            finish(REGION,False,"stale_svitlobot_publication",timestamp(stale))
            return False
    if event and event.get("kind") in ("restored","uncertain") and previous is None:
        from normalize import KYIV, STAMP
        from datetime import datetime
        previous={"regionId":region,"source":events.event_name(event),"sourceKind":"operator","sourceOrigin":"official",
                  "sourceId":event["sourceId"],"publicationKind":"notice","fact":{"update":datetime.fromtimestamp(event["publishedAt"],KYIV).strftime(STAMP),"data":{}},
                  "operationalEvent":event,"attention":None,"operationalNotice":None,"scheduleSuspended":False}
    if previous and (event or previous.get("lastUpdateStatus",{}).get("ok",True) or previous.get("quality")!=quality):
        previous["quality"]=quality
        previous["lastUpdateStatus"]={"ok":False,"status":"error"}
        previous["revision"]=revision(previous)
        store(region,previous)
    finish(REGION,False,"source_conflict" if quality["quarantined"] else "no_usable_source")
    return False

async def collector(app):
    # Three regional refreshes at once; Kyiv has an independent reserved lane.
    from collector_policy14 import CollectorLanes
    from rollover15 import poll_delay
    from recovery17 import next_poll,failed_snapshot
    lanes=CollectorLanes()
    async def one(region,op):
        # Distribute the initial burst and prevent identical poll phases.
        await asyncio.sleep(random.uniform(0,12))
        failures=0
        while True:
            before=None
            try:
                async with lanes.gate_for(region):
                    if region in ("kyiv","kyiv-region"):before=read(region)
                    app["monitor"].start(region,REGION)
                    ok=await asyncio.wait_for(refresh(app["session"],region,op,app["monitor"]),120)
                failures=0 if ok else min(failures+1,10)
            except Exception as exc:
                failures=min(failures+1,10)
                app["monitor"].finish(region,REGION,False,error_code(exc))
                LOG.error("Collector failure: %s (%s)",region,type(exc).__name__)
                if before:
                    try:
                        interrupted=failed_snapshot(region,before,read(region))
                        if interrupted is not None:store(region,interrupted)
                    except Exception as cache_exc:
                        LOG.warning("%s: failed to mark interrupted refresh (%s)",region,type(cache_exc).__name__)
            jitter=random.uniform(0,15)
            delay=next_poll(region,max(POLL,op.poll_interval)+jitter,failures,jitter)
            await asyncio.sleep(poll_delay(region,now_kyiv(),delay))
    tasks=[asyncio.create_task(one(r,o)) for r,o in OPS.items()
           if data_engine.sources(r) or r in FEEDS or (o.available and not o.by_address)]
    try:
        await asyncio.gather(*tasks)
    finally:
        for task in tasks: task.cancel()
        await asyncio.gather(*tasks,return_exceptions=True)

def reply(data,status=200,headers=None):
    response=web.json_response(data,status=status,headers=headers,dumps=lambda x:json.dumps(x,ensure_ascii=False,separators=(",",":")))
    response.enable_compression()
    return response

async def catalog(request):
    now=now_kyiv()
    rows=[]
    for r,op in OPS.items():
        d=read(r)
        current=bool(d and has_today(d,now) and d.get("lastUpdateStatus",{}).get("ok",False) and status_summary(d,op.groups,now)["mode"]=="scheduled")
        groups={"GPV"+g for g in op.groups}
        if d:
            for day in d["fact"]["data"].values(): groups.update(day.keys())
        configured=bool(data_engine.sources(r)) or r in FEEDS or (op.available and not op.by_address)
        if r in ("crimea","sevastopol"):configured=False
        rows.append({"id":r,"name":op.name,"site":op.site,
                     "coverage":coverage09.coverage(r,op.groups,d,now,configured,bool(data_engine.sources(r))),
                     "groups":sorted(groups,key=lambda g:tuple(int(x) for x in g[3:].split(".")) if re.fullmatch(r"GPV[0-9]+(?:\.[0-9]+)?",g) else (99999,)),
                     "zoneKeys":{g:r+":"+g for g in sorted(groups) if re.fullmatch(r"GPV[0-9]+(?:\.[0-9]+)?",g)},
                     "available":configured,
                     "address":op.lookup is not None,"note":op.note,"cached":d is not None,
                     "current":current,"source":d.get("source") if d else None,"sources":source_matrix(r,op,FEEDS,DTEK),"checkedAt":checked_at(d),"suspended":confirmed_suspension(d,now),"dataStatus":status_summary(d,op.groups,now)})
    return reply({"regions":rows,"areaIndex":coverage09.area_index(OPS),"coverageScope":"operator-not-geographic-coverage"})

async def health(request):
    try:coverage=await asyncio.to_thread(Settlements(CACHE/"settlements.sqlite3").coverage)
    except Exception:coverage=None
    return reply({"ok":True,"service":"Lampo","apiVersion":"1.6.4","dataEngineVersion":data_engine.VERSION,"settlements":coverage,"cached":sum(read(r) is not None for r in OPS),
                  "regions":len(OPS),"operatorHealth":request.app["monitor"].snapshot(request.app["monitor_config"])["summary"],"pushConfigured":bool(request.app["push"].credentials)})

async def schedule(request):
    region=request.match_info["region"]
    if region not in OPS:
        return reply({"error":"Невідомий регіон"},404)
    wire=REGIONAL_CACHE.wire(region,OPS[region].groups,now_kyiv())
    if wire is None:
        return reply({"error":"Графік ще недоступний","dataStatus":status_summary(None,OPS[region].groups,now_kyiv())},503)
    raw,etag,checked=wire
    headers={"ETag":etag,"Cache-Control":"private, no-store","X-Lampo-Checked-At":str(checked)}
    if request.headers.get("If-None-Match")==etag:
        return web.Response(status=304,headers=headers)
    res=web.Response(body=raw,content_type="application/json",headers=headers)
    res.enable_compression()
    return res

async def address(request):
    op=OPS.get(request.query.get("region",""))
    lookup=op.lookup if op else None
    if not lookup:
        return reply({"error":"Автоматичний пошук цього оператора недоступний. Перевір адресу на сайті оператора."})
    try:
        raw=request.query.get("path","[]")
        query=request.query.get("q")
        if len(raw)>2000 or (query is not None and len(query)>100):
            raise ValueError()
        path=json.loads(raw)
        if not isinstance(path,list) or len(path)>len(lookup.steps) or any(not isinstance(x,str) or len(x)>200 for x in path):
            raise ValueError()
    except (ValueError,TypeError):
        return reply({"error":"Некоректний пошук"},400)
    http=CachingFetcher(request.app["session"],lookup.hosts,cache=request.app["address_cache"],
                        throttle=request.app["throttles"][op.id],max_bytes=lookup.max_bytes)
    try:
        if len(path)==len(lookup.steps):
            async with request.app["address_gate"]:
                resolved=await asyncio.wait_for(lookup.resolve(http,path),45)
            return reply({"groups":list(resolved.groups),"reason":resolved.reason})
        step=lookup.steps[len(path)]
        result={"prompt":step.prompt,"example":step.example,"browse":step.browse,"inLabel":step.in_label,"house":getattr(step,"house",False)}
        if query is not None:
            if not step.browse and len(query.strip())<lookup.min_query:
                return reply({"error":f"Введи щонайменше {lookup.min_query} символи"})
            async with request.app["address_gate"]:
                choices=await asyncio.wait_for(lookup.options(http,path,query.strip()),45)
                if not choices:
                    alt=re.sub(r"[’ʼ‘]", "\'", query.strip())
                    alt=re.sub(r"(?iu)^(вулиця|вул\\.?|проспект|просп\\.?|провулок|пров\\.?)\\s+", "", alt)
                    if alt!=query.strip() and len(alt)>=lookup.min_query:
                        choices=await asyncio.wait_for(lookup.options(http,path,alt),20)
            result["options"]=[{"id":x.id,"label":x.label} for x in choices[:100]]
        return reply(result,headers={"Cache-Control":"no-store"})
    except Exception as exc:
        LOG.info("Address source %s unavailable (%s)",op.id,type(exc).__name__)
        return reply({"error":"Довідник оператора тимчасово недоступний."})

async def address_vote(request):
    try:
        body=await request.json()
        if not isinstance(body,dict):raise ValueError()
        region=body.get("region")
        if not isinstance(region,str) or region not in OPS or region in ("crimea","sevastopol"):raise ValueError()
        votes=request.app["address_votes"]
        try:
            key=await asyncio.to_thread(votes.verified_key,Settlements(CACHE/"settlements.sqlite3"),region,*[body.get(k,"") for k in ("city","street","house")])
        except (ValueError,OSError) as exc:
            return reply({"error":"Населений пункт не підтверджено однозначно"},400)
        except Exception:
            return reply({"error":"Довідник населених пунктів недоступний"},503)
        action=body.get("action","read");group=body.get("group","")
        if not isinstance(action,str) or not isinstance(group,str):raise ValueError()
        identity=request.get("device_identity")
        limits=request.app["limits"]
        if not limits.allow(("address-vote-read",request.get("client_ip","unknown")),30,300):return reply({"error":"Too many requests"},429)
        if action!="read":
            if not identity:return reply({"error":"Для голосування потрібен індивідуальний токен пристрою"},403)
            if not limits.allow(("address-vote-write",identity),10,3600) or not limits.allow(("address-vote-ip",request.get("client_ip","unknown")),30,3600):return reply({"error":"Too many votes"},429)
            if action=="vote" and not valid_group(region,group):raise ValueError()
        return reply(await asyncio.to_thread(votes.query,key,identity,action,group))
    except (ValueError,TypeError):return reply({"error":"Некоректна адреса або підчерга"},400)

async def address_resolve(request):
    try:
        body=await request.json()
        if not isinstance(body,dict):raise ValueError()
        region=body.get("region","");op=OPS.get(region)
        values=[body.get(k,"") for k in ("city","street","house","district")]
        if any(not isinstance(v,str) or len(v)>200 for v in values) or any(not v.strip() for v in values[:3]):raise ValueError()
    except (ValueError,TypeError):return reply({"error":"Некоректна адреса"},400)
    if not op or not op.lookup:return reply({"error":"Довідник оператора недоступний"})
    lookup=op.lookup
    http=CachingFetcher(request.app["session"],lookup.hosts,cache=request.app["address_cache"],throttle=request.app["throttles"][op.id],max_bytes=lookup.max_bytes)
    try:
        async with request.app["address_gate"]:
            result=await asyncio.wait_for(resolve_exact(lookup,http,*[v.strip() for v in values]),25)
        return reply(result)
    except Exception as exc:
        LOG.info("Address resolve %s unavailable (%s)",op.id,type(exc).__name__)
        return reply({"error":"Довідник оператора тимчасово недоступний"})

def valid_group(region,group):
    if region not in OPS:return False
    groups={"GPV"+g for g in OPS[region].groups}
    data=read(region)
    if data:
        for day in data.get("fact",{}).get("data",{}).values():groups.update(day)
    return group in groups

async def share_create(request):
    if not request.app["limits"].allow(("share-create",request.get("client_ip","unknown")),30,3600):
        return reply({"error":"Too many requests"},429)
    try:
        obj=await request.json()
        return reply(request.app["shares"].create(obj.get("entries"),valid_group,ttl_days=obj.get("ttlDays",7)))
    except (ValueError,TypeError,AttributeError):
        return reply({"error":"Invalid share"},400)

async def share_get(request):
    result=request.app["shares"].get(request.match_info["token"])
    return reply(result if result else {"error":"Link expired or revoked"},200 if result else 404,{"Cache-Control":"no-store"})

async def share_revoke(request):
    try:
        obj=await request.json()
        ok=request.app["shares"].revoke(obj.get("token"),obj.get("revoke"))
        return reply({"ok":ok},200 if ok else 404)
    except (ValueError,TypeError,AttributeError):
        return reply({"error":"Invalid request"},400)

# LAMPO_INTERVAL_VOTES_V8
from datetime import timedelta

def report_period(data,group,now=None):
    now=now or now_kyiv()
    midnight=now.replace(hour=0,minute=0,second=0,microsecond=0)
    stamp=now.timestamp()
    mapping={"yes":"11","no":"22","maybe":"33","first":"21","second":"12","mfirst":"31","msecond":"13","unknown":"00"}
    def day(offset):
        key=str(int((midnight+timedelta(days=offset)).timestamp()))
        hours=(data or {}).get("fact",{}).get("data",{}).get(key,{}).get(group,{})
        return "".join(v[1:] if isinstance(v,str) and re.fullmatch("s[0-3]{2}",v) else mapping.get(v,"00") for v in (hours.get(str(i),"unknown") for i in range(1,25)))
    cells=day(-1)+day(0)+day(1)
    at=48+now.hour*2+now.minute//30
    state=cells[at]
    fresh=bool(data and not confirmed_suspension(data,now) and not data.get("scheduleSuspended") and data.get("lastUpdateStatus",{}).get("ok") and timestamp(data) and -300<=stamp-timestamp(data)<86400 and -300<=stamp-checked_at(data)<1800)
    if not fresh or state not in "12":
        return "unconfirmed",0,None
    start,end=at,at+1
    while start>0 and cells[start-1]==state:start-=1
    while end<len(cells) and cells[end]==state:end+=1
    def boundary(slot):
        return int((midnight+timedelta(minutes=(slot-48)*30)).timestamp())
    expiry=boundary(end)
    if expiry<=stamp:return "unconfirmed",0,None
    return f"{expiry}:{state}",int(state),expiry

def report_interval(data,group):
    epoch,scheduled,_=report_period(data,group)
    return epoch,scheduled

async def community(request):
    try:
        obj=await request.json()
        region,group,token,state=(obj.get(k,"") for k in ("region","group","token","state"))
        if not all(isinstance(v,str) for v in (region,group,token,state)) or region not in OPS or not GROUP.fullmatch(group) or not TOKEN.fullmatch(token):
            raise ValueError()
        op=OPS[region]
        data=read(region)
        groups={"GPV"+g for g in op.groups}
        if data:
            for day in data.get("fact",{}).get("data",{}).values():
                groups.update(day)
        if group not in groups:
            raise ValueError()
        # Bind limits to verified device identity when available, not a replaceable client token.
        identity=request.get("device_identity")
        if identity:
            token=hashlib.sha256(("reports:"+str(identity)).encode()).hexdigest()[:32]
        limits=request.app["limits"]
        if not limits.allow(("report",token),12,60):
            return reply({"error":"Too many requests"},429)
        reports=request.app["reports"]
        epoch,scheduled,expires=report_period(data,group)
        if state in ("on","off","clear"):
            limits=request.app["limits"]
            if not limits.allow(("report-write",request.get("client_ip","unknown")),30,300) or not limits.allow(("report-install",token),8,300):
                return reply({"error":"Too many reports"},429)
        if state=="read": result=reports.counts(region,group,epoch=epoch,token=token,expires=expires)
        elif state=="clear": result=reports.clear(region,group,token,epoch=epoch,expires=expires)
        elif state in ("on","off"): result=reports.record(region,group,token,state,epoch=epoch,expires=expires)
        else: raise ValueError()
        result["scheduledState"]=scheduled
        on,off=result.get("on") or 0,result.get("off") or 0
        opposite=off if scheduled==1 else on if scheduled==2 else 0
        result["discrepancy"]=bool(result["trust"]=="high" and opposite>=5 and opposite/(on+off)>=0.8)
        result["epoch"]=epoch
        result["periodExpiresAt"]=expires
        return reply(result)
    except (ValueError,TypeError,AttributeError):
        return reply({"error":"Invalid report"},400)

async def house(request):
    # Capability code only; no physical address, membership list, search or public counts.
    try:
        obj=await request.json()
        code,token,state=(obj.get(k,"") for k in ("code","token","state"))
        if not all(isinstance(v,str) for v in (code,token,state)) or not re.fullmatch(r"[a-f0-9]{64}",code) or not TOKEN.fullmatch(token):
            raise ValueError()
        identity=request.get("device_identity")
        if identity:
            token=hashlib.sha256(("house:"+str(identity)).encode()).hexdigest()[:32]
        limits=request.app["limits"]
        ip=request.get("client_ip","unknown")
        if not limits.allow(("house-read",ip),60,300) or not limits.allow(("house-token",token),30,300):
            return reply({"error":"Too many requests"},429)
        if state in ("on","off","clear") and (not limits.allow(("house-write",ip),25,300) or not limits.allow(("house-install-write",token),8,300)):
            return reply({"error":"Too many reports"},429)
        room=hashlib.sha256(code.encode()).hexdigest()
        reports=request.app["houses"]
        if state=="read": result=reports.counts(room,"GPV1",token=token)
        elif state=="clear": result=reports.clear(room,"GPV1",token)
        elif state in ("on","off"): result=reports.record(room,"GPV1",token,state)
        else: raise ValueError()
        on,off=result.get("on") or 0,result.get("off") or 0
        total=on+off
        status="unknown"
        if total>=5 and max(on,off)>=5 and max(on,off)/total>=0.8 and result["trust"]=="high":
            status="on" if on>off else "off"
        return reply({"status":status,"myState":result["myState"],"myUpdated":result["myUpdated"]})
    except (ValueError,TypeError,AttributeError):
        return reply({"error":"Invalid request"},400)

async def usage(request):
    try:
        obj=await request.json()
        request.app["usage"].record(obj.get("id"),obj.get("version"))
        return reply({"ok":True})
    except (ValueError,TypeError,AttributeError):
        return reply({"error":"Invalid usage"},400)

async def usage_remove(request):
    try:
        obj=await request.json()
        request.app["usage"].remove(obj.get("id"))
        return reply({"ok":True})
    except (ValueError,TypeError,AttributeError):
        return reply({"error":"Invalid usage"},400)

async def usage_stats(request):
    # Separate read-only credential; not an app/beta token.
    secret=os.environ.get("LAMPO_USAGE_ADMIN_TOKEN","")
    provided=request.headers.get("Authorization","")
    if len(secret)<32 or not hmac.compare_digest(provided,"Bearer "+secret):
        return reply({"error":"Unauthorized"},401,{"Cache-Control":"no-store"})
    return reply(request.app["usage"].stats(),headers={"Cache-Control":"no-store"})

async def maintenance(app):
    while True:
        try:
            app["shares"].purge()
            await asyncio.to_thread(app["address_votes"].purge)
            app["usage"].stats()
            app["reports"].purge()
            app["houses"].purge()
        except Exception:
            LOG.exception("Maintenance failed")
        await asyncio.sleep(300)

async def lifecycle(app):
    async with new_session() as session:
        app["session"]=session
        task=asyncio.create_task(collector(app))
        push_task=asyncio.create_task(app["push"].loop(session))
        maintenance_task=asyncio.create_task(maintenance(app))
        alert_task=asyncio.create_task(app["operator_alerts"].loop(session,app["monitor"],app["monitor_config"]))
        try:
            yield
        finally:
            task.cancel()
            push_task.cancel()
            maintenance_task.cancel()
            alert_task.cancel()
            await asyncio.gather(task,push_task,maintenance_task,alert_task,return_exceptions=True)
            app["push"].db.close()
            app["devices"].db.close()
            app["monitor"].close()
            app["operator_alerts"].close()

@web.middleware
async def access_control(request,handler):
    if request.path in ("/health","/usage/stats"):
        return await handler(request)
    limits=request.app["limits"]
    # Only trust the reverse proxy's overwritten header on the loopback listener.
    peer=request.remote or "unknown"
    ip=request.headers.get("X-Real-IP",peer)[:64] if peer in ("127.0.0.1","::1") else peer
    request["client_ip"]=ip
    def deny(code,message):
        return reply({"error":message},code,{"Cache-Control":"no-store",**({"Retry-After":"60"} if code==429 else {})})
    if not limits.allow(("ip",ip),240,60):
        return deny(429,"Too many requests")
    if request.path in ("/admin/operators","/admin/operators.json"):
        if not limits.allow(("operator-admin",ip),30,60):return deny(429,"Too many requests")
        return await handler(request)
    # A dedicated local web credential is read-only; never sent to browsers.
    web_secret=os.environ.get("LAMPO_WEB_TOKEN","")
    web_token=request.headers.get("X-Lampo-Web-Token","")
    if len(web_secret)>=32 and peer in ("127.0.0.1","::1") and web_token and hmac.compare_digest(web_token.encode(),web_secret.encode()):
        if request.method!="GET" or not (request.path in ("/catalog","/address") or re.fullmatch(r"/weather/(?:[a-z-]+|gn-[0-9]{1,12})",request.path) or re.fullmatch(r"/[a-z0-9-]+\.json",request.path) or re.fullmatch(r"/shares/[A-Za-z0-9_-]{43}",request.path)):
            return deny(403,"Read-only web access")
        if not limits.allow(("web","read"),240,60):return deny(429,"Too many requests")
        response=await handler(request)
        response.headers["Cache-Control"]="private, no-store"
        return response
    auth=request.headers.get("Authorization","")
    token=auth[7:] if auth.startswith("Bearer ") else ""
    device=request.app["devices"].verify(token)
    secret=os.environ.get("LAMPO_API_TOKEN","")
    legacy=os.environ.get("LAMPO_ALLOW_LEGACY","1")=="1" and len(secret)>=32 and hmac.compare_digest(token.encode(),secret.encode())
    mode=os.environ.get("LAMPO_APP_CHECK_MODE","off")
    attested=False
    if mode in ("required","either"):
        attested=await request.app["app_check"].verify(request.headers.get("X-Firebase-AppCheck",""))
    if mode=="required":
        if not attested:return deny(401,"App verification required")
    elif mode=="either":
        if not (device or legacy or attested):return deny(401,"Unauthorized")
    elif not (device or legacy):
        return deny(401,"Unauthorized")
    identity=device or ("legacy:"+ip if legacy else "app:"+ip)
    request["device_identity"]=device
    if not limits.allow(("device",identity),60,60):
        return deny(429,"Too many requests")
    if request.path.startswith("/weather/") and not limits.allow(("weather",identity),12,60):
        return deny(429,"Too many weather requests")
    if request.path in ("/address","/address/resolve") and not limits.allow(("address",identity),12,60):
        return deny(429,"Too many address requests")
    if request.path=="/push/register" and not limits.allow(("push",identity),10,60):
        return deny(429,"Too many registrations")
    response=await handler(request)
    response.headers["Cache-Control"]="private, no-store"
    response.headers["Vary"]="Authorization, X-Firebase-AppCheck"
    return response

def create_app():
    app=web.Application(client_max_size=8192,middlewares=[access_control])
    app["address_cache"]=ResponseCache(ttl=300,max_bytes=4*1024*1024,max_entries=512)
    app["throttles"]={o.id:Throttle(o.lookup.request_gap) for o in OPS.values() if o.lookup}
    app["address_gate"]=asyncio.Semaphore(2)
    app["devices"]=Devices(CACHE/"access.sqlite3")
    app["limits"]=Limits()
    app["monitor"]=Monitor(CACHE/"operator-monitor.sqlite3")
    app["operator_alerts"]=OperatorAlerts(CACHE/"operator-alerts.sqlite3")
    app["monitor_config"]=configuration(OPS,FEEDS,AddressSource,POLL)
    app.router.add_get("/admin/operators",dashboard)
    app.router.add_get("/admin/operators.json",dashboard)
    app["reports"]=Reports(CACHE/"reports.sqlite3",public_counts=True)
    app["address_votes"]=AddressVotes(CACHE/"address-votes.sqlite3")
    app["houses"]=Reports(CACHE/"houses.sqlite3",threshold=5)
    app["usage"]=Usage(CACHE/"usage.sqlite3")
    app["shares"]=Shares(CACHE/"shares.sqlite3")
    app.router.add_post("/shares",share_create)
    app.router.add_post("/shares/revoke",share_revoke)
    app.router.add_get("/shares/{token:[A-Za-z0-9_-]{43}}",share_get)
    app.router.add_post("/reports",community)
    app.router.add_post("/house",house)
    app.router.add_post("/usage",usage)
    app.router.add_post("/usage/remove",usage_remove)
    app.router.add_get("/usage/stats",usage_stats)
    app["app_check"]=AppCheck()
    app["push"]=Push(CACHE/"push.sqlite3",read,OPS)
    app.router.add_post("/push/register",app["push"].register)
    app.router.add_post("/push/test",app["push"].test)
    app.cleanup_ctx.append(lifecycle)
    app.router.add_get("/health",health)
    app.router.add_get("/catalog",catalog)
    app["weather150"]=Weather(Settlements(CACHE/"settlements.sqlite3"))
    app.router.add_get("/weather/search",app["weather150"].search)
    app.router.add_get("/weather/resolve",app["weather150"].resolve)
    app.router.add_get("/weather/{city:[a-z-]+|gn-[0-9]+}",app["weather150"].get)
    app.router.add_get("/address",address)
    app.router.add_post("/address/resolve",address_resolve)
    app.router.add_post("/address/vote",address_vote)
    app.router.add_get("/{region:[a-z0-9-]+}.json",schedule)
    return app

if __name__=="__main__":
    logging.basicConfig(level=logging.INFO,format="%(asctime)s %(levelname)s %(message)s")
    web.run_app(create_app(),host="127.0.0.1",port=int(os.environ.get("LAMPA_PORT","8765")),access_log=None)

