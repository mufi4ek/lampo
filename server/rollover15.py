"""Kyiv calendar boundary: promote only an explicitly published next day."""
from datetime import datetime,timedelta,time
from copy import deepcopy
from normalize import KYIV,STAMP,day_publication

PRIORITY=frozenset(("kyiv","kyiv-region"))

def key(day):
    return str(int(datetime.combine(day,time(),KYIV).timestamp()))

def reconcile(data,started,now):
    """A validated pre-midnight response may still contain the new day's plan.
    Never turn a pre-midnight observation into a new day's publication.
    """
    if data.get("regionId") not in PRIORITY or started.date()==now.date():
        return data
    from reliability import confirmed_suspension
    if confirmed_suspension(data,now):
        return data
    if now.date()!=started.date()+timedelta(days=1):
        return None
    today=key(now.date())
    publication,kind=day_publication(data,today)
    if kind!="published" or not publication or not -300<=now.timestamp()-publication<86400:
        return None
    result=deepcopy(data)
    result["fact"]["data"]={today:result["fact"]["data"][today]}
    result["fact"]["update"]=datetime.fromtimestamp(publication,KYIV).strftime(STAMP)
    result["dayPublications"]={today:{"kind":"published","publishedAt":publication}}
    result["publicationKind"]="published"
    result.pop("observedDay",None)
    return result

def protects_cached_day(region,previous,day,now):
    """An explicitly expired tomorrow may not veto a newer usable today.
    Unknown or not-yet-expired publications remain protected.
    """
    if region not in PRIORITY or day!=key(now.date()+timedelta(days=1)):
        return True
    stamp,kind=day_publication(previous,day)
    return not (kind=="published" and stamp and now.timestamp()-stamp>=86400)

def poll_delay(region,now,ordinary):
    """Poll just after Kyiv midnight instead of waiting a whole interval."""
    if region not in PRIORITY:
        return ordinary
    now=now.astimezone(KYIV)
    midnight=datetime.combine(now.date()+timedelta(days=1),time(),KYIV)
    return min(ordinary,max(1,midnight.timestamp()-now.timestamp()+2))
