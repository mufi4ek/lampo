"""City-only MET Norway proxy. Never forwards home addresses or device coordinates."""
import asyncio, math, time
from collections import OrderedDict
from settlements108 import Settlements
from datetime import datetime, timedelta, timezone
from email.utils import parsedate_to_datetime
from zoneinfo import ZoneInfo
from aiohttp import web, ClientTimeout
CITIES = {"kyiv": ("Київ",50.45,30.52),
"bila-tserkva": ("Біла Церква",49.8,30.12),
"kharkiv": ("Харків",49.99,36.23),
"odesa": ("Одеса",46.48,30.73),
"dnipro": ("Дніпро",48.46,35.04),
"lviv": ("Львів",49.84,24.03),
"zaporizhzhia": ("Запоріжжя",47.84,35.14),
"vinnytsia": ("Вінниця",49.23,28.47),
"zhytomyr": ("Житомир",50.25,28.66),
"rivne": ("Рівне",50.62,26.25),
"lutsk": ("Луцьк",50.75,25.34),
"ternopil": ("Тернопіль",49.55,25.59),
"khmelnytskyi": ("Хмельницький",49.42,26.98),
"ivano-frankivsk": ("Івано-Франківськ",48.92,24.71),
"uzhhorod": ("Ужгород",48.62,22.3),
"chernivtsi": ("Чернівці",48.29,25.94),
"chernihiv": ("Чернігів",51.5,31.3),
"sumy": ("Суми",50.91,34.8),
"poltava": ("Полтава",49.59,34.55),
"cherkasy": ("Черкаси",49.44,32.06),
"kropyvnytskyi": ("Кропивницький",48.51,32.26),
"mykolaiv": ("Миколаїв",46.98,31.99),
"kherson": ("Херсон",46.64,32.62),
"donetsk": ("Донецьк",48.02,37.8),
"luhansk": ("Луганськ",48.57,39.31),
"simferopol": ("Сімферополь",44.95,34.1),
"sevastopol": ("Севастополь",44.62,33.52),
"kremenchuk": ("Кременчук",49.07,33.42),
"kryvyi-rih": ("Кривий Ріг",47.91,33.39),
"brovary": ("Бровари",50.51,30.79),
"boryspil": ("Бориспіль",50.35,30.95),
"irpin": ("Ірпінь",50.52,30.25),
"bucha": ("Буча",50.55,30.21)}
ZONE=ZoneInfo("Europe/Kyiv")
UA="LampoSvit/1.5 (https://lampo-svit.pp.ua; weather city cache)"
BASE="https://api.met.no/weatherapi/"
def parse_time(s):
    return datetime.fromisoformat(s.replace("Z","+00:00")).astimezone(ZONE)
def numeric(x):
    return x if isinstance(x,(int,float)) and not isinstance(x,bool) and math.isfinite(x) else None
def normalize(raw, now):
    rows=[]
    for item in raw.get("properties",{}).get("timeseries",[]):
        try:
            ts=parse_time(item["time"])
            if ts < now-timedelta(hours=1) or ts.date()>now.date()+timedelta(days=6):continue
            data=item["data"]; instant=data["instant"]["details"]; period=data.get("next_1_hours") or data.get("next_6_hours") or {}
            temp=numeric(instant.get("air_temperature"));wind=numeric(instant.get("wind_speed"));humidity=numeric(instant.get("relative_humidity"))
            if temp is None:continue
            # Approximate wind chill where the standard formula applies. Otherwise do not invent apparent temperature.
            felt=None
            if wind is not None and wind*3.6>=4.8 and temp<=10:
                v=(wind*3.6)**0.16;felt=round(13.12+0.6215*temp-11.37*v+0.3965*temp*v,1)
            rows.append(dict(time=ts.isoformat(),temp=temp,wind=wind,windDirection=numeric(instant.get("wind_from_direction")),gust=numeric(instant.get("wind_speed_of_gust")),humidity=humidity,feels=felt,symbol=period.get("summary",{}).get("symbol_code",""),precip=numeric(period.get("details",{}).get("probability_of_precipitation")),rain=numeric(period.get("details",{}).get("precipitation_amount"))))
        except (KeyError,TypeError,ValueError):continue
    rows.sort(key=lambda x:x["time"])
    if not rows:raise ValueError("missing forecast")
    daily=[]
    for offset in range(7):
        day=(now.date()+timedelta(days=offset)).isoformat();samples=[r for r in rows if r["time"][:10]==day]
        if not samples:continue
        midday=min(samples,key=lambda r:abs(parse_time(r["time"]).hour-12))
        speeds=[r["wind"] for r in samples if r["wind"] is not None and r["wind"]>=0]
        gusts=[r["gust"] for r in samples if r["gust"] is not None and r["gust"]>=0]
        directions=[math.radians(r["windDirection"]) for r in samples if r["windDirection"] is not None and 0<=r["windDirection"]<=360]
        x=sum(math.cos(v) for v in directions); y=sum(math.sin(v) for v in directions)
        direction=round(math.degrees(math.atan2(y,x))%360,1)%360 if directions and math.hypot(x,y)>0.01*len(directions) else None
        daily.append(dict(date=day,low=min(r["temp"] for r in samples),high=max(r["temp"] for r in samples),symbol=midday["symbol"],wind=round(sum(speeds)/len(speeds),1) if speeds else None,windDirection=direction,gust=max(gusts) if gusts else None))
    current=min(rows,key=lambda x:abs((parse_time(x["time"])-now).total_seconds()))
    return dict(current=current,hourly=[r for r in rows if parse_time(r["time"])>=now-timedelta(minutes=30)][:24],daily=daily)
class Weather:
    def __init__(self,catalog=None):
        self.catalog=catalog;self.cache=OrderedDict();self.locks=[asyncio.Lock() for _ in range(32)];self.gate=asyncio.Semaphore(2);self.sun_cache=OrderedDict()
    async def search(self,request):
        if self.catalog is None or not self.catalog.path.is_file():return web.json_response({"error":"Settlement catalog unavailable"},status=503)
        try:rows=await asyncio.to_thread(self.catalog.search,request.query.get("q",""))
        except Exception:return web.json_response({"error":"Settlement catalog unavailable"},status=503)
        return web.json_response({"places":rows,"source":"GeoNames · CC BY 4.0"})
    async def resolve(self,request):
        if self.catalog is None or not self.catalog.path.is_file():return web.json_response({"error":"Settlement catalog unavailable"},status=503)
        try:place=await asyncio.to_thread(self.catalog.resolve,request.query.get("q",""),request.query.get("area",""))
        except Exception:return web.json_response({"error":"Settlement catalog unavailable"},status=503)
        return web.json_response({"place":place})
    async def get_json(self,session,path,params,old=None):
        headers={"User-Agent":UA,"Accept":"application/json"}
        if old and old.get("modified"):headers["If-Modified-Since"]=old["modified"]
        async with self.gate:
            async with session.get(BASE+path,params=params,headers=headers,allow_redirects=False,timeout=ClientTimeout(total=12)) as response:
                expiry=time.time()+900
                try:expiry=max(expiry,parsedate_to_datetime(response.headers["Expires"]).timestamp())
                except (KeyError,ValueError,TypeError):pass
                if response.status==304 and old:return dict(old,expiry=expiry)
                response.raise_for_status()
                raw=bytearray()
                async for chunk in response.content.iter_chunked(16384):
                    raw.extend(chunk)
                    if len(raw)>2*1024*1024:raise ValueError("large forecast")
                import json
                return dict(raw=json.loads(raw),expiry=expiry,modified=response.headers.get("Last-Modified"),checked=int(time.time()))
    async def sun(self,session,city,date,lat,lon):
        key=(city,date.isoformat());old=self.sun_cache.get(key)
        if old and old["expiry"]>time.time():return old["events"]
        offset=datetime.combine(date,datetime.min.time(),ZONE).strftime("%z")
        result=await self.get_json(session,"sunrise/3.0/sun",dict(lat=lat,lon=lon,date=date.isoformat(),offset=offset[:3]+":"+offset[3:]))
        props=result["raw"].get("properties",{});events={}
        for name in ("sunrise","sunset"):
            value=(props.get(name) or {}).get("time")
            if value:events[name]=parse_time(value).isoformat()
        self.sun_cache[key]=dict(events=events,expiry=time.time()+86400)
        self.sun_cache.move_to_end(key)
        while len(self.sun_cache)>256:self.sun_cache.popitem(last=False)
        return events
    async def sun_days(self,session,city,now,lat,lon,timeout=4):
        tasks=[asyncio.create_task(self.sun(session,city,day,lat,lon)) for day in (now.date(),now.date()+timedelta(days=1))]
        try:
            done,pending=await asyncio.wait(tasks,timeout=timeout)
            return [task.result() for task in tasks if task in done and not task.cancelled() and task.exception() is None]
        finally:
            for task in tasks:
                if not task.done():task.cancel()
            await asyncio.gather(*tasks,return_exceptions=True)
    async def get(self,request):
        city=request.match_info["city"]
        place=CITIES.get(city)
        if place is None and self.catalog is not None and self.catalog.path.is_file():
            try:place=await asyncio.to_thread(self.catalog.get,city)
            except Exception:pass
        if place is None:return web.json_response({"error":"Unknown city"},status=404)
        name,lat,lon=place;now=datetime.now(ZONE)
        async with self.locks[hash(city)%len(self.locks)]:
            old=self.cache.get(city)
            if not old or old["expiry"]<=time.time():
                try:self.cache[city]=await self.get_json(request.app["session"],"locationforecast/2.0/complete",dict(lat=lat,lon=lon),old)
                except Exception:
                    if not old or time.time()-old["checked"]>86400:return web.json_response({"error":"Weather unavailable"},status=503)
            record=self.cache.get(city) or old
            if record is None:return web.json_response({"error":"Weather unavailable"},status=503)
            self.cache[city]=record;self.cache.move_to_end(city)
            while len(self.cache)>64:self.cache.popitem(last=False)
            try:data=normalize(record["raw"],now)
            except ValueError:return web.json_response({"error":"Weather unavailable"},status=503)
            sun=await self.sun_days(request.app["session"],city,now,lat,lon)
            return web.json_response(dict(data,city=city,name=name,checked=record["checked"],stale=time.time()>record["expiry"],sun=sun,source="MET Norway",license="CC BY 4.0"))
