"""Read-only probe of the public operational source. No text, cookies or private data."""
import asyncio
import json
from datetime import datetime
import aiohttp
from normalize import KYIV
from operational_events import fetch,SUPPORTED

async def main():
    async with aiohttp.ClientSession(timeout=aiohttp.ClientTimeout(total=15),trust_env=True) as session:
        for region in sorted(SUPPORTED):
            try:
                event=await fetch(session,region,datetime.now(KYIV))
                result={"region":region,"result":"event" if event else "no_recent_recognized_event","event":event}
            except Exception as exc:
                result={"region":region,"result":"unavailable","reason":getattr(exc,"code",type(exc).__name__)}
            print(json.dumps(result,ensure_ascii=False),flush=True)

if __name__=="__main__":asyncio.run(main())
