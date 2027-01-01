"""Owned readers for public regional operator APIs; no address or account requests."""
import json
import re
from datetime import datetime, timedelta
from html.parser import HTMLParser
from normalize import KYIV, STAMP

MK_BASE="https://off.energy.mk.ua"
MK_QUEUES=MK_BASE+"/api/outage-queue/by-type/3"
MK_TIMES=MK_BASE+"/api/schedule/time-series"
MK_ACTIVE=MK_BASE+"/api/v2/schedule/active"
LV_BASE="https://api.loe.lviv.ua/api/menu_items/"
LV_TODAY=LV_BASE+"238"
LV_TOMORROW=LV_BASE+"256"
CV_TODAY="https://oblenergo.cv.ua/shutdowns/"
CV_TOMORROW=CV_TODAY+"?next"
SOURCES={
    "mykolaiv-oe":("engine:mykolaiv","Миколаївобленерго · Lampo",MK_ACTIVE),
    "lviv-oe":("engine:lviv","Львівобленерго · Lampo",LV_TODAY),
    "chernivtsi-oe":("engine:chernivtsi","Чернівціобленерго · Lampo",CV_TODAY),
}
# Lower-priority potential outages may overlap a definite operator state.
MK_STATE={"ENABLE":("1",2),"OFF":("2",3),"SURE_OFF":("2",3),
          "PROBABLY_OFF":("3",2),"POSSIBLE_OUTAGE":("3",1)}

def reject(code):
    from data_engine import SourceRejected
    raise SourceRejected(code)

def valid_id(value):
    return type(value) is int and 0<value<2**31

def utc_stamp(value):
    if not isinstance(value,str):raise ValueError("timestamp")
    stamp=datetime.fromisoformat(value.replace("Z","+00:00"))
    if stamp.tzinfo is None:raise ValueError("timezone")
    return stamp.astimezone(KYIV)

def parse_json(raw,kind):
    try:
        data=json.loads(raw)
        if not isinstance(data,kind):raise ValueError()
        return data
    except (TypeError,ValueError,RecursionError):
        reject("invalid_json")

def mk_queues(raw,groups):
    rows=parse_json(raw,list)
    if not 0<len(rows)<=100:reject("invalid_queue_registry")
    registry={}; names=set(); allowed=set(groups)
    for row in rows:
        if not isinstance(row,dict):reject("invalid_queue_registry")
        group=row.get("name"); identifier=row.get("id")
        if not isinstance(group,str) or group not in allowed:continue
        if not valid_id(identifier) or row.get("type_id")!=3 or row.get("deleted") not in (0,False,None) or identifier in registry or group in names:
            reject("invalid_queue_registry")
        registry[identifier]=group;names.add(group)
    if not registry:reject("missing_queues")
    return registry

def mk_times(raw):
    rows=parse_json(raw,list)
    if len(rows)!=48:reject("invalid_time_registry")
    registry={}; seen=set()
    def clock(i):return f"{(i//2)%24:02d}:{(i%2)*30:02d}:00"
    for row in rows:
        if not isinstance(row,dict) or not valid_id(row.get("id")):reject("invalid_time_registry")
        for i in range(48):
            if row.get("start")==clock(i) and row.get("end")==clock(i+1):break
        else:reject("invalid_time_registry")
        if row["id"] in registry or i in seen:reject("invalid_time_registry")
        registry[row["id"]]=i;seen.add(i)
    return registry

def parse_mykolaiv(raw,queues,times,now):
    from data_engine import day_key,hours,dated_envelope
    now=now.astimezone(KYIV)
    days={}; publications={}
    records=parse_json(raw,list)
    if not records:reject("schedule_not_published")
    if len(records)>7:reject("invalid_schedule_days")
    for record in records:
        try:
            if not isinstance(record,dict):raise ValueError()
            start,end=utc_stamp(record["from"]),utc_stamp(record["to"])
            day=start.date()
            if day not in (now.date(),now.date()+timedelta(days=1)):continue
            if (start.hour,start.minute,start.second)!=(0,0,0) or not (
                end.date()==day and (end.hour,end.minute)==(23,59)
                or end.date()==day+timedelta(days=1) and (end.hour,end.minute,end.second)==(0,0,0)):
                raise ValueError()
            rows=record["series"]
            if not isinstance(rows,list) or len(rows)>5000:raise ValueError()
            key=day_key(day)
            if key in days:reject("duplicate_schedule_day")
            cells={}; updates=[]
            for row in rows:
                if not isinstance(row,dict):raise ValueError()
                q,t=row.get("outage_queue_id"),row.get("time_series_id")
                if not valid_id(q) or not valid_id(t):raise ValueError()
                if q not in queues:continue
                if t not in times:reject("unknown_time_slot")
                if row.get("outage_schedule_id")!=record.get("id"):reject("wrong_schedule_id")
                state=MK_STATE.get(row.get("type")) if isinstance(row.get("type"),str) else None
                if state is None:continue
                published=utc_stamp(row.get("updated_at") or row.get("created_at"))
                if not -300<=(now-published).total_seconds()<86400:continue
                updates.append(published)
                position=(queues[q],times[t])
                current=cells.get(position)
                if current is None or state[1]>current[1]:cells[position]=state
                elif state[1]==current[1] and state[0]!=current[0]:cells[position]=("0",state[1])
            if not updates:continue
            out={}
            for group in set(queues.values()):
                values=[cells.get((group,i),("0",0))[0] for i in range(48)]
                if any(v!="0" for v in values):out["GPV"+group]=hours(values)
            if out:days[key]=out;publications[key]=max(updates)
        except (KeyError,TypeError,ValueError,OverflowError) as exc:
            from data_engine import SourceRejected
            if isinstance(exc,SourceRejected):raise
            reject("invalid_mykolaiv_payload")
    if not publications:reject("schedule_not_published")
    return dated_envelope("mykolaiv-oe",SOURCES["mykolaiv-oe"][1],days,publications,now,source_id="engine:mykolaiv")

class Text(HTMLParser):
    def __init__(self):
        super().__init__(convert_charrefs=True);self.parts=[];self.skip=0
    def handle_starttag(self,tag,attrs):
        if tag in ("script","style"):self.skip+=1
        elif not self.skip:self.parts.append(" ")
    def handle_endtag(self,tag):
        if tag in ("script","style"):self.skip=max(0,self.skip-1)
        elif not self.skip:self.parts.append(" ")
    def handle_data(self,data):
        if not self.skip:self.parts.append(data)

def lv_day(raw,identifier,day,groups,now):
    from data_engine import hours
    item=parse_json(raw,dict)
    if item.get("id")!=identifier:reject("wrong_menu_item")
    html=item.get("rawHtml") or item.get("rawMobileHtml")
    if not html: return None,None
    if not isinstance(html,str) or len(html)>100000:reject("invalid_lviv_payload")
    parser=Text();parser.feed(html)
    text=" ".join("".join(parser.parts).split())
    update=re.search(r"станом\s+на\s+(\d{1,2}:\d{2})\s+(\d{2}\.\d{2}\.\d{4})",text,re.I)
    if not update:reject("missing_timestamp")
    try:published=datetime.strptime(update[2]+" "+update[1],STAMP).replace(tzinfo=KYIV)
    except ValueError:reject("invalid_timestamp")
    if not -300<=(now-published).total_seconds()<86400:reject("timestamp_out_of_range")
    # Today may carry the publication date. Tomorrow requires its own dated title.
    title=re.search(r"графік[^.]{0,100}?\bна\s+(\d{2}\.\d{2}\.\d{4})",text,re.I)
    if title:
        if title[1]!=day.strftime("%d.%m.%Y"):reject("wrong_schedule_day")
    elif identifier!=238 or published.date()!=day:reject("missing_schedule_day")
    matches=list(re.finditer(r"\bГрупа\s+(\d{1,2}\.\d)\s*\.",text,re.I))
    out={}
    for i,m in enumerate(matches):
        g=m[1]
        if g not in groups:continue
        if "GPV"+g in out:reject("duplicate_group")
        section=text[m.end():matches[i+1].start() if i+1<len(matches) else len(text)].casefold()
        cells=["0"]*48
        # No implicit 'on': an interval not explicitly described remains unknown.
        for state,start,end in re.findall(r"електроенергі[їя]\s+(немає|є|можливо\s+немає)\s+з\s+(\d{1,2}:\d{2})\s+до\s+(\d{1,2}:\d{2})",section):
            def minute(value):
                h,m=map(int,value.split(":"))
                if (h==24 and m==0):return 1440
                if not 0<=h<24 or not 0<=m<60:raise ValueError()
                return 60*h+m
            try:a,b=minute(start),minute(end)
            except ValueError:reject("invalid_interval")
            if not 0<=a<b<=1440:reject("invalid_interval")
            value={"немає":"2","є":"1","можливо немає":"3"}[state]
            for j in range(48):
                if a<(j+1)*30 and b>j*30:
                    v=value if a<=j*30 and b>=(j+1)*30 else "3"
                    cells[j]=v if cells[j] in ("0",v) else "3"
        if any(v!="0" for v in cells):out["GPV"+g]=hours(cells)
    if not out:reject("schedule_not_published")
    return out,published

def parse_lviv(today,tomorrow,groups,now):
    from data_engine import day_key,dated_envelope
    now=now.astimezone(KYIV);days={};updates={}
    for raw,identifier,day in ((today,238,now.date()),(tomorrow,256,now.date()+timedelta(days=1))):
        if raw is None:continue
        try:out,stamp=lv_day(raw,identifier,day,set(groups),now)
        except ValueError:
            if identifier==238:raise
            continue
        if out:days[day_key(day)]=out;updates[day_key(day)]=stamp
    if not updates:reject("schedule_not_published")
    return dated_envelope("lviv-oe",SOURCES["lviv-oe"][1],days,updates,now,source_id="engine:lviv")


class CVPage(HTMLParser):
    """Read only the operator's schedule elements, not banners or generic text."""
    def __init__(self):
        super().__init__(convert_charrefs=True)
        self.target=None;self.depth=0;self.tag=None;self.parts=[];self.values={};self.anchor=0
    def handle_starttag(self,tag,attrs):
        attr=dict(attrs)
        if self.target is None and tag=="div":
            identifier=attr.get("id","")
            group=re.fullmatch(r"inf([1-9]|1[012])",identifier)
            if identifier in ("gsv_t","gsv_a") or group and attr.get("data-id")==group[1]:
                if identifier in self.values:reject("duplicate_schedule_element")
                self.target=identifier;self.depth=1;self.values[identifier]=[]
        elif self.target is not None and tag=="div":self.depth+=1
        if self.target is not None:
            if tag=="a":self.anchor+=1
            wanted="b" if self.target.startswith("gsv_") else "u"
            if tag==wanted and not self.anchor:
                if self.tag is not None:reject("invalid_schedule_element")
                self.tag=tag;self.parts=[]
    def handle_data(self,data):
        if self.tag:self.parts.append(data)
    def handle_endtag(self,tag):
        if self.target is None:return
        if tag==self.tag:
            self.values[self.target].append("".join(self.parts).strip())
            self.tag=None;self.parts=[]
        if tag=="a":self.anchor=max(0,self.anchor-1)
        if tag=="div":
            self.depth-=1
            if self.depth==0:
                if self.tag:reject("invalid_schedule_element")
                self.target=None;self.anchor=0

def cv_day(page,day,groups,now):
    from data_engine import hours
    parser=CVPage();parser.feed(page)
    dates=parser.values.get("gsv_t",[])
    stamps=parser.values.get("gsv_a",[])
    if dates!=[day.strftime("%d.%m.%Y")]:reject("wrong_schedule_day")
    if len(stamps)!=1 or not re.fullmatch(r"\d{2}:\d{2}",stamps[0]):reject("missing_timestamp")
    try:published=datetime.strptime(day.strftime("%d.%m.%Y")+" "+stamps[0],STAMP).replace(tzinfo=KYIV)
    except ValueError:reject("invalid_timestamp")
    if not -300<=(now-published).total_seconds()<86400:reject("timestamp_out_of_range")
    states={"з":"1","в":"2","мз":"3"}
    out={}
    for group in groups:
        values=parser.values.get("inf"+group)
        if values is None:continue
        if len(values)!=48:reject("invalid_group_length")
        cells=[states.get(v.casefold(),"0") for v in values]
        if any(c!="0" for c in cells):out["GPV"+group]=hours(cells)
    if not out:reject("schedule_not_published")
    return out,published

def parse_chernivtsi(today,tomorrow,groups,now):
    from data_engine import day_key,dated_envelope
    now=now.astimezone(KYIV);days={};updates={}
    for page,day in ((today,now.date()),(tomorrow,now.date()+timedelta(days=1))):
        if page is None:continue
        try:rows,stamp=cv_day(page,day,groups,now)
        except ValueError:
            if day==now.date():raise
            continue
        days[day_key(day)]=rows;updates[day_key(day)]=stamp
    if not updates:reject("schedule_not_published")
    return dated_envelope("chernivtsi-oe",SOURCES["chernivtsi-oe"][1],days,updates,now,source_id="engine:chernivtsi")
