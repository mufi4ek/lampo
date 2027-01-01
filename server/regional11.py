"""Strict Sumy image adapter. No OCR guesses or unverified layout inference."""
import asyncio
import aiohttp
import csv
from collections import OrderedDict
from copy import deepcopy
from hashlib import sha256
from threading import Lock
import io
import json
import re
import subprocess
from datetime import datetime,timedelta
from html.parser import HTMLParser
from normalize import KYIV
from regional09 import GROUPS,intervals,minute

NEWS="https://www.soe.com.ua/press-service/news"
IMAGE=re.compile(r"https://www\.soe\.com\.ua/uploads/public/news/[0-9a-f]{32}\.png")
KEY="engine:sumy"
NAME="Сумиобленерго · Lampo"
SIZES={(1324,1862):4,(1596,1862):5}
COLORS={(241,241,241),(255,249,205)}
MAX_BYTES=2*1024*1024
DECODE_CACHE=OrderedDict()
CACHE_LOCK=Lock()
CACHE_LIMIT=8

def reject(code):
    from data_engine import SourceRejected
    raise SourceRejected(code)

class Flight(HTMLParser):
    def __init__(self):
        super().__init__(convert_charrefs=False);self.active=False;self.chunks=[];self.parts=[]
    def handle_starttag(self,tag,attrs):
        if tag=="script":self.active=True;self.parts=[]
    def handle_data(self,data):
        if self.active:self.parts.append(data)
    def handle_endtag(self,tag):
        if tag=="script" and self.active:
            script="".join(self.parts);self.active=False
            prefix="self.__next_f.push("
            if script.startswith(prefix) and script.endswith(")"):
                try:row=json.loads(script[len(prefix):-1])
                except (ValueError,RecursionError):return
                if isinstance(row,list) and len(row)==2 and row[0]==1 and isinstance(row[1],str):self.chunks.append(row[1])

class Article(HTMLParser):
    def __init__(self):
        super().__init__(convert_charrefs=True);self.images=[];self.text=[];self.bad=False;self.hidden=0
    def handle_starttag(self,tag,attrs):
        if tag in ("script","style","template"):self.hidden+=1
        if self.hidden:return
        if tag=="img":
            values=[v for k,v in attrs if k=="src"]
            if len(values)!=1 or not isinstance(values[0],str) or not IMAGE.fullmatch(values[0]):self.bad=True
            else:self.images.append(values[0])
    def handle_endtag(self,tag):
        if tag in ("script","style","template"):self.hidden=max(0,self.hidden-1)
    def handle_data(self,data):
        if not self.hidden:self.text.append(data)

def publications(page,now):
    """Latest same-day GPV post by creation time; views do not refresh publication."""
    if not isinstance(page,str) or len(page)>MAX_BYTES:reject("invalid_sumy_news")
    parser=Flight();parser.feed(page);parser.close()
    flight="".join(parser.chunks)
    matches=list(re.finditer(r'"newsItems"\s*:\s*',flight))
    if len(matches)!=1:reject("invalid_sumy_news")
    try:obj,_=json.JSONDecoder().raw_decode(flight,matches[0].end());rows=obj["data"]
    except (TypeError,ValueError,KeyError,RecursionError):reject("invalid_sumy_news")
    if not isinstance(rows,list) or len(rows)>100:reject("invalid_sumy_news")
    now=now.astimezone(KYIV);selected={}
    for row in rows:
        if not isinstance(row,dict):reject("invalid_sumy_news")
        title=row.get("title","")
        if not isinstance(title,str):continue
        initial=re.fullmatch(r"Графіки погодинних відключень на (\d{2}-\d{2}-\d{4})",title)
        recognized=bool(initial or title=="Зміни в застосуванні ГПВ на Сумщині")
        categories=row.get("categories",[])
        if not isinstance(categories,list):reject("invalid_sumy_news")
        if not any(c.get("id")==1 and c.get("name")=="ГПВ" for c in categories if isinstance(c,dict)):continue
        try:
            day=datetime.strptime(row["date"],"%Y-%m-%d").date()
            if day not in (now.date(),now.date()+timedelta(days=1)):continue
            if initial and datetime.strptime(initial[1],"%d-%m-%Y").date()!=day:raise ValueError()
            stamp=datetime.fromisoformat(row["createdAt"].replace("Z","+00:00"))
            ident=row["id"]
            if stamp.tzinfo is None or type(ident) is not int or ident<=0:raise ValueError()
        except (KeyError,TypeError,ValueError,AttributeError):reject("invalid_sumy_news")
        if not -300<=(now-stamp).total_seconds()<86400:continue
        old=selected.get(day)
        if old and (stamp,ident)==(old[0],old[1]) and row!=old[2]:reject("invalid_sumy_news")
        if old is None or (stamp,ident)>(old[0],old[1]):selected[day]=(stamp,ident,row,recognized)
    out={}
    for day,(stamp,ident,row,recognized) in selected.items():
        try:
            if not recognized:raise ValueError()
            body=row["content"]["content"]
            if not isinstance(body,str):raise ValueError()
            ref=re.fullmatch(r"\$([0-9a-f]+)",body)
            if ref:
                # Next Flight text frames are length-prefixed in UTF-8 bytes.
                raw=flight.encode("utf-8")
                marker=re.compile(rb"(?:^|\n)"+ref[1].encode()+rb":T([0-9a-f]+),")
                found=list(marker.finditer(raw))
                if len(found)!=1:raise ValueError()
                length=int(found[0][1],16)
                if not 1<=length<=32768:raise ValueError()
                body=raw[found[0].end():found[0].end()+length].decode("utf-8")
            article=Article();article.feed(body);article.close()
            if article.bad or len(article.images)!=1 or day.strftime("%d-%m-%Y") not in " ".join(article.text):raise ValueError()
            out[day]=(stamp,ident,article.images[0])
        except (TypeError,ValueError,KeyError,AttributeError,UnicodeError):
            if day==now.date():reject("invalid_sumy_article")
    if now.date() not in out:reject("schedule_not_published")
    return out

def crop_text(im,rect,light=False):
    from PIL import ImageChops,ImageOps
    c=im.crop(rect)
    if light:
        r,g,b=c.point(lambda x:255 if x>210 else 0).split()
        return ImageOps.invert(ImageChops.darker(ImageChops.darker(r,g),b))
    return c.convert("L").point(lambda x:0 if x<170 else 255)

def segments(raw):
    """Exact reviewed template only; return isolated date/group/time/duration crops."""
    try:
        from PIL import Image
    except ImportError:reject("image_decoder_unavailable")
    if not isinstance(raw,bytes) or len(raw)>MAX_BYTES or not raw.startswith(b"\x89PNG\r\n\x1a\n"):reject("invalid_sumy_image")
    try:
        with Image.open(io.BytesIO(raw)) as src:
            if src.format!="PNG" or src.size not in SIZES or getattr(src,"n_frames",1)!=1:reject("image_layout_changed")
            if src.mode=="RGBA" and src.getchannel("A").getextrema()!=(255,255):reject("image_layout_changed")
            im=src.convert("RGB")
    except (OSError,ValueError,Image.DecompressionBombError) as exc:
        from data_engine import SourceRejected
        if isinstance(exc,SourceRejected):raise
        reject("invalid_sumy_image")
    crops=[("date",crop_text(im,(345,55,625,126),True))]
    for row in range(12):
        y=round(236+row*130.28)
        crops.append((f"g{row}",crop_text(im,(65,y+3,160,y+70),True)))
        seen_empty=False;count=0
        for j in range(SIZES[im.size]):
            x=202+272*j
            pixels=[im.getpixel((xx,yy)) for xx in range(x+9,x+230,7) for yy in range(y+5,y+104,7)]
            known=sum(p in COLORS for p in pixels)/len(pixels)
            bright=sum(min(p)>150 and max(p)-min(p)<105 for p in pixels)/len(pixels)
            if known<0.05:
                if bright>0.08:reject("image_layout_changed")
                seen_empty=True;continue
            if known<0.55 or seen_empty:reject("image_layout_changed")
            count+=1
            crops.extend(((f"t{row}.{j}",crop_text(im,(x+12,y+8,x+227,y+55))),
                          (f"d{row}.{j}",crop_text(im,(x+12,y+59,x+227,y+103)))))
        if not count:reject("image_empty_group_unverified")
    return crops

def recognize(crops):
    """One bounded local OCR subprocess. No network or shell invocation."""
    from PIL import Image
    sheet=Image.new("L",(340,90*len(crops)),255)
    for i,(_,crop) in enumerate(crops):sheet.paste(crop,(25,i*90+10))
    buf=io.BytesIO();sheet.save(buf,format="PNG")
    try:
        proc=subprocess.run(["tesseract","stdin","stdout","--psm","6","-l","eng","tsv"],
            input=buf.getvalue(),stdout=subprocess.PIPE,stderr=subprocess.DEVNULL,timeout=8,check=True)
    except (OSError,subprocess.SubprocessError):reject("image_ocr_unavailable")
    if len(proc.stdout)>128*1024:reject("image_ocr_invalid")
    rows={k:[] for k,_ in crops}
    try:
        for word in csv.DictReader(io.StringIO(proc.stdout.decode()),delimiter="\t"):
            if word["level"]!="5" or not word["text"].strip():continue
            y=int(word["top"]);i=y//90
            if not 0<=i<len(crops) or y+int(word["height"])>(i+1)*90:raise ValueError()
            rows[crops[i][0]].append((word["text"],float(word["conf"])))
    except (ValueError,KeyError,UnicodeError,TypeError):reject("image_ocr_invalid")
    return rows

def decode_rows(words,day,groups):
    from data_engine import hours
    def text(key,strict=True):
        values=words.get(key,[])
        if not values or strict and any(conf<80 for _,conf in values):reject("image_ocr_uncertain")
        return " ".join(v for v,_ in values)
    if text("date")!=day.strftime("%d.%m.%Y"):reject("wrong_schedule_day")
    out={}
    for row,group in enumerate(GROUPS):
        if text(f"g{row}")!=group:reject("image_group_mismatch")
        spans=[]
        for j in range(5):
            if f"t{row}.{j}" not in words:break
            span=text(f"t{row}.{j}")
            m=re.fullmatch(r"(\d{2}:\d{2})\s*-\s*(\d{2}:\d{2})",span)
            if not m:reject("image_ocr_uncertain")
            try:a,b=minute(m[1]),minute(m[2],True)
            except ValueError:reject("invalid_interval")
            # Duration is independently printed below the range: its unit words
            # are irrelevant, but both numeric components must agree exactly.
            duration=text(f"d{row}.{j}",False)
            # A standalone Latin O appears for the printed zero-hour label.
            # Normalize only that token, and still require exact duration agreement.
            duration=re.sub(r"^O(?=\s)", "0", duration)
            ds=re.findall(r"\d+",duration)
            if len(ds)!=2 or b<=a or a%30 or b%30 or int(ds[0])*60+int(ds[1])!=b-a:reject("image_duration_mismatch")
            spans.append(span)
        if not spans:reject("image_empty_group_unverified")
        try:cells=intervals(", ".join(spans))
        except ValueError:reject("invalid_interval")
        if group in groups:out["GPV"+group]=hours(cells)
    return out

def decode_image(raw,day,groups):
    return decode_rows(recognize(segments(raw)),day,groups)

def cached_decode(raw,day,groups):
    """Reuse verified OCR only for identical freshly fetched bytes and date.
    Raw images are not retained; failed decodes are not cached.
    """
    if not isinstance(raw,bytes) or len(raw)>MAX_BYTES:reject("invalid_sumy_image")
    key=(sha256(raw).digest(),day,tuple(sorted(groups)))
    with CACHE_LOCK:
        hit=DECODE_CACHE.get(key)
        if hit is not None:
            DECODE_CACHE.move_to_end(key)
            return deepcopy(hit)
    result=decode_image(raw,day,key[2])
    with CACHE_LOCK:
        DECODE_CACHE[key]=deepcopy(result)
        DECODE_CACHE.move_to_end(key)
        while len(DECODE_CACHE)>CACHE_LIMIT:DECODE_CACHE.popitem(last=False)
    return result

async def fetch(session,groups,now):
    from data_engine import approved_read,dated_envelope,day_key
    now=now.astimezone(KYIV)
    posts=publications(await approved_read(session,NEWS),now)
    days={};stamps={};ids={}
    for day,(stamp,ident,url) in sorted(posts.items()):
        try:
            if not IMAGE.fullmatch(url):reject("unknown_source")
            raw=await approved_read(session,url,binary=True)
            rows=await asyncio.to_thread(cached_decode,raw,day,groups)
        except (ValueError,OSError,TimeoutError,aiohttp.ClientError):
            if day==now.date():raise
            continue
        key=day_key(day);days[key]=rows;stamps[key]=stamp;ids[key]=ident
    data=dated_envelope("sumy-oe",NAME,days,stamps,now,KEY)
    for key,ident in ids.items():data["dayPublications"][key]["postId"]=ident
    return data
