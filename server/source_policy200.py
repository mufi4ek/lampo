"""Conservative gate for preferring the existing direct operator adapter."""
from datetime import datetime, timedelta
from normalize import KYIV

def complete_operator_day(data, groups, now, previous=None):
    if data.get("sourceKind")!="operator" or not groups:
        return False
    key=str(int(datetime.combine(now.date(),datetime.min.time(),KYIV).timestamp()))
    today=data.get("fact",{}).get("data",{}).get(key,{})
    for group in groups:
        hours=today.get("GPV"+str(group),{})
        if not all(h in hours and hours[h] in {"s11","s12","s13","s21","s22","s23","s31","s32","s33","yes","no","maybe","first","second","mfirst","msecond"} for h in map(str,range(1,25))):
            return False
    # Do not silently discard already-published tomorrow groups or known slots.
    tomorrow=str(int(datetime.combine(now.date()+timedelta(days=1),datetime.min.time(),KYIV).timestamp()))
    from rollover15 import protects_cached_day
    if not protects_cached_day(data.get("regionId"),previous,tomorrow,now):return True
    old=(previous or {}).get("fact",{}).get("data",{}).get(tomorrow,{})
    new=data.get("fact",{}).get("data",{}).get(tomorrow,{})
    for group,hours in old.items():
        if not isinstance(hours,dict):continue
        for h,value in hours.items():
            if value not in ("",None,"unknown","s00"):
                replacement=new.get(group,{}).get(h)
                if replacement in ("",None,"unknown","s00"):return False
    return True

