"""Bounded, read-only collector diagnostics; no raw responses, addresses or credentials."""
import base64
import binascii
import hmac
import html
import logging
import os
import sqlite3
import time
from datetime import datetime
from zoneinfo import ZoneInfo
from aiohttp import web

LOG=logging.getLogger("lampa.monitor")
KYIV=ZoneInfo("Europe/Kyiv")
REGION="__collector__"
# Explicit structural errors only: policy denials, transport failures and missing
# publications are not evidence that the operator changed its format.
SCHEMA_ERRORS=frozenset({
    "invalid_schedule_payload","invalid_schedule_days","invalid_groups","invalid_hours","invalid_state",
    "invalid_hour","invalid_json","invalid_queue_registry","invalid_time_registry","invalid_mykolaiv_payload",
    "invalid_lviv_payload","invalid_schedule_element","invalid_group_length","unknown_time_slot",
    "duplicate_schedule_element","duplicate_schedule_day","duplicate_group","wrong_menu_item",
    "wrong_schedule_id","invalid_interval","invalid_zoe_payload","invalid_rivne_payload","invalid_poltava_payload","notice_layout_changed","unknown_group","wrong_region","invalid_day_publication","invalid_sumy_news","invalid_sumy_article",
    "invalid_sumy_image","image_layout_changed","image_ocr_invalid","image_group_mismatch",
    "image_duration_mismatch","image_empty_group_unverified","invalid_image_content_type","invalid_svitlobot_index","invalid_svitlobot_json","invalid_svitlobot_days",
    "invalid_svitlobot_slots","invalid_svitlobot_intervals","svitlobot_interval_mismatch","wrong_svitlobot_group",
    "invalid_svitlobot_timestamp"
})
HEADERS={"Cache-Control":"private, no-store","Pragma":"no-cache","X-Content-Type-Options":"nosniff","Referrer-Policy":"no-referrer","X-Frame-Options":"DENY","Content-Security-Policy":"default-src 'none'; style-src 'unsafe-inline'; base-uri 'none'; frame-ancestors 'none'; form-action 'none'"}

def authorized(header,secret):
    if not isinstance(secret,str) or len(secret)<32 or not isinstance(header,str) or len(header)>8192:return False
    if header.startswith("Bearer "): supplied=header[7:]
    elif header.startswith("Basic "):
        try:
            username,sep,supplied=base64.b64decode(header[6:],validate=True).decode("utf-8").partition(":")
            if username!="admin" or not sep:return False
        except (ValueError,UnicodeError,binascii.Error):return False
    else:return False
    return hmac.compare_digest(supplied.encode(),secret.encode())

def error_code(exc):
    # Never expose exception messages: URLs or provider payloads may contain secrets.
    from data_engine import SourceRejected
    if isinstance(exc,SourceRejected):return exc.code
    name=type(exc).__name__
    status=getattr(exc,"status",None)
    if isinstance(status,int) and 400<=status<=599:return "HTTP "+str(status)
    if isinstance(exc,TimeoutError) or "Timeout" in name:return "timeout"
    if "SSL" in name or "Certificate" in name:return "tls"
    if isinstance(exc,(ValueError,KeyError,TypeError,AttributeError)):return "invalid_response"
    if "Connect" in name or "DNS" in name or isinstance(exc,OSError):return "network_or_io"
    return "parser_error"

class Monitor:
    def __init__(self,path):
        self.persistent=True
        try:
            self.db=sqlite3.connect(path,timeout=0.2)
            self._init()
        except sqlite3.Error:
            LOG.warning("Monitor database unavailable; using volatile diagnostics")
            try:self.db.close()
            except (AttributeError,sqlite3.Error):pass
            self.persistent=False
            self.db=sqlite3.connect(":memory:")
            self._init()
    def _init(self):
        with self.db:
            self.db.execute("""CREATE TABLE IF NOT EXISTS operator_monitor (
            region TEXT NOT NULL, source TEXT NOT NULL, attempt INTEGER NOT NULL DEFAULT 0,
            finished INTEGER NOT NULL DEFAULT 0, success INTEGER NOT NULL DEFAULT 0,
            status TEXT NOT NULL DEFAULT 'never', error TEXT NOT NULL DEFAULT '',
            duration INTEGER NOT NULL DEFAULT 0, failures INTEGER NOT NULL DEFAULT 0,
            publication INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(region,source))""")
            columns={row[1] for row in self.db.execute("PRAGMA table_info(operator_monitor)")}
            if "schema_failures" not in columns:
                self.db.execute("ALTER TABLE operator_monitor ADD COLUMN schema_failures INTEGER NOT NULL DEFAULT 0")
            self.db.execute("UPDATE operator_monitor SET status='interrupted', error='restart' WHERE status='running'")
    def _write(self,sql,args):
        try:
            with self.db:self.db.execute(sql,args)
        except sqlite3.Error:
            self.persistent=False
            LOG.warning("Monitor write failed")
    def start(self,region,source,now=None):
        now=int(time.time() if now is None else now)
        self._write("""INSERT INTO operator_monitor(region,source,attempt,status,error) VALUES(?,?,?,'running','')
        ON CONFLICT(region,source) DO UPDATE SET attempt=excluded.attempt,status='running',error=''""",(region,source,now))
    def finish(self,region,source,ok,error="",publication=0,now=None):
        now=int(time.time() if now is None else now)
        self._write("""INSERT INTO operator_monitor(region,source,attempt,finished,success,status,error,failures,publication,schema_failures)
        VALUES(?,?,?,?,?,?,?,?,?,?)
        ON CONFLICT(region,source) DO UPDATE SET finished=excluded.finished,
          duration=MAX(0,excluded.finished-operator_monitor.attempt),
          success=CASE WHEN excluded.status='ok' THEN excluded.success ELSE operator_monitor.success END,
          status=excluded.status,error=excluded.error,
          failures=CASE WHEN excluded.status='ok' THEN 0 ELSE operator_monitor.failures+1 END,
          schema_failures=CASE WHEN excluded.schema_failures=1 THEN MIN(operator_monitor.schema_failures+1,1000000) ELSE 0 END,
          publication=CASE WHEN excluded.status='ok' THEN excluded.publication ELSE operator_monitor.publication END""",
          (region,source,now,now,now if ok else 0,"ok" if ok else "error","" if ok else error,0 if ok else 1,int(publication or 0),int(not ok and error in SCHEMA_ERRORS)))
    def snapshot(self,configured,now=None):
        now=int(time.time() if now is None else now)
        try:
            records={(x[0],x[1]):dict(zip(("attempt","finished","lastSuccess","status","error","durationSeconds","consecutiveFailures","publication","consecutiveSchemaFailures"),x[2:]))
                     for x in self.db.execute("SELECT region,source,attempt,finished,success,status,error,duration,failures,publication,schema_failures FROM operator_monitor")}
        except sqlite3.Error:
            self.persistent=False
            records={}
        def row(region,key,name,interval,enabled):
            value=records.get((region,key),{"attempt":0,"finished":0,"lastSuccess":0,"status":"never","error":"","durationSeconds":0,"consecutiveFailures":0,"publication":0,"consecutiveSchemaFailures":0}).copy()
            value.update({"name":name,"id":key})
            if not enabled:value["status"]="disabled"
            elif value["status"]=="ok" and now-value["lastSuccess"]>max(1800,interval*3):value["status"]="stale"
            elif value["status"]=="running" and now-value["attempt"]>max(1800,interval*3):value["status"]="stalled"
            count=value["consecutiveSchemaFailures"]
            value["schemaState"]="unknown" if not enabled or value["status"] in ("never","interrupted") else "suspected-change" if count>=3 else "malformed" if count else "no-recent-structural-errors"
            return value
        rows=[]
        for region,name,enabled,interval,sources in configured:
            value=row(region,REGION,name,interval,enabled)
            value.update({"region":region,"pollSeconds":interval,"sources":[row(region,k,n,interval,enabled) for k,n in sources]})
            rows.append(value)
        summary = {"healthy": 0, "degraded": 0, "unavailable": 0, "pending": 0, "disabled": 0}
        for value in rows:
            status = value["status"]
            if status == "disabled":
                health = "disabled"
            elif status == "ok":
                health = "degraded" if any(source["status"] in ("error", "stale", "stalled", "interrupted") for source in value["sources"]) else "healthy"
            elif status in ("never", "running"):
                health = "pending"
            else:
                health = "unavailable"
            value["health"] = health
            value["lastSuccessAgeSeconds"] = max(0, now-value["lastSuccess"]) if value["lastSuccess"] else None
            summary[health] += 1
        return {"generatedAt":now,"persistent":self.persistent,"operators":rows,"summary":summary}
    def close(self):self.db.close()

def configuration(ops,feeds,address_type,poll):
    result=[]
    for r,op in ops.items():
        from data_engine import sources as direct_sources, regional_provider
        enabled=bool(direct_sources(r)) or r in feeds or (op.available and not op.by_address)
        sources=[(key,name) for key,name,_ in direct_sources(r)]
        import partner16
        if partner16.config(r):sources.insert(0,(partner16.KEY,partner16.NAME))
        if r not in ("crimea","sevastopol"):
            sources.extend(("operator:"+str(i),src.name) for i,src in enumerate(op.sources) if not isinstance(src,address_type) and regional_provider(src,r))
        from operational_events import SUPPORTED,KEY,NAME
        if r in SUPPORTED:sources.append((KEY,NAME))
        import koda16
        if koda16.enabled(r):sources.append((koda16.KEY,koda16.NAME))
        if r in feeds:sources.append(("mirror",feeds[r][2]))
        result.append((r,op.name,enabled,max(poll,op.poll_interval),sources))
    return result

def _stamp(value):
    return datetime.fromtimestamp(value,KYIV).strftime("%d.%m %H:%M:%S") if value else "—"

def page(data):
    esc=lambda value:html.escape(str(value),quote=True)
    names={"ok":"Працює","error":"Помилка","never":"Ще не перевірено","running":"Перевірка","disabled":"Не підтримується","stale":"Застаріло","interrupted":"Перервано","stalled":"Зависло"}
    def tr(r,kind):
        status=r["status"]; label=names.get(status,status)
        return '<tr><td>'+esc(kind)+'</td><td>'+esc(r["name"])+'</td><td class="'+esc(status)+'">'+esc(label)+'</td><td>'+esc(_stamp(r["attempt"]))+'</td><td>'+esc(_stamp(r["lastSuccess"]))+'</td><td>'+esc(_stamp(r["publication"]))+'</td><td>'+esc(r["durationSeconds"])+' с</td><td>'+esc(r["consecutiveFailures"])+'</td><td>'+esc(r["error"] or "—")+(' · ⚠ Формат джерела' if r.get("schemaState")=="suspected-change" else "")+'</td></tr>'
    rows=data["operators"]
    totals=" · ".join(esc(names[k])+": "+str(sum(r["status"]==k for r in rows)) for k in names if any(r["status"]==k for r in rows))
    body=""
    for r in rows:
        body+=tr(r,"Оператор · "+r["region"])
        body+="".join(tr(s,"↳ Джерело") for s in r["sources"])
    persistence="" if data["persistent"] else "<p class='error'>Збереження діагностики недоступне.</p>"
    return """<!doctype html><html lang="uk"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><meta http-equiv="refresh" content="60"><title>ЛампоСвіт · Моніторинг операторів</title><style>body{font:15px system-ui;background:#15171b;color:#eee;margin:24px}h1{color:#facc15}table{border-collapse:collapse;width:100%;white-space:nowrap}td,th{padding:12px;border-bottom:1px solid #41434b;text-align:left}th{background:#252830;position:sticky;top:0}.ok{color:#86efac}.error,.stalled{color:#fca5a5}.stale,.interrupted,.running{color:#fde68a}.never,.disabled{color:#9ca3af}.scroll{overflow:auto}a{color:#facc15}p{line-height:1.5}</style></head><body><h1>Моніторинг операторів</h1><p>Оновлено """+esc(_stamp(data["generatedAt"]))+" · Europe/Kyiv · автоматично щохвилини</p><p>"+totals+"</p>"+persistence+"""<p>Успіх означає отримання придатного графіка; резервне джерело може працювати, коли основне не відповідає. Час публікації може бути часом першого спостереження. Невикористані джерела не перевіряються примусово.</p><p><a href="/admin/operators">Оновити</a> · <a href="/admin/operators.json">JSON</a></p><div class="scroll"><table><thead><tr><th>Тип</th><th>Назва</th><th>Стан</th><th>Спроба</th><th>Останній успіх</th><th>Мітка графіка</th><th>Тривалість</th><th>Помилки поспіль</th><th>Остання помилка</th></tr></thead><tbody>"""+body+"</tbody></table></div></body></html>"

async def dashboard(request):
    secret=os.environ.get("LAMPO_OPERATOR_ADMIN_TOKEN","")
    if len(secret)<32:return web.Response(status=503,text="Monitoring is not configured",headers=HEADERS)
    if not authorized(request.headers.get("Authorization",""),secret):
        headers=dict(HEADERS)
        if request.path=="/admin/operators":headers["WWW-Authenticate"]='Basic realm="Lampo operators", charset="UTF-8"'
        return web.Response(status=401,text="Unauthorized",headers=headers)
    data=request.app["monitor"].snapshot(request.app["monitor_config"])
    if request.path.endswith(".json"):return web.json_response(data,headers=HEADERS)
    return web.Response(text=page(data),content_type="text/html",headers=HEADERS)

