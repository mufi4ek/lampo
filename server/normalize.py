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
    days, notes, updates = {}, [], []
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
                updates.append(schedule.updated_at.astimezone(KYIV))
    if not days:
        raise ValueError("No published schedule")
    return {"regionId":region,"source":source,
            "fact":{"update":max(updates).strftime(STAMP) if updates else "", "data":days},
            "attention":{"text":"\n".join(notes)[:2400]} if notes else None,
            "lastUpdateStatus":{"status":"parsed","ok":True}}

def observation_stamp(candidate,previous,now):
    """Only for a successfully parsed current operator response without a publication time.
    Keep a stable first-observed timestamp for identical content, not a fake operator publication.
    """
    if timestamp(candidate) or not has_today(candidate,now):return candidate
    candidate["publicationKind"]="observed"
    same=bool(previous and previous.get("publicationKind")=="observed"
        and previous.get("source")==candidate.get("source")
        and previous.get("fact",{}).get("data")==candidate["fact"]["data"]
        and previous.get("attention")==candidate.get("attention")
        and 0<timestamp(previous)<=now.timestamp()+300)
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

def should_replace(previous, candidate, now):
    # Never replace today's usable cache with an older publication or a future-only result.
    if not has_today(candidate, now):
        return previous is None
    if previous is None or not has_today(previous, now):
        return True
    return not timestamp(previous) or timestamp(candidate) >= timestamp(previous)

