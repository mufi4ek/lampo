"""One-shot read-only integration probe. No database writes or app credentials."""
import argparse
import asyncio
import json
import time
from datetime import datetime
import aiohttp
import data_engine
from adaptive_core import validate
from normalize import KYIV
from reliability import status_summary
from regional_adapters import SOURCES
from regional09 import SOURCES as EXTRA
from normalize import observation_stamp

def groups_for(region):
    if region=="kyiv":return [f"{n}.1" for n in range(1,61)]
    if region=="chernivtsi-oe":return [str(n) for n in range(1,13)]
    if region=="dnipro":return [f"{n}.1" for n in range(1,19)]
    return [f"{n}.{sub}" for n in range(1,7) for sub in (1,2)]

async def probe(region,session):
    started=time.monotonic()
    groups=groups_for(region)
    out={"region":region}
    try:
        key,name,url=data_engine.sources(region)[0]
        out["sourceId"]=key
        data=await asyncio.wait_for(data_engine.fetch(session,region,key,url,groups,datetime.now(KYIV)),45)
        now=datetime.now(KYIV)
        data=observation_stamp(data,None,now)
        data["checkedAt"]=int(now.timestamp())
        reason=validate(data,region,groups,now) or data_engine.candidate_error(data,None,now)
        if reason:raise data_engine.SourceRejected(reason)
        out.update(result="usable",publication=data["fact"]["update"],dataStatus=status_summary(data,groups,now))
    except data_engine.SourceRejected as exc:
        out.update(result="unavailable",reason=exc.code)
    except (asyncio.TimeoutError,aiohttp.ClientError,OSError) as exc:
        out.update(result="unavailable",reason=type(exc).__name__)
    except Exception as exc:
        out.update(result="error",reason=type(exc).__name__)
    out["elapsedMs"]=round((time.monotonic()-started)*1000)
    return out

async def main(regions):
    timeout=aiohttp.ClientTimeout(total=20,connect=8,sock_read=12)
    async with aiohttp.ClientSession(timeout=timeout,trust_env=True) as session:
        gate=asyncio.Semaphore(3)
        async def bounded(region):
            async with gate:return await probe(region,session)
        for task in asyncio.as_completed([bounded(region) for region in regions]):
            print(json.dumps(await task,ensure_ascii=False),flush=True)

if __name__=="__main__":
    from source_registry import REGISTRY
    choices=sorted(REGISTRY)
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("regions",nargs="*",metavar="REGION",help="available: "+", ".join(choices))
    args=parser.parse_args()
    if any(r not in choices for r in args.regions):parser.error("unknown region")
    asyncio.run(main(args.regions or choices))
