"""Separate verified operating mode from schedule coverage and freshness."""
import hashlib
import json
import re
from datetime import datetime, timedelta, time
from normalize import timestamp, day_publication, KYIV

MAX_PUBLICATION_AGE = 86400
MAX_CHECK_AGE = 1800
MAX_NOTICE_AGE = 21600

def notice_suspends(text):
    if not isinstance(text,str):return False
    text=text.casefold().replace("’","'").replace("ʼ","'")
    if not re.search(r"аварійн|екстрен",text) or not re.search(r"графік",text):return False
    if re.search(r"за адрес|будин|вулиц|окремих|для частини|у частині|можуть|можлив|якщо|у разі|не скасован|не припинен|завершен|відновлен|повернулись|повернулися|не введен|не застосован",text):return False
    return bool(re.search(r"скасован[оі]|припинен[оі]|не діють|не застосовуються|не працюють",text))

def suspension(data):
    """Lexical detection only; never use alone to assert an active emergency."""
    if not isinstance(data,dict):return False
    attention=data.get("attention")
    return notice_suspends(attention.get("text")) if isinstance(attention,dict) else False

def confirmed_suspension(data,now=None):
    """Require official provenance for any operational claim."""
    if not isinstance(data,dict) or data.get("sourceOrigin")!="official" or not suspension(data):
        return False
    now=now or datetime.now(KYIV)
    notice=data.get("operationalNotice")
    if isinstance(notice,dict):
        if notice.get("scope")!="region" or notice.get("kind")!="emergency" or not notice_suspends(notice.get("text")):
            return False
        stamp=notice.get("publishedAt")
        if not isinstance(stamp,int) or isinstance(stamp,bool):return False
    else:
        # Older official operator adapters can provide dated published notes.
        # The locally observed moment is not a notice publication timestamp.
        if data.get("publicationKind")=="observed" or data.get("sourceId")=="engine:dtek":
            return False
        stamp=timestamp(data)
    return 0<stamp and -300<=now.timestamp()-stamp<MAX_NOTICE_AGE

def checked_at(data):
    try:return max(0,int(data.get("checkedAt",0)))
    except (AttributeError,TypeError,ValueError):return 0

def published_for_day(data,key):
    """A legacy shared timestamp is valid only in the absence of day metadata.
    For undated observations, the observed day must be the requested day.
    """
    stamp,kind=day_publication(data,key)
    if kind=="published":return stamp
    if kind!="observed" or data.get("publicationKind")!="observed":return 0
    observed=timestamp(data)
    if not observed:return 0
    day=data.get("observedDay") or str(int(datetime.combine(datetime.fromtimestamp(observed,KYIV).date(),time(),KYIV).timestamp()))
    return observed if day==key else 0

def status_summary(data,groups,now):
    """Independent axes. 'scheduled' describes a usable plan, never physical power."""
    now=now.astimezone(KYIV)
    day=str(int(datetime.combine(now.date(),time(),KYIV).timestamp()))
    tomorrow=str(int(datetime.combine(now.date()+timedelta(days=1),time(),KYIV).timestamp()))
    data=data or {}
    days=data.get("fact",{}).get("data",{})
    expected={"GPV"+str(g) for g in groups}
    def count(key):
        from data_engine import half_pair
        rows=days.get(key,{})
        pairs=[half_pair(rows.get(g,{}).get(str(h))) for g in expected for h in range(1,25)]
        return sum("0" not in pair for pair in pairs),sum(c!="0" for pair in pairs for c in pair)
    total=24*len(expected)
    today_count,today_halves=count(day)
    tomorrow_count,tomorrow_halves=count(tomorrow)
    available=lambda n: "complete" if total and n==2*total else "partial" if n else "unavailable"
    stamp=now.timestamp()
    checked=bool(data.get("lastUpdateStatus",{}).get("ok") and
                 -300<=stamp-checked_at(data)<MAX_CHECK_AGE)
    def freshness(key,halves):
        published=published_for_day(data,key)
        if not halves:return "unavailable"
        return "current" if checked and published and -300<=stamp-published<MAX_PUBLICATION_AGE else "stale"
    today_fresh=freshness(day,today_halves)
    tomorrow_fresh=freshness(tomorrow,tomorrow_halves)
    emergency=checked and confirmed_suspension(data,now)
    fresh=emergency or today_fresh=="current"
    # Preserve uncertainty for a stale emergency; do not infer normal operation.
    prior_emergency=data.get("sourceOrigin")=="official" and suspension(data)
    return {"mode":"emergency" if emergency else "scheduled" if fresh and today_halves and not prior_emergency else "unknown",
            "freshness":"current" if fresh else "stale" if data else "unavailable",
            "today":available(today_halves),"tomorrow":available(tomorrow_halves),
            "todayFreshness":today_fresh,"tomorrowFreshness":tomorrow_fresh,
            "knownHoursToday":today_count,"knownHoursTomorrow":tomorrow_count,"expectedHoursPerDay":total, "knownHalfHoursToday":today_halves,"knownHalfHoursTomorrow":tomorrow_halves,"expectedHalfHoursPerDay":2*total}

def revision(data):
    if not isinstance(data,dict):return ""
    payload={k:data.get(k) for k in ("regionId","fact","attention","operationalNotice","operationalEvent","dayPublications","sourceOrigin","lastUpdateStatus","scheduleSuspended")}
    return hashlib.sha256(json.dumps(payload,sort_keys=True,ensure_ascii=False,separators=(",",":")).encode()).hexdigest()

def source_matrix(region,op,feeds,dtek):
    from data_engine import sources, regional_provider
    choices=[{"kind":"operator","name":name} for _,name,_ in sources(region)]
    import partner16
    if partner16.config(region):choices.insert(0,{"kind":"operator","name":partner16.NAME})
    if region not in ("crimea","sevastopol"):
        for src in op.sources:
            if hasattr(src,"fetch") and regional_provider(src,region):choices.append({"kind":"operator","name":src.name})
    from operational_events import SUPPORTED,NAME
    if region in SUPPORTED:choices.append({"kind":"notice","name":NAME})
    import koda16
    if koda16.enabled(region):choices.append({"kind":"notice","name":koda16.NAME})
    if region in feeds:choices.append({"kind":"mirror","name":feeds[region][2]})
    if region in ("kyiv","kyiv-region"):
        from kyiv13 import NAME
        choices.append({"kind":"mirror","name":NAME})
    return choices
