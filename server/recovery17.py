"""Bounded faster recovery and conservative timeout marking for Kyiv."""
from copy import deepcopy
from stale17 import PRIORITY
from reliability import revision

def next_poll(region,ordinary,failures,jitter=0):
    if region not in PRIORITY or failures<=0:return ordinary
    # One-minute retry initially, then 2, 4, then ordinary interval.
    return min(ordinary,60*2**min(failures-1,3)+max(0,min(15,jitter)))

def failed_snapshot(region,before,after):
    # A refresh can publish successfully and then time out recording history.
    # Do not downgrade a new snapshot in that case.
    if (region not in PRIORITY or not before or after!=before or
        not after.get("lastUpdateStatus",{}).get("ok")):
        return None
    result=deepcopy(after)
    result["lastUpdateStatus"]={"ok":False,"status":"refresh_interrupted"}
    result["revision"]=revision(result)
    return result
