"""Low-frequency, read-only metadata soak of the complete published fallback.
Run from server: python probe_kyiv15.py --rounds 3 --interval 30
"""
import argparse
import asyncio
import json
import aiohttp
from probe_kyiv13 import probe
from kyiv13 import REGIONS,CACHE

async def main(rounds,interval,allow_stale=False):
    async with aiohttp.ClientSession(timeout=aiohttp.ClientTimeout(total=15),trust_env=True) as session:
        for n in range(1,rounds+1):
            for task in asyncio.as_completed([probe(session,r,allow_stale=allow_stale) for r in REGIONS]):
                result=await task
                result.update(round=n,cachedGroupVersions=len(CACHE))
                print(json.dumps(result,ensure_ascii=False),flush=True)
            if n<rounds:await asyncio.sleep(interval)

if __name__=="__main__":
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument("--rounds",type=int,default=3,choices=range(1,13))
    p.add_argument("--interval",type=int,default=30)
    p.add_argument("--allow-stale",action="store_true",help="Report dated stale preview separately, never as current")
    a=p.parse_args()
    if not 30<=a.interval<=600:p.error("interval must be 30–600 seconds")
    asyncio.run(main(a.rounds,a.interval,a.allow_stale))
