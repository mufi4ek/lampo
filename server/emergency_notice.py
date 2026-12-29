"""Local admin-confirmed, time-limited fallback when feeds omit an operator notice."""
import argparse
import json
import os
import re
import tempfile
from pathlib import Path
from datetime import datetime, timedelta
from normalize import KYIV, STAMP, has_today, timestamp
from reliability import suspension

REGION = re.compile(r"[a-z0-9-]{1,64}")
def notice_path(root, region):
    if not REGION.fullmatch(region):raise ValueError("Invalid region")
    return Path(root)/"emergency-notices"/(region+".json")

def publish(root, region, text, hours, now):
    text=text.strip()
    if not 1<=hours<=12 or not 1<=len(text)<=1500 or not suspension({"attention":{"text":text}}):
        raise ValueError("Require explicit region-wide emergency notice; validity 1–12 hours")
    path=notice_path(root,region)
    path.parent.mkdir(parents=True,exist_ok=True)
    data={"regionId":region,"source":"Повідомлення оператора · ручне підтвердження",
          "sourceKind":"manual-notice",
          "publicationKind":"observed","fact":{"update":now.strftime(STAMP),"data":{}},
          "attention":{"text":text+"\nПідтверджено адміністратором за повідомленням оператора."},
          "checkedAt":int(now.timestamp()),"expiresAt":int((now+timedelta(hours=hours)).timestamp()),
          "lastUpdateStatus":{"ok":True,"status":"parsed"}}
    with tempfile.NamedTemporaryFile("w",dir=path.parent,encoding="utf-8",delete=False) as f:
        json.dump(data,f,ensure_ascii=False)
        tmp=f.name
    try:
        os.chmod(tmp,0o644)
        os.replace(tmp,path)
    finally:
        if os.path.exists(tmp):os.unlink(tmp)

def effective(root,region,normal,now):
    """A newly published usable schedule supersedes the manual notice.
    After expiry keep the warning as unconfirmed, never fabricate restoration."""
    try:
        p=notice_path(root,region)
        if p.stat().st_size>8192:return None
        d=json.loads(p.read_text(encoding="utf-8"))
        issued=int(d["checkedAt"]); expires=int(d["expiresAt"]); stamp=timestamp(d)
        if d["regionId"]!=region or not suspension(d) or not stamp or not 0<issued<=now.timestamp()+300 or not 0<expires-issued<=43200:return None
        if normal and timestamp(normal)>stamp and normal.get("lastUpdateStatus",{}).get("ok") and (suspension(normal) or has_today(normal,now)):
            # Use only an operator publication more recent than the admin observation.
            if normal.get("publicationKind")!="observed" or suspension(normal):return None
        d["scheduleSuspended"]=True
        if now.timestamp()>=expires:
            d["lastUpdateStatus"]={"ok":False,"status":"error"}
        return d
    except (OSError,ValueError,TypeError,KeyError,AttributeError):
        return None

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--cache",default=os.getenv("LAMPA_CACHE","/var/lib/lampa"))
    parser.add_argument("--region",required=True)
    parser.add_argument("--hours",type=int,default=3)
    parser.add_argument("--text",required=True,help="Confirmed operator notice, not a guess")
    args=parser.parse_args()
    publish(args.cache,args.region,args.text,args.hours,datetime.now(KYIV))
    print("Notice recorded:",args.region)
if __name__=="__main__":main()
