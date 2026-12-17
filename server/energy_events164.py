"""Staging contract for manually reviewed official energy bulletins.
No network fetching, no schedule mutation, no push delivery.
"""
from datetime import datetime, timezone, timedelta
from urllib.parse import urlsplit
import re

SOURCES={"ukrenergo": {"ua.energy","www.ua.energy"}, "minenergy":{"mev.gov.ua","www.mev.gov.ua"}}
KINDS={"restriction","emergency","restoration","information"}
def instant(value):
    d=datetime.fromisoformat(value.replace("Z","+00:00"))
    if d.tzinfo is None:raise ValueError("timezone required")
    return d.astimezone(timezone.utc)

def normalize(row, *, now=None):
    now=now or datetime.now(timezone.utc)
    source=row["source"]; url=urlsplit(row["url"])
    if source not in SOURCES or url.scheme!="https" or url.hostname not in SOURCES[source] or url.username or url.password or url.port not in (None,443):
        raise ValueError("unapproved source")
    if row["kind"] not in KINDS:raise ValueError("unknown kind")
    ident=row["id"]
    if not isinstance(ident,str) or not re.fullmatch(r"[A-Za-z0-9_-]{1,100}",ident):raise ValueError("invalid id")
    published=instant(row["published"]);expires=instant(row["expires"])
    if published>now+timedelta(minutes=5) or expires<=published or expires-published>timedelta(days=7):
        raise ValueError("invalid validity window")
    title=row["title"]
    if not isinstance(title,str) or not 1<=len(title.strip())<=240:raise ValueError("invalid title")
    return {"id":source+":"+ident,"source":source,"url":row["url"],"kind":row["kind"],"title":title.strip(),"published":published.isoformat(),"expires":expires.isoformat(),"scope":"national","affectsHouseSchedule":False}

def active_events(rows, *, now=None):
    now=now or datetime.now(timezone.utc)
    events={}
    for row in rows:
        event=normalize(row,now=now)
        old=events.get(event["id"])
        if old and instant(old["published"])==instant(event["published"]) and old!=event:raise ValueError("conflicting bulletin")
        if not old or instant(event["published"])>instant(old["published"]):events[event["id"]]=event
    return sorted((e for e in events.values() if instant(e["published"])<=now<instant(e["expires"])),key=lambda e:(e["published"],e["id"]),reverse=True)
