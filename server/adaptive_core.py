"""Validated schedule selection and conflict reporting; never invent missing slots."""
from datetime import timedelta
from itertools import combinations
from normalize import timestamp, day_publication
from reliability import confirmed_suspension

MAX_GROUPS=300
MAX_CANDIDATES=20
HOURS=frozenset(str(h) for h in range(1,25))

def validate(data,region,groups,now,*,max_age=86400):
    from data_engine import day_key, STATES
    if not isinstance(data,dict) or data.get("regionId")!=region:return "wrong_region"
    fact=data.get("fact")
    if not isinstance(fact,dict) or not isinstance(fact.get("data"),dict):return "invalid_schedule_payload"
    days=fact["data"]
    if len(days)>2:return "invalid_schedule_days"
    allowed_dates={day_key(now.date()),day_key(now.date()+timedelta(days=1))}
    allowed_groups={"GPV"+str(g) for g in groups}
    if not allowed_groups or len(allowed_groups)>MAX_GROUPS:return "invalid_group_registry"
    for date,rows in days.items():
        if date not in allowed_dates:return "wrong_schedule_day"
        if not isinstance(rows,dict) or len(rows)>MAX_GROUPS:return "invalid_groups"
        for group,row in rows.items():
            if group not in allowed_groups:return "unknown_group"
            if not isinstance(row,dict) or len(row)>24:return "invalid_hours"
            for hour,value in row.items():
                if hour not in HOURS:return "invalid_hour"
                if not isinstance(value,str) or (value not in STATES and value!="unknown" and not (len(value)==3 and value[0]=="s" and all(c in "0123" for c in value[1:]))):
                    return "invalid_state"
    publications=data.get("dayPublications")
    if publications is not None:
        if not isinstance(publications,dict) or set(publications)!=set(days):return "invalid_day_publication"
        for key,row in publications.items():
            if not isinstance(row,dict) or row.get("kind") not in ("published","observed"):return "invalid_day_publication"
            if row["kind"]=="published":
                stamp=row.get("publishedAt")
                if type(stamp) is not int or not -300<=now.timestamp()-stamp<max_age:return "invalid_day_publication"
    if not days and not confirmed_suspension(data,now):return "missing_today"
    return ""

def origin(data):
    return "official" if data.get("sourceOrigin")=="official" else "mirror"

def identity(data):
    return str(data.get("sourceId") or data.get("source") or "unknown")[:120]

def compare(a,b,groups,now):
    """Only compare same publication version; newer revisions may legitimately disagree."""
    from data_engine import day_key,half_pair
    if confirmed_suspension(a,now) or confirmed_suspension(b,now):return 0,0
    known=conflict=0
    for day in (now.date(),now.date()+timedelta(days=1)):
        key=day_key(day)
        at,ak=day_publication(a,key);bt,bk=day_publication(b,key)
        if not at or at!=bt or ak!=bk or ak!="published":continue
        left=a["fact"]["data"].get(key,{})
        right=b["fact"]["data"].get(key,{})
        for g in groups:
            l=left.get("GPV"+str(g),{});r=right.get("GPV"+str(g),{})
            for hour in range(1,25):
                for x,y in zip(half_pair(l.get(str(hour))),half_pair(r.get(str(hour)))):
                    if x!="0" and y!="0":
                        known+=1
                        if x!=y:conflict+=1
    return known,conflict

def select(region,candidates,groups,now,previous):
    """Return validated ranked candidates and metadata for the selected publication.

    Equal-version, contradictory official sources are quarantined; a mirror
    cannot win a conflicting equal-version comparison with an official source.
    A complete newer publication is not treated as a conflict with old data.
    Existing last-good preservation remains mandatory.
    """
    from data_engine import rank_candidates,candidate_error
    valid=[];rejected={};quarantined=set();disagreements=0;comparisons=0
    groups=tuple(groups)
    for d in candidates[:MAX_CANDIDATES]:
        reason=validate(d,region,groups,now)
        if not reason:reason=candidate_error(d,previous,now)
        if reason:rejected[reason]=rejected.get(reason,0)+1
        else:valid.append(d)
    official_conflict_stamps=set()
    for (i,a),(j,b) in combinations(enumerate(valid),2):
        known,conflict=compare(a,b,groups,now)
        if known:comparisons+=1
        if not conflict:continue
        disagreements+=conflict
        if origin(a)==origin(b)=="official":
            quarantined.update((i,j))
            official_conflict_stamps.add(timestamp(a))
        elif origin(a)!=origin(b):
            quarantined.add(j if origin(a)=="official" else i)
        else:
            # Mirrors may be copies of the same origin; no majority vote.
            quarantined.update((i,j))
    if official_conflict_stamps:
        cutoff=max(official_conflict_stamps)
        quarantined.update(i for i,d in enumerate(valid) if timestamp(d)<=cutoff and not confirmed_suspension(d,now))
    eligible=[d for i,d in enumerate(valid) if i not in quarantined]
    ranked=rank_candidates(eligible,groups,now,previous)
    summary={"candidates":len(candidates),"valid":len(valid),"comparedPairs":comparisons,
             "conflictingHalfHours":disagreements,"quarantined":len(quarantined),"rejected":rejected,
             "state":"conflict" if quarantined else "unavailable" if not valid else "single-source" if len(valid)==1 else "compared" if comparisons else "multiple-uncompared"}
    if ranked:
        summary["selectedSource"]=identity(ranked[0])
    return ranked,summary
