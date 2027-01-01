"""A dated last-resort preview, never a current schedule or emergency claim."""
from copy import deepcopy
from normalize import has_today,day_publication,timestamp
from datetime import timedelta

PRIORITY=frozenset(("kyiv","kyiv-region"))
MAX_AGE=48*3600

def can_bootstrap(region,previous,now,event=None):
    return region in PRIORITY and not event and not has_today(previous,now) and not (
        (previous or {}).get("operationalEvent") or (previous or {}).get("operationalNotice"))

def preview(data,region,groups,now):
    """Accept only complete, structurally valid, explicitly dated same-day
    Svіtlobot data, 24–48 hours old, without operational claims."""
    from adaptive_core import validate
    from data_engine import day_key,coverage
    if (region not in PRIORITY or data.get("sourceId")!="mirror:svitlobot" or
        data.get("sourceOrigin")!="third-party-mirror" or data.get("operationalNotice") or
        data.get("operationalEvent") or data.get("attention") or
        validate(data,region,groups,now,max_age=MAX_AGE)):
        return None
    today=day_key(now.date())
    stamp,kind=day_publication(data,today)
    if (kind!="published" or not stamp or not 86400<=now.timestamp()-stamp<MAX_AGE or
        not 86400<=now.timestamp()-timestamp(data)<MAX_AGE or
        coverage(data,groups,now)!=48*len(groups)):
        return None
    result=deepcopy(data)
    # Keep today's known plan only; do not advertise tomorrow off a stale export.
    result["fact"]["data"]={today:result["fact"]["data"][today]}
    result["dayPublications"]={today:result["dayPublications"][today]}
    result["lastUpdateStatus"]={"ok":False,"status":"stale_preview"}
    result["checkedAt"]=0
    result["scheduleSuspended"]=False
    result["stalePreview"]=True
    return result
