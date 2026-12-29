"""Conservative schedule metadata; an outage notice alone is not cancellation."""
import hashlib
import json
import re
from normalize import timestamp

def suspension(data):
    if not isinstance(data,dict):return False
    attention=data.get("attention")
    text=str(attention.get("text","")) if isinstance(attention,dict) else ""
    # Require both an emergency reference and explicit suspension language.
    text=text.casefold().replace("’","'").replace("ʼ","'")
    if not re.search(r"аварійн|екстрен",text):return False
    if re.search(r"скасован[оі]|припинен[оі]|не діють|не застосовуються|не працюють",text) and re.search(r"графік",text):
        # Avoid presenting a cancellation for just one address as region-wide.
        if re.search(r"за адрес|будин|вулиц|окремих|для частини|у частині|можуть|можлив|якщо|у разі|не скасован",text):return False
        return True
    return False

def revision(data):
    if not isinstance(data,dict):return ""
    payload={k:data.get(k) for k in ("regionId","fact","attention","lastUpdateStatus","scheduleSuspended")}
    return hashlib.sha256(json.dumps(payload,sort_keys=True,ensure_ascii=False,separators=(",",":")).encode()).hexdigest()

def checked_at(data):
    try:return max(0,int(data.get("checkedAt",0)))
    except (AttributeError,TypeError,ValueError):return 0

def source_matrix(region,op,feeds,dtek):
    from data_engine import sources, regional_provider
    choices=[{"kind":"operator","name":name} for _,name,_ in sources(region)]
    if region not in ("crimea","sevastopol"):
        for src in op.sources:
            if hasattr(src,"fetch") and regional_provider(src,region):choices.append({"kind":"operator","name":src.name})
    if region in feeds:choices.append({"kind":"mirror","name":feeds[region][2]})
    return choices
