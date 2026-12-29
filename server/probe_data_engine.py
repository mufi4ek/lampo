"""Read-only network probe; shows metadata, never writes cache."""
import asyncio
import aiohttp
from datetime import datetime
from data_engine import sources,fetch,coverage,SourceRejected
from normalize import KYIV
GROUPS={"kyiv":tuple(f"{i}.1" for i in range(1,61)),"dnipro":tuple(f"{i}.1" for i in range(1,19))}
DEFAULT=tuple(f"{i}.{j}" for i in range(1,7) for j in (1,2))
async def main():
    now=datetime.now(KYIV)
    async with aiohttp.ClientSession(timeout=aiohttp.ClientTimeout(total=25)) as session:
        for region in ("kyiv","kyiv-region","odesa","dnipro","cek"):
            groups=GROUPS.get(region,DEFAULT)
            for key,name,url in sources(region):
                try:
                    result=await asyncio.wait_for(fetch(session,region,key,url,groups,now),45)
                    print(region,key,"OK",result["fact"]["update"],coverage(result,groups,now),"/",24*len(groups))
                except SourceRejected as e:print(region,key,"UNAVAILABLE",e.code)
                except Exception as e:print(region,key,"UNAVAILABLE",type(e).__name__)
if __name__=="__main__":asyncio.run(main())
