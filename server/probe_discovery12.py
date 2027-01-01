"""Read-only discovery of exact public operator entrypoints, not schedule collection.
No raw responses are persisted. 'reachable' does not imply usable schedule data.
"""
import argparse
import asyncio
import json
import time
import aiohttp
from data_engine import approved_read,SourceRejected
from operator_monitor import error_code

ENDPOINTS={
    "volyn-site":("volyn-oe","https://energy.volyn.ua/spozhyvacham/perervy-u-elektropostachanni/hrafik-vidkliuchen/"),
    "volyn-frame":("volyn-oe","https://voe-poweron.inneti.net/schedule_queues"),
    "volyn-archive":("volyn-oe","https://energy.volyn.ua/spozhyvacham/perervy-u-elektropostachanni/hrafik-vidkliuchen-arc/"),
    "volyn-api":("volyn-oe","https://api-voe-poweron.inneti.net/api/options?option_key%5B%5D=pw_gpv_image_today&option_key%5B%5D=pw_gpv_image_tomorrow"),
    "zakarpattia":("zakarpattia-oe","https://zakarpat.energy/customers/break-in-electricity-supply/schedule/"),
    "vinnytsia":("vinnytsia-oe","https://disconnection.voe.com.ua/"),
    "zhytomyr":("zhytomyr-oe","https://www.ztoe.com.ua/unhooking-search.php"),
    "kirovohrad":("kirovohrad-oe","https://kiroe.com.ua/electricity-blackout"),
    "ternopil":("ternopil-oe","https://www.toe.com.ua/"),
    "chernihiv":("chernihiv-oe","https://chernihivoblenergo.com.ua/blackouts"),
    "khmelnytskyi":("khmelnytskyi-oe","https://hoe.com.ua/page/informatsija-vidkljuchennja"),
}
async def probe(session,key):
    if key not in ENDPOINTS:raise ValueError("unknown endpoint")
    region,url=ENDPOINTS[key]
    before=time.monotonic()
    result={"region":region,"endpoint":key,"scheduleVerified":False}
    try:
        await asyncio.wait_for(approved_read(session,url),25)
        result["state"]="reachable-unverified"
    except (ValueError,OSError,TimeoutError,aiohttp.ClientError) as exc:
        code=error_code(exc)
        result.update(state="policy-unavailable" if code.startswith("robots_") or code=="http_403" else "unavailable",reason=code)
    result["elapsedMs"]=round((time.monotonic()-before)*1000)
    return result

async def main(keys):
    async with aiohttp.ClientSession(timeout=aiohttp.ClientTimeout(total=15),trust_env=True) as session:
        sem=asyncio.Semaphore(3)
        async def one(key):
            async with sem:return await probe(session,key)
        for task in asyncio.as_completed([one(k) for k in keys]):
            print(json.dumps(await task,ensure_ascii=False),flush=True)

if __name__=="__main__":
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("endpoints",nargs="*",metavar="ENDPOINT",help=", ".join(ENDPOINTS))
    args=parser.parse_args()
    if any(k not in ENDPOINTS for k in args.endpoints):parser.error("unknown endpoint")
    asyncio.run(main(args.endpoints or list(ENDPOINTS)))
