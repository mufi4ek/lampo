"""Independent public operator adapters for Zaporizhzhia, Poltava and Rivne.

No household lookups. Only exact region-wide published schedule structures.
"""
import re
from datetime import datetime,timedelta,time
from html.parser import HTMLParser
from normalize import KYIV,STAMP

ZOE_URL="https://www.zoe.com.ua/outage/"
RIVNE_URL="https://www.roe.vsei.ua/disconnections/"
POE_URL="https://www.poe.pl.ua/customs/newgpv-info.php"
SOURCES={
    "zaporizhzhia-oe":("engine:zaporizhzhia","Запоріжжяобленерго · Lampo",ZOE_URL),
    "rivne-oe":("engine:rivne","Рівнеобленерго · Lampo",RIVNE_URL),
    "poltava-oe":("engine:poltava","Полтаваобленерго · Lampo",POE_URL),
}
GROUPS=tuple(f"{i}.{j}" for i in range(1,7) for j in (1,2))
MONTHS="січня лютого березня квітня травня червня липня серпня вересня жовтня листопада грудня".split()
MONTH_PATTERN="|".join(MONTHS)
UPDATE=re.compile(rf"оновлено гпв на (\d{{1,2}}) ({MONTH_PATTERN}) по запорізькій області \(оновлено (\d{{1,2}}:\d{{2}})\)")
INITIAL=re.compile(rf"(\d{{1,2}}) ({MONTH_PATTERN}) по запорізькій області діятимуть гпв")
MARKER="години відсутності електропостачання по чергам (підчергам) (з урахуванням 30 хвилин на перемикання):"
INTERVAL=re.compile(r"(\d{1,2}:\d{2})\s*[-–—]\s*(\d{1,2}:\d{2})")
ROW=re.compile(r"([1-6]\.[12])\s*:\s*(.+)")
EMPTY={"відключень немає","немає відключень","не заплановано","без відключень","—","–","-"}

def reject(code):
    from data_engine import SourceRejected
    raise SourceRejected(code)

def clean(text):return " ".join(text.replace("\xa0"," ").split()).casefold()

def minute(text,end=False):
    h,m=map(int,text.split(":"))
    if end and (h,m) in ((24,0),(0,0)):return 1440
    if not 0<=h<24 or not 0<=m<60:raise ValueError("clock")
    return h*60+m

def intervals(text,default="1"):
    """An explicit complete outage list defines the plan outside its windows.
    Non-aligned half-hours are possible, not definite. Malformed rows are rejected.
    """
    value=clean(text)
    if value in EMPTY:return [default]*48
    parts=[x.strip() for x in re.split(r"\s*[,;]\s*|\n+",text.strip()) if x.strip()]
    cells=[default]*48;previous=0
    if not parts:raise ValueError("empty")
    for part in parts:
        m=INTERVAL.fullmatch(part.strip())
        if not m:raise ValueError("interval")
        a,b=minute(m[1]),minute(m[2],True)
        if not previous<=a<b<=1440 or a==0 and m[2]=="00:00":raise ValueError("overlap")
        previous=b
        for i in range(48):
            if a<(i+1)*30 and b>i*30:cells[i]="2" if a<=i*30 and b>=(i+1)*30 else "3"
    return cells

class Articles(HTMLParser):
    def __init__(self):
        super().__init__(convert_charrefs=True)
        self.current=None;self.rows=[];self.heading=False;self.skip=0
    def handle_starttag(self,tag,attrs):
        if tag=="article":
            ident=re.fullmatch(r"post-([1-9][0-9]{0,11})",dict(attrs).get("id",""))
            if ident and self.current is None:self.current=[int(ident[1]),[],[]]
        if not self.current:return
        if tag in ("script","style"):self.skip+=1
        elif not self.skip:
            if tag=="h2":self.heading=True
            elif tag in ("p","br","li"):self.current[2].append("\n")
    def handle_endtag(self,tag):
        if self.current:
            if tag in ("script","style"):self.skip=max(0,self.skip-1)
            elif tag=="h2":self.heading=False
            elif tag in ("p","li"):self.current[2].append("\n")
            elif tag=="article":
                self.rows.append((self.current[0],clean("".join(self.current[1])),"".join(self.current[2])))
                self.current=None;self.heading=False;self.skip=0
    def handle_data(self,data):
        if self.current and not self.skip:self.current[1 if self.heading else 2].append(data)

def zoe_rows(body,groups):
    from data_engine import hours
    lines=[clean(line) for line in body.splitlines() if clean(line)]
    if any(re.search(r"для (?:решти|частини|мешканців)|правобереж|лівобереж|окремих (?:район|споживач)",line) for line in lines):
        reject("regional_scope_unconfirmed")
    if MARKER not in lines:reject("invalid_zoe_payload")
    section=lines[lines.index(MARKER)+1:]
    out={}
    for line in section:
        if re.match(r"(?:також |для |до уваги ).*(?:гоп|промисловост|обмеження потужності)",line):break
        m=ROW.fullmatch(line)
        if not m or m[1] in out:reject("invalid_zoe_payload")
        try:out[m[1]]=hours(intervals(m[2]))
        except ValueError:reject("invalid_interval")
    if not out:reject("schedule_not_published")
    # An exact full-area, complete list of outage intervals: unlisted groups
    # have no planned outage in this version, not guaranteed physical power.
    return {"GPV"+g:out.get(g,hours(["1"]*48)) for g in groups if g in GROUPS}

def parse_zoe(page,groups,now):
    from data_engine import envelope,day_key
    now=now.astimezone(KYIV)
    p=Articles();p.feed(page);p.close()
    if not p.rows:reject("invalid_zoe_payload")
    dates={ (d.day,MONTHS[d.month-1]):d for d in (now.date(),now.date()+timedelta(days=1))}
    latest={}
    for ident,head,body in p.rows:
        match=UPDATE.fullmatch(head) or INITIAL.fullmatch(head)
        if not match:continue
        day=dates.get((int(match[1]),match[2]))
        if day is None:continue
        if day not in latest or ident>latest[day][0]:latest[day]=(ident,match,body)
        elif ident==latest[day][0] and body!=latest[day][2]:reject("invalid_zoe_payload")
    days={};stamps={};observed={}
    for day,(ident,match,body) in latest.items():
        try:rows=zoe_rows(body,groups)
        except ValueError:
            if day==now.date():raise
            continue
        if not rows:continue
        key=day_key(day);days[key]=rows
        if len(match.groups())==3:
            try:
                hh,mm=map(int,match[3].split(":"))
                # A tomorrow entry is published today. An ambiguous today's
                # late clock is not guessed to be yesterday; use observation.
                stamp=datetime.combine(min(day,now.date()),time(hh,mm),KYIV)
                if -300<=(now-stamp).total_seconds()<86400:stamps[key]=stamp
            except ValueError:reject("invalid_timestamp")
        observed[key]={"postId":ident,"kind":"published" if key in stamps else "observed"}
        if key in stamps:observed[key]["publishedAt"]=int(stamps[key].timestamp())
    today=day_key(now.date())
    if today not in days:reject("schedule_not_published")
    data=envelope("zaporizhzhia-oe",SOURCES["zaporizhzhia-oe"][1],days,stamps.get(today,now),now,source_id="engine:zaporizhzhia")
    data["dayPublications"]=observed
    if today not in stamps:
        data["publicationKind"]="observed";data["fact"]["update"]=""
    return data

class Tables(HTMLParser):
    """Keep rows/cell text only. Preserve line breaks for interval lists."""
    def __init__(self):
        super().__init__(convert_charrefs=True)
        self.tables=[];self.table=None;self.row=None;self.cell=None;self.text=[];self.skip=0
    def handle_starttag(self,tag,attrs):
        if tag in ("script","style"):self.skip+=1
        if self.skip:return
        if tag=="table":
            if self.table is not None:reject("invalid_rivne_payload")
            self.table=[]
        elif tag=="tr" and self.table is not None:self.row=[]
        elif tag in ("td","th") and self.row is not None:self.cell=[]
        elif tag in ("p","br") and self.cell is not None:self.cell.append("\n")
        if tag in ("p","div","br"):self.text.append("\n")
    def handle_endtag(self,tag):
        if tag in ("script","style"):self.skip=max(0,self.skip-1);return
        if self.skip:return
        if tag in ("td","th") and self.cell is not None:
            self.row.append("".join(self.cell).strip());self.cell=None
        elif tag=="tr" and self.row is not None:
            self.table.append(self.row);self.row=None
        elif tag=="table" and self.table is not None:
            self.tables.append(self.table);self.table=None
        elif tag=="p" and self.cell is not None:self.cell.append("\n")
        if tag in ("p","div"):self.text.append("\n")
    def handle_data(self,data):
        if not self.skip:
            self.text.append(data)
            if self.cell is not None:self.cell.append(data)

def parse_rivne(page,groups,now):
    from data_engine import envelope,day_key,hours
    now=now.astimezone(KYIV);p=Tables();p.feed(page);p.close()
    tables=[]
    for table in p.tables:
        for idx,row in enumerate(table):
            if row and clean(row[0])=="підчерга":
                header=[clean(x) for x in row[1:]]
                if len(header)!=12 or set(header)!=set(GROUPS):reject("invalid_rivne_payload")
                tables.append((table[idx+1:],header))
    if len(tables)!=1:reject("invalid_rivne_payload")
    stamps=re.findall(r"оновлено\s*:\s*(\d{2}\.\d{2}\.\d{4})\s+(\d{1,2}:\d{2})",clean("".join(p.text)))
    if len(stamps)!=1:reject("missing_timestamp")
    try:stamp=datetime.strptime(" ".join(stamps[0]),STAMP).replace(tzinfo=KYIV)
    except ValueError:reject("invalid_timestamp")
    days={};rows,header=tables[0];seen=set()
    for row in rows:
        if not row or not re.fullmatch(r"\d{2}\.\d{2}\.\d{4}",clean(row[0])):continue
        try:day=datetime.strptime(clean(row[0]),"%d.%m.%Y").date()
        except ValueError:reject("wrong_schedule_day")
        if day not in (now.date(),now.date()+timedelta(days=1)):continue
        if day in seen or len(row)!=13:reject("invalid_rivne_payload")
        seen.add(day);out={}
        for group,value in zip(header,row[1:]):
            if group not in groups or clean(value) in ("","очікується","уточнюється","—","–","-"):continue
            try:out["GPV"+group]=hours(intervals(value))
            except ValueError:reject("invalid_interval")
        if out:days[day_key(day)]=out
    if day_key(now.date()) not in days:reject("schedule_not_published")
    return envelope("rivne-oe",SOURCES["rivne-oe"][1],days,stamp,now,source_id="engine:rivne")

# Poltava replaced the older color table with two explicit desktop/mobile grids.
# Every cell has both a state class and a group/time title; both grids must agree.
POE_DATE=re.compile(rf"(\d{{1,2}}) ({MONTH_PATTERN}) (\d{{4}})(?: року)?")
POE_UPDATED=re.compile(rf"оновлено:\s*(\d{{1,2}}) ({MONTH_PATTERN}) (\d{{4}}) (\d{{1,2}}:\d{{2}})")
POE_CELL=re.compile(r"([1-6]\.[12]):\s*(\d{2}:\d{2})\s*[-–—]\s*(\d{2}:\d{2})\s*[-–—]\s*(.+)")
POE_LABELS={"1":"«увімкнено», електроенергія наявна","2":"«вимкнено», електроенергія відсутня",
            "3":"час, необхідний для перемикань. електроенергії може не бути"}

def poe_date(match):
    return datetime(int(match[3]),MONTHS.index(match[2])+1,int(match[1]),tzinfo=KYIV)

class Poltava(HTMLParser):
    def __init__(self):
        super().__init__(convert_charrefs=True)
        self.blocks=[];self.block=None;self.depth=0;self.table=None;self.bold=None;self.skip=0
    def handle_starttag(self,tag,attrs):
        a=dict(attrs);classes=set(a.get("class","").split())
        if tag=="div":
            if self.block is None and "gpvinfodetail" in classes:
                self.block={"dates":[],"text":[],"grids":{},"bad":False};self.depth=1
            elif self.block is not None:self.depth+=1
        if self.block is None:return
        if tag in ("script","style"):self.skip+=1
        if self.skip:return
        if tag=="b" and not self.block["grids"]:self.bold=[]
        if tag=="table":
            choices=classes&{"gpv-table","gpv-vtable"}
            if len(choices)==1:
                self.table=next(iter(choices))
                if self.table in self.block["grids"]:self.block["bad"]=True
                self.block["grids"].setdefault(self.table,{})
            elif choices:self.block["bad"]=True
        if self.table and (self.table=="gpv-table" and tag=="td" and "gpv-c" in classes
                           or self.table=="gpv-vtable" and tag=="div" and a.get("title")):
            m=POE_CELL.fullmatch(clean(a.get("title","")))
            states=classes&{"gpv-s1","gpv-s2","gpv-s3"}
            if not m or len(states)!=1:self.block["bad"]=True;return
            state=next(iter(states))[-1]
            try:
                start,end=minute(m[2]),minute(m[3],True)
                if start%30 or end-start!=30 or m[4]!=POE_LABELS[state]:raise ValueError()
            except ValueError:self.block["bad"]=True;return
            key=(m[1],start//30);grid=self.block["grids"][self.table]
            if key in grid:self.block["bad"]=True
            grid[key]=state
    def handle_endtag(self,tag):
        if self.block is None:return
        if tag in ("script","style"):self.skip=max(0,self.skip-1);return
        if self.skip:return
        if tag=="b" and self.bold is not None:
            match=POE_DATE.fullmatch(clean("".join(self.bold)))
            if match:self.block["dates"].append(match)
            self.bold=None
        if tag=="table":self.table=None
        if tag=="div":
            self.depth-=1
            if self.depth==0:
                self.blocks.append(self.block);self.block=None;self.bold=None;self.table=None
    def handle_data(self,data):
        if self.block is not None and not self.skip:
            self.block["text"].append(data)
            if self.bold is not None:self.bold.append(data)

def poe_day(page,day,groups,now):
    from data_engine import hours
    if not page or not page.strip():return None,None
    parser=Poltava();parser.feed(page);parser.close()
    if not parser.blocks:reject("invalid_poltava_payload")
    eligible=[]
    for block in parser.blocks:
        try:days={poe_date(m).date() for m in block["dates"]}
        except ValueError:reject("invalid_timestamp")
        if day not in days:continue
        if len(days)!=1 or block["bad"]:reject("invalid_poltava_payload")
        eligible.append(block)
    if not eligible:return None,None
    if len(eligible)!=1:reject("invalid_poltava_payload")
    block=eligible[0];grids=block["grids"]
    if not grids:return None,None
    if set(grids)!={"gpv-table","gpv-vtable"}:reject("invalid_poltava_payload")
    expected={(g,i) for g in GROUPS for i in range(48)}
    a,b=grids["gpv-table"],grids["gpv-vtable"]
    if set(a)!=expected or a!=b:reject("invalid_poltava_payload")
    updates=POE_UPDATED.findall(clean(" ".join(block["text"])))
    if len(updates)!=1:reject("missing_timestamp")
    try:
        match=POE_UPDATED.fullmatch("оновлено: "+" ".join(updates[0]))
        stamp=poe_date(match)
        h,m=map(int,match[4].split(":"));stamp=stamp.replace(hour=h,minute=m)
    except (ValueError,TypeError,IndexError):reject("invalid_timestamp")
    if not -300<=(now-stamp).total_seconds()<86400:reject("timestamp_out_of_range")
    rows={"GPV"+g:hours([a[g,i] for i in range(48)]) for g in groups if g in GROUPS}
    return rows,stamp

def parse_poltava(today,tomorrow,groups,now):
    from data_engine import envelope,day_key
    now=now.astimezone(KYIV);days={};stamps={}
    for raw,day in ((today,now.date()),(tomorrow,now.date()+timedelta(days=1))):
        try:rows,stamp=poe_day(raw,day,groups,now)
        except ValueError:
            if day==now.date():raise
            continue
        if rows:days[day_key(day)]=rows;stamps[day_key(day)]=stamp
    key=day_key(now.date())
    if key not in days:reject("schedule_not_published")
    data=envelope("poltava-oe",SOURCES["poltava-oe"][1],days,max(stamps.values()),now,source_id="engine:poltava")
    data["dayPublications"]={k:{"kind":"published","publishedAt":int(v.timestamp())} for k,v in stamps.items()}
    return data
