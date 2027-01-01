"""Coarse administrative coverage keys, not electrical boundaries or home coordinates."""
from reliability import status_summary

# ISO 3166-2 identifiers for the administrative region containing an operator.
# Multiple operators in one oblast remain distinct and are never aggregated as
# complete service territories. No geometry or infrastructure locations stored.
AREA={
 "kyiv":"UA-30","kyiv-region":"UA-32","dnipro":"UA-12","cek":"UA-12",
 "dtek-dem":"UA-14","luhansk-leo":"UA-09","odesa":"UA-51","kharkiv-oe":"UA-63",
 "lviv-oe":"UA-46","zaporizhzhia-oe":"UA-23","vinnytsia-oe":"UA-05","poltava-oe":"UA-53",
 "prykarpattia-oe":"UA-26","zakarpattia-oe":"UA-21","khmelnytskyi-oe":"UA-68","zhytomyr-oe":"UA-18",
 "cherkasy-oe":"UA-71","rivne-oe":"UA-56","mykolaiv-oe":"UA-48","sumy-oe":"UA-59",
 "ternopil-oe":"UA-61","volyn-oe":"UA-07","kherson-oe":"UA-65","chernihiv-oe":"UA-74",
 "kirovohrad-oe":"UA-35","chernivtsi-oe":"UA-77","sevastopol":"UA-40","crimea":"UA-43",
}

def coverage(region,groups,data,now,configured,owned):
    status=status_summary(data,groups,now)
    if not configured:state="not-configured"
    elif status["mode"]=="emergency":state="official-emergency"
    elif status["freshness"]=="current" and status["mode"]=="scheduled":
        state="current-complete" if status["today"]=="complete" else "current-partial"
    elif data:state="stale-or-unknown"
    else:state="configured-unverified"
    return {"areaKey":AREA.get(region),"scope":"operator","state":state,
            "ownedAdapter":bool(owned),"knownHalfHoursToday":status["knownHalfHoursToday"],
            "expectedHalfHoursPerDay":status["expectedHalfHoursPerDay"],
            "sourceOrigin":data.get("sourceOrigin") if data else None}

def area_index(regions):
    out={}
    for region in regions:
        key=AREA.get(region)
        if key:out.setdefault(key,[]).append(region)
    return [{"areaKey":key,"operators":sorted(ids)} for key,ids in sorted(out.items())]
