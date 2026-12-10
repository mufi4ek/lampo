"""Conservative one-address resolution using only operator public directories."""
import re
import unicodedata

def canonical(value,house=False):
    value=unicodedata.normalize("NFKC",value).casefold().strip()
    if house:
        return value
    value=re.sub(r"[’ʼ‘\x60']","",value)
    value=re.sub(r"^(?:вулиця|вул\.?|проспект|просп\.?|провулок|пров\.?|місто|м\.?|село|с\.)\s+","",value)
    return " ".join(value.split())

def field_for(step):
    p=step.prompt.casefold()
    if not step.in_label:return "district"
    if step.house or "будин" in p:return "house"
    if "вулиц" in p or "провул" in p or "проспект" in p:return "street"
    if "населен" in p or "місто" in p or "село" in p:return "city"
    return None

async def resolve_exact(lookup,http,city,street,house,district=""):
    values={"city":city,"street":street,"house":house}
    path=[];seen=set()
    if not 1<=len(lookup.steps)<=7:return {"error":"Непідтримуваний довідник"}
    for step in lookup.steps:
        key=field_for(step)
        if key=="district":
            if path or not step.browse:return {"error":"Обери дільницю у довіднику оператора"}
            options=await lookup.options(http,path,"")
            options=[x for x in options if x.id and len(x.id)<=200]
            if not district:
                return {"districts":[{"id":x.id,"label":x.label} for x in options[:100]],"prompt":step.prompt}
            if district not in {x.id for x in options}:return {"error":"Дільницю не підтверджено"}
            path.append(district);continue
        if key not in values or key in seen:return {"error":"Потрібен ручний пошук"}
        seen.add(key);value=values[key]
        options=await lookup.options(http,path,value)
        exact={x.id for x in options if x.id and len(x.id)<=200 and canonical(x.label,key=="house")==canonical(value,key=="house")}
        if len(exact)!=1:return {"error":"Немає однозначного збігу в довіднику оператора"}
        path.append(next(iter(exact)))
    if seen!={"city","street","house"}:return {"error":"Не всі компоненти адреси підтверджено"}
    result=await lookup.resolve(http,path)
    groups=sorted({g for g in result.groups if re.fullmatch(r"(?:GPV)?[0-9]{1,4}(?:\.[0-9]{1,2})?",g)})
    return {"groups":groups,"path":path,"reason":result.reason}
