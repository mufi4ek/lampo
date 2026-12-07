"""Lampa API: one bounded collector, static regional cache and open address directories."""
import asyncio
import hashlib
import json
import logging
import os
import re
import tempfile
from pathlib import Path

from aiohttp import web
from ua_outages import OPERATORS, AddressSource, Fetcher, now_kyiv
from ua_outages.http import new_session, CachingFetcher, ResponseCache, Throttle
from normalize import normalize, has_today, should_replace

ALIASES = {"dtek-krem":"kyiv-region", "dtek-kem":"kyiv", "dtek-oem":"odesa", "dtek-dnem":"dnipro"}
OPS = {ALIASES.get(op.id,op.id):op for op in OPERATORS}
CACHE = Path(os.environ.get("LAMPA_CACHE","/var/lib/lampa"))
CACHE.mkdir(parents=True,exist_ok=True)
LOG = logging.getLogger("lampa")
POLL = 300

def path_for(region):
    return CACHE / (region+".json")

def read(region):
    try:
        return json.loads(path_for(region).read_text(encoding="utf-8"))
    except (OSError,ValueError):
        return None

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
    finally:
        if os.path.exists(name):
            os.unlink(name)

async def refresh(session,region,op):
    now=now_kyiv()
    previous=read(region)
    for src in op.sources:
        if isinstance(src,AddressSource):
            continue  # Per-address sources are not a universal region schedule.
        try:
            result=await asyncio.wait_for(src.fetch(Fetcher(session,src.hosts),now),90)
            data=normalize(region,result,op.name+" · "+src.name,now)
            if not has_today(data,now) or not should_replace(previous,data,now):
                continue
            store(region,data)
            return True
        except Exception as exc:
            LOG.info("%s: %s unavailable (%s)",region,src.name,type(exc).__name__)
    if previous and previous.get("lastUpdateStatus",{}).get("ok",True):
        previous["lastUpdateStatus"]={"ok":False,"status":"error"}
        store(region,previous)
    return False

async def collector(app):
    # At most two operators simultaneously; each operator respects its polling interval.
    due={}
    gate=asyncio.Semaphore(2)
    async def one(region,op):
        async with gate:
            try:
                await refresh(app["session"],region,op)
            finally:
                due[region]=asyncio.get_running_loop().time()+max(POLL,op.poll_interval)
    while True:
        clock=asyncio.get_running_loop().time()
        pending=[one(r,o) for r,o in OPS.items() if o.available and clock>=due.get(r,0)]
        if pending:
            await asyncio.gather(*pending,return_exceptions=True)
        await asyncio.sleep(15)

def reply(data,status=200,headers=None):
    response=web.json_response(data,status=status,headers=headers,dumps=lambda x:json.dumps(x,ensure_ascii=False,separators=(",",":")))
    response.enable_compression()
    return response

async def catalog(request):
    return reply({"regions":[{"id":r,"name":op.name,"site":op.site,"groups":list(op.groups),
                  "available":op.available and not op.by_address,"address":op.lookup is not None,
                  "note":op.note,"cached":read(r) is not None} for r,op in OPS.items()]})

async def schedule(request):
    region=request.match_info["region"]
    if region not in OPS:
        return reply({"error":"Невідомий регіон"},404)
    data=read(region)
    if not data:
        return reply({"error":"Графік ще недоступний"},503)
    raw=json.dumps(data,ensure_ascii=False,separators=(",",":")).encode()
    etag='"'+hashlib.sha256(raw).hexdigest()+'"'
    headers={"ETag":etag,"Cache-Control":"public, max-age=60"}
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
        result={"prompt":step.prompt,"example":step.example,"browse":step.browse,"inLabel":step.in_label}
        if query is not None:
            if not step.browse and len(query.strip())<lookup.min_query:
                return reply({"error":f"Введи щонайменше {lookup.min_query} символи"})
            async with request.app["address_gate"]:
                choices=await asyncio.wait_for(lookup.options(http,path,query.strip()),45)
            result["options"]=[{"id":x.id,"label":x.label} for x in choices[:100]]
        return reply(result,headers={"Cache-Control":"no-store"})
    except Exception as exc:
        LOG.info("Address source %s unavailable (%s)",op.id,type(exc).__name__)
        return reply({"error":"Довідник оператора тимчасово недоступний."})

async def lifecycle(app):
    async with new_session() as session:
        app["session"]=session
        task=asyncio.create_task(collector(app))
        yield
        task.cancel()
        await asyncio.gather(task,return_exceptions=True)

def create_app():
    app=web.Application(client_max_size=8192)
    app["address_cache"]=ResponseCache(ttl=300,max_bytes=4*1024*1024,max_entries=512)
    app["throttles"]={o.id:Throttle(o.lookup.request_gap) for o in OPS.values() if o.lookup}
    app["address_gate"]=asyncio.Semaphore(2)
    app.cleanup_ctx.append(lifecycle)
    app.router.add_get("/catalog",catalog)
    app.router.add_get("/address",address)
    app.router.add_get("/{region:[a-z0-9-]+}.json",schedule)
    return app

if __name__=="__main__":
    logging.basicConfig(level=logging.INFO,format="%(asctime)s %(levelname)s %(message)s")
    web.run_app(create_app(),host="127.0.0.1",port=int(os.environ.get("LAMPA_PORT","8765")),access_log=None)
