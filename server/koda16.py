"""Supplemental official Kyiv Oblast RSS. No inferred region-wide outages."""
import asyncio
import os
import re
import xml.etree.ElementTree as ET
from email.utils import parsedate_to_datetime
from operational_events import MAX_AGE

KEY="notice:koda"
NAME="Київська ОВА · RSS"
URL="https://koda.gov.ua/feed/"
REGION="kyiv-region"

def enabled(region):
    # Coordinated client rollout required for the new event provenance.
    return region==REGION and os.environ.get("LAMPO_KODA_NOTICES")=="1"

def title_kind(title):
    t=" ".join(title.casefold().replace("’","'").split())
    m=re.fullmatch(r"(?:для київщини|на київщині|у київській області|київщина:) (.+)",t)
    if not m:return None
    statement=m.group(1)
    if re.fullmatch(r"(?:застосовано|запроваджено|введено|тривають) екстрені відключення(?: електроенергії)?[.!]?",statement):
        return "emergency"
    if re.fullmatch(r"(?:застосовано|запроваджено|введено) стабілізаційні відключення(?: електроенергії)? за графіками[.!]?",statement):
        return "restored"
    if re.fullmatch(r"(?:повертаємось|повертаємося) до графіків(?: відключень)?[.!]?",statement) or re.fullmatch(r"екстрені відключення(?: електроенергії)? (?:скасовано|завершено|припинено)[.!]?",statement):
        return "restored"
    return None

def parse(raw,now):
    if not isinstance(raw,str) or len(raw)>512*1024 or re.search(r"<!\s*(?:DOCTYPE|ENTITY)",raw,re.I):
        raise ValueError("invalid KODA RSS")
    root=ET.fromstring(raw)
    channel=root.find("channel")
    if root.tag!="rss" or channel is None or channel.findtext("link")!="https://koda.gov.ua/":
        raise ValueError("wrong KODA feed")
    items=channel.findall("item")
    if not 1<=len(items)<=100:raise ValueError("invalid RSS items")
    events=[]
    for item in items:
        title=item.findtext("title") or ""
        guid=item.findtext("guid") or ""
        link=item.findtext("link") or ""
        match=re.fullmatch(r"https://koda\.gov\.ua/\?p=([1-9][0-9]{0,11})",guid)
        if not match or not re.fullmatch(r"https://koda\.gov\.ua/[a-z0-9%/-]+/",link):continue
        try:
            dt=parsedate_to_datetime(item.findtext("pubDate") or "")
            if dt.tzinfo is None:continue
            stamp=int(dt.timestamp())
        except (ValueError,TypeError,OverflowError):continue
        if not -300<=now.timestamp()-stamp<MAX_AGE:continue
        kind=title_kind(title)
        if kind:events.append({"kind":kind,"scope":"unknown" if kind=="uncertain" else "region",
                               "region":REGION,"publishedAt":stamp,"sourceId":KEY,
                               "postId":int(match[1]),"url":guid})
    return max(events,key=lambda e:(e["publishedAt"],e["postId"]),default=None)

async def fetch(session,now):
    from data_engine import approved_read,SourceRejected
    raw=await asyncio.wait_for(approved_read(session,URL),8)
    try:return parse(raw,now)
    except (ValueError,ET.ParseError,RecursionError):raise SourceRejected("koda_layout_changed") from None
