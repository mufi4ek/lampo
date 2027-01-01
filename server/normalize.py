"""Small, testable adapter from operator intervals to Lampa's half-hour format."""
from datetime import datetime, time, timedelta
from zoneinfo import ZoneInfo

KYIV = ZoneInfo("Europe/Kyiv")
STAMP = "%d.%m.%Y %H:%M"
# The Android decoder accepts explicit pairs, including unknown and mixed states.
def slots(day, outages):
    cells = []
    midnight = datetime.combine(day, time(), KYIV)
    for i in range(48):
        start = midnight + timedelta(minutes=30*i)
        end = start + timedelta(minutes=30)
        overlaps = [o for o in outages if o.start < end and o.end > start]
        if any(not o.possible and o.start <= start and o.end >= end for o in overlaps):
            cells.append("2")
        elif any(not o.possible for o in overlaps):
            cells.append("3")  # partial coverage: never promise power
        elif overlaps:
            cells.append("3")
        else:
            cells.append("1")
    return {str(i+1): "s"+"".join(cells[i*2:i*2+2]) for i in range(24)}

def normalize(region, schedules, source, now):
    days, notes, updates = {}, [], {}
    for day, schedule in sorted(schedules.items()):
        if day not in (now.date(), now.date()+timedelta(days=1)):
            continue
        groups = {"GPV"+g: slots(day, outages) for g, outages in schedule.groups.items()}
        for g, reason in schedule.unknown.items():
            groups["GPV"+g] = {str(i): "s00" for i in range(1,25)}
            if reason and reason not in notes:
                notes.append(reason)
        for note in schedule.notes:
            if note and note not in notes:
                notes.append(note)
        if schedule.image_url:
            notes.append("Графік оператора: "+schedule.image_url)
        if groups:
            key = str(int(datetime.combine(day,time(),KYIV).timestamp()))
            days[key] = groups
            if schedule.updated_at:
                updates[key]=schedule.updated_at.astimezone(KYIV)
    if not days:
        raise ValueError("No published schedule")
    today=str(int(datetime.combine(now.date(),time(),KYIV).timestamp()))
    return {"regionId":region,"source":source,
            "dayPublications":{key:{"kind":"published","publishedAt":int(updates[key].timestamp())}
                               if key in updates else {"kind":"observed"} for key in days},
            "fact":{"update":updates[today].strftime(STAMP) if today in updates else "", "data":days},
            "attention":{"text":"\n".join(notes)[:2400]} if notes else None,
            "lastUpdateStatus":{"status":"parsed","ok":True}}

def observation_stamp(candidate,previous,now):
    """Only for a successfully parsed current operator response without a publication time.
    Keep a stable first-observed timestamp for identical content, not a fake operator publication.
    """
    if timestamp(candidate) or not has_today(candidate,now):return candidate
    candidate["publicationKind"]="observed"
    day=str(int(datetime.combine(now.astimezone(KYIV).date(),time(),KYIV).timestamp()))
    prior_stamp=timestamp(previous)
    same=bool(previous and previous.get("publicationKind")=="observed"
        and previous.get("source")==candidate.get("source")
        and previous.get("fact",{}).get("data",{}).get(day)==candidate["fact"]["data"].get(day)
        and previous.get("attention")==candidate.get("attention")
        and 0<prior_stamp<=now.timestamp()+300
        and previous.get("observedDay",str(int(datetime.combine(datetime.fromtimestamp(prior_stamp,KYIV).date(),time(),KYIV).timestamp())))==day)
    candidate["observedDay"]=day
    candidate["fact"]["update"]=previous["fact"]["update"] if same else now.strftime(STAMP)
    return candidate

def has_today(data, now):
    try:
        days=data["fact"]["data"]
        if not isinstance(days,dict):return False
        for key in days:
            try:
                if datetime.fromtimestamp(int(key),KYIV).date()==now.astimezone(KYIV).date():
                    return True
            except (ValueError,TypeError,OverflowError,OSError):
                continue
    except (KeyError,TypeError):
        pass
    return False

def timestamp(data):
    try:
        return datetime.strptime(data["fact"]["update"],STAMP).replace(tzinfo=KYIV).timestamp()
    except (KeyError, ValueError, TypeError):
        return 0

def day_publication(data,key):
    """Return (epoch, kind), with legacy shared timestamps as compatibility fallback."""
    if not data or key not in data.get("fact",{}).get("data",{}):return 0,"missing"
    meta=data.get("dayPublications")
    if isinstance(meta,dict) and key in meta:
        row=meta[key]
        if not isinstance(row,dict):return 0,"unknown"
        if row.get("kind")=="published":
            stamp=row.get("publishedAt")
            return (stamp,"published") if type(stamp) is int and stamp>0 else (0,"unknown")
        return 0,"observed"
    kind=data.get("publicationKind","published")
    return (timestamp(data),"published") if kind=="published" else (0,kind)

def should_replace(previous, candidate, now):
    # Never replace today's usable cache with an older publication or a future-only result.
    if not has_today(candidate, now):
        return previous is None
    if previous is None or not has_today(previous, now):
        return True
    key=str(int(datetime.combine(now.astimezone(KYIV).date(),time(),KYIV).timestamp()))
    old,old_kind=day_publication(previous,key)
    new,new_kind=day_publication(candidate,key)
    if old_kind==new_kind=="published" and old and new:return new>=old
    return not timestamp(previous) or timestamp(candidate) >= timestamp(previous)

